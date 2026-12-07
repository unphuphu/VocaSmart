package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.SseTestClient.Event;
import com.vocasmart.it.SseTestClient.Stream;
import com.vocasmart.it.TestAccounts.Account;

/**
 * Stream không xong trong {@code vocasmart.chat.stream-timeout} (ở đây 1 giây thay cho 60 giây, kiến trúc 8.4) ⇒ hủy
 * lời gọi tới nhà cung cấp (interrupt), hoàn lượt, không lưu gì và gửi {@code error}.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "vocasmart.features.chat=true", "vocasmart.ai.providers.fake.type=fake",
				"vocasmart.ai.chains.chat[0].provider=fake", "vocasmart.ai.chains.chat[0].model=fake-1",
				"vocasmart.ai.chains.chat-opening[0].provider=fake", "vocasmart.ai.chains.chat-opening[0].model=fake-1",
				"vocasmart.ai.pricing[fake/fake-1].input=0", "vocasmart.ai.pricing[fake/fake-1].output=0",
				"vocasmart.chat.stream-timeout=1s" })
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, ChatStreamTimeoutIT.GatewayConfig.class })
class ChatStreamTimeoutIT {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ScriptedChatGateway gateway;

	@LocalServerPort
	int port;

	private Account a;

	private SseTestClient client;

	@BeforeEach
	void setUp() throws Exception {
		a = new TestAccounts(mockMvc, jdbc).register();
		gateway.reset();
		client = new SseTestClient(port, mockMvc);
	}

	@Test
	void stalledStreamTimesOutWithErrorEventInterruptsProviderRefundsAndSavesNothing() throws Exception {
		String body = mockMvc.perform(a.json(post("/api/v1/conversations"), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		UUID id = UUID.fromString(JsonPath.read(body, "$.id"));
		int before = chatCount();
		AtomicBoolean interrupted = new AtomicBoolean();
		gateway.behavior = (ctx, listener) -> {
			listener.onDelta("Hel");
			try {
				TimeUnit.SECONDS.sleep(30);
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				interrupted.set(true);
			}
		};

		long start = System.nanoTime();
		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			events = stream.all();
		}
		long seconds = TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start);

		assertThat(events).extracting(Event::name).containsExactly("ready", "delta", "error");
		assertThat(events.get(2).<String>read("$.code")).isEqualTo("AI_UNAVAILABLE");
		assertThat(seconds).as("kết thúc nhờ timeout 1 giây, không phải chờ 30 giây").isLessThan(10);
		assertThat(chatCount()).isEqualTo(before);
		assertThat(jdbc.queryForObject("select count(*) from chat_message where conversation_id = ?", Integer.class,
				id)).isEqualTo(1);
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (!interrupted.get() && System.nanoTime() < deadline) {
			Thread.sleep(50);
		}
		assertThat(interrupted).as("lời gọi tới nhà cung cấp phải bị hủy").isTrue();
	}

	private int chatCount() {
		return jdbc.queryForList("select chat_count from ai_usage_daily where user_id = ?", Integer.class, a.id())
			.stream()
			.mapToInt(Integer::intValue)
			.sum();
	}

	@TestConfiguration
	static class GatewayConfig {

		@Bean
		@Primary
		ScriptedChatGateway scriptedChatGateway() {
			return new ScriptedChatGateway();
		}

	}

}

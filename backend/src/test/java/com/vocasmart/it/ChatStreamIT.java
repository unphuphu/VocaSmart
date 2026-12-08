package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import javax.sql.DataSource;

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
import com.vocasmart.ai.gateway.ChatContext;
import com.vocasmart.ai.gateway.ChatStreamListener.ChatCompletion;
import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.it.SseTestClient.Event;
import com.vocasmart.it.SseTestClient.Stream;
import com.vocasmart.it.TestAccounts.Account;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Gửi tin Chat qua SSE (PLAN Task 50, kiến trúc 8.4): máy chủ thật trên cổng ngẫu nhiên, client HTTP thật, pool DB 5
 * như prod, tối đa 8 stream cùng lúc. Cổng AI là {@link ScriptedChatGateway} nên không cần mạng ngoài.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "vocasmart.features.chat=true", "vocasmart.ai.providers.fake.type=fake",
				"vocasmart.ai.chains.chat[0].provider=fake", "vocasmart.ai.chains.chat[0].model=fake-1",
				"vocasmart.ai.chains.chat-opening[0].provider=fake", "vocasmart.ai.chains.chat-opening[0].model=fake-1",
				"vocasmart.ai.pricing[fake/fake-1].input=0", "vocasmart.ai.pricing[fake/fake-1].output=0",
				"vocasmart.chat.max-concurrent-streams=8", "spring.datasource.hikari.maximum-pool-size=5" })
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, ChatStreamIT.GatewayConfig.class })
class ChatStreamIT {

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	DataSource dataSource;

	@Autowired
	ScriptedChatGateway gateway;

	@LocalServerPort
	int port;

	private SseTestClient client;

	private Account a;

	private Account b;

	@BeforeEach
	void setUp() throws Exception {
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
		gateway.reset();
		client = new SseTestClient(port, mockMvc);
	}

	@Test
	void streamsReadyDeltasSuggestionsDoneInOrderAndSavesThePair() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		String costBefore = costTokens();

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"  I love weekends.  \"}")) {
			assertThat(stream.status()).isEqualTo(200);
			assertThat(stream.header("content-type")).isEqualTo("text/event-stream;charset=UTF-8");
			assertThat(stream.header("cache-control")).isEqualTo("no-store");
			assertThat(stream.header("x-accel-buffering")).isEqualTo("no");
			assertThat(stream.header("content-length")).isNull();
			events = stream.all();
		}

		List<String> names = events.stream().map(Event::name).toList();
		assertThat(names.get(0)).isEqualTo("ready");
		assertThat(events.get(0).data()).isEqualTo("{}");
		assertThat(names.subList(names.size() - 2, names.size())).containsExactly("suggestions", "done");
		List<Event> deltas = events.subList(1, events.size() - 2);
		assertThat(deltas).isNotEmpty().allMatch(e -> e.name().equals("delta"));
		String shown = String.join("", deltas.stream().map(e -> e.<String>read("$.text")).toList());
		assertThat(shown).isEqualTo(ScriptedChatGateway.ANSWER + "\n");
		assertThat(shown).doesNotContain("<").doesNotContain("suggestions");
		Event suggestions = events.get(events.size() - 2);
		assertThat(suggestions.<List<?>>read("$.suggestions")).hasSize(3);
		assertThat(suggestions.<String>read("$.suggestions[0].en")).isEqualTo("I read books.");
		assertThat(suggestions.<String>read("$.suggestions[0].vi")).isEqualTo("Tôi đọc sách.");
		Event done = events.get(events.size() - 1);
		assertThat(done.<Integer>read("$.remainingToday")).isEqualTo(100 - (int) (before + 1));

		// Chỉ lưu khi hoàn tất, và đã lưu trước khi gửi suggestions/done.
		List<String> roles = jdbc.queryForList(
				"select role from chat_message where conversation_id = ? order by created_at, id", String.class, id);
		assertThat(roles).containsExactly("ASSISTANT", "USER", "ASSISTANT");
		List<String> contents = jdbc.queryForList(
				"select content from chat_message where conversation_id = ? order by created_at, id", String.class, id);
		assertThat(contents.get(1)).isEqualTo("I love weekends.");
		assertThat(contents.get(2)).isEqualTo(ScriptedChatGateway.ANSWER);
		String savedSuggestions = jdbc.queryForObject(
				"select suggestions::text from chat_message where conversation_id = ? and role = 'ASSISTANT' order by created_at desc limit 1",
				String.class, id);
		assertThat(JsonPath.<List<?>>read(savedSuggestions, "$")).hasSize(3);
		assertThat(JsonPath.<String>read(savedSuggestions, "$[1].vi")).isEqualTo("Tôi đi leo núi.");
		assertThat(jdbc.queryForObject("select suggestions from chat_message where conversation_id = ? and role = 'USER'",
				String.class, id)).isNull();
		assertThat(jdbc.queryForObject("select message_count from conversation where id = ?", Integer.class, id))
			.isEqualTo(3);
		assertThat(chatCount(a)).isEqualTo(before + 1);
		// Chi phí ghi đúng một lần từ usage của stream.
		assertThat(costTokens()).isNotEqualTo(costBefore);
		String[] beforeParts = costBefore.split("/");
		String[] afterParts = costTokens().split("/");
		assertThat(Long.parseLong(afterParts[0]) - Long.parseLong(beforeParts[0])).isEqualTo(10);
		assertThat(Long.parseLong(afterParts[1]) - Long.parseLong(beforeParts[1])).isEqualTo(20);
		assertThat(gateway.contexts).hasSize(1);
		assertThat(gateway.contexts.get(0).userMessage()).isEqualTo("I love weekends.");
	}

	@Test
	void contextHasSystemInputsAndSixLatestMessagesStartingWithUserWithoutSuggestionBlocks() throws Exception {
		UUID id = open(a);
		// Lời chào + 29 tin xen kẽ: 30 tin; tin ASSISTANT có gợi ý lưu riêng, và cả khối thẻ lẫn trong nội dung cũ.
		for (int i = 2; i <= 30; i++) {
			boolean user = i % 2 == 0;
			insertMessage(id, user ? "USER" : "ASSISTANT", "tin " + i,
					user ? null : "[{\"en\":\"x\",\"vi\":\"y\"}]", i * 10L);
		}
		jdbc.update("update conversation set message_count = 30 where id = ?", id);

		try (Stream stream = client.post(a, id, "{\"content\": \"Hello again\"}")) {
			assertThat(stream.all()).extracting(Event::name).last().isEqualTo("done");
		}

		ChatContext context = gateway.contexts.get(0);
		assertThat(context.characterName()).isEqualTo("Emma");
		assertThat(context.topicEn()).isEqualTo("Daily life");
		assertThat(context.userMessage()).isEqualTo("Hello again");
		// 6 tin gần nhất là 25..30 = A,U,A,U,A,U; bỏ ASSISTANT ở đầu còn 5 tin, bắt đầu bằng USER.
		assertThat(context.history()).extracting(ChatContext.Turn::content)
			.containsExactly("tin 26", "tin 27", "tin 28", "tin 29", "tin 30");
		assertThat(context.history().get(0).role()).isEqualTo(ChatContext.Role.USER);
		assertThat(context.history()).noneMatch(t -> t.content().contains("suggestions"));
		// Không có tên người dùng, tên hiển thị hay ID người dùng trong bối cảnh gửi AI.
		String everything = context.toString();
		assertThat(everything).doesNotContain(a.username()).doesNotContain(a.id().toString()).doesNotContain("Người thử");
	}

	@Test
	void correctionAndMemoBlocksAreHiddenSavedAndOnlyTheCorrectionIsSentToTheClient() throws Exception {
		UUID id = open(a);
		String answer = "Cool! Which park?";
		String full = answer + "\n<correction>{\"corrected\":\"I went to the park yesterday.\","
				+ "\"explanation\":\"Dùng quá khứ went.\"}</correction>\n<memo>Learner went to a park.</memo>\n"
				+ "<suggestions>" + ScriptedChatGateway.SUGGESTIONS + "</suggestions>";
		gateway.behavior = (ctx, listener) -> {
			full.chars().forEach(c -> listener.onDelta(String.valueOf((char) c)));
			listener.onComplete(new ChatCompletion(full, Optional.empty(), ScriptedChatGateway.MODEL_KEY));
		};

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"I go to the park yesterday\"}")) {
			events = stream.all();
		}

		List<String> names = events.stream().map(Event::name).toList();
		assertThat(names.subList(names.size() - 3, names.size())).containsExactly("correction", "suggestions", "done");
		String shown = String.join("", events.stream().filter(e -> e.name().equals("delta"))
			.map(e -> e.<String>read("$.text")).toList());
		assertThat(shown).doesNotContain("<", "corrected", "Learner went");
		Event correction = events.get(events.size() - 3);
		assertThat(correction.<String>read("$.correction.corrected")).isEqualTo("I went to the park yesterday.");
		assertThat(correction.<String>read("$.correction.explanation")).isEqualTo("Dùng quá khứ went.");
		assertThat(correction.data()).doesNotContain("memo");

		assertThat(jdbc.queryForObject(
				"select correction->>'corrected' from chat_message where conversation_id = ? and role = 'USER'",
				String.class, id)).isEqualTo("I went to the park yesterday.");
		assertThat(jdbc.queryForObject(
				"select memo from chat_message where conversation_id = ? and role = 'ASSISTANT' order by created_at desc limit 1",
				String.class, id)).isEqualTo("Learner went to a park.");
		assertThat(jdbc.queryForObject(
				"select content from chat_message where conversation_id = ? and role = 'ASSISTANT' order by created_at desc limit 1",
				String.class, id)).isEqualTo(answer);

		// GET hội thoại trả lời sửa câu kèm tin USER, không lộ memo.
		String detail = mockMvc.perform(get("/api/v1/conversations/{id}", id).with(a.session()))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getContentAsString();
		assertThat(com.jayway.jsonpath.JsonPath.<String>read(detail, "$.messages[1].correction.corrected"))
			.isEqualTo("I went to the park yesterday.");
		assertThat(com.jayway.jsonpath.JsonPath.<Object>read(detail, "$.messages[0].correction")).isNull();
		assertThat(com.jayway.jsonpath.JsonPath.<Object>read(detail, "$.messages[2].correction")).isNull();
		assertThat(detail).doesNotContain("memo", "Learner went");
	}

	@Test
	void correctMessageHasNoCorrectionEvent() throws Exception {
		UUID id = open(a);
		gateway.behavior = (ctx, listener) -> {
			String full = "Nice!<correction>{\"corrected\":\"I like tea.\"}</correction>";
			listener.onDelta(full);
			listener.onComplete(new ChatCompletion(full, Optional.empty(), ScriptedChatGateway.MODEL_KEY));
		};

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"i like tea\"}")) {
			events = stream.all();
		}

		assertThat(events).extracting(Event::name).doesNotContain("correction").contains("done");
		assertThat(jdbc.queryForObject(
				"select count(*) from chat_message where conversation_id = ? and correction is not null", Integer.class,
				id)).isZero();
	}

	@Test
	void openingAndLatestMemoGoToTheAiEvenWhenOutsideTheWindow() throws Exception {
		UUID id = open(a);
		String greeting = jdbc.queryForObject(
				"select content from chat_message where conversation_id = ? and role = 'ASSISTANT'", String.class, id);
		for (int i = 2; i <= 20; i++) {
			boolean user = i % 2 == 0;
			insertMessage(id, user ? "USER" : "ASSISTANT", "tin " + i, null, i * 10L);
		}
		jdbc.update("update chat_message set memo = 'memo cũ' where conversation_id = ? and content = 'tin 5'", id);
		jdbc.update("update chat_message set memo = 'memo mới' where conversation_id = ? and content = 'tin 11'", id);
		jdbc.update("update conversation set message_count = 20 where id = ?", id);

		try (Stream stream = client.post(a, id, "{\"content\": \"next\"}")) {
			assertThat(stream.all()).extracting(Event::name).last().isEqualTo("done");
		}

		ChatContext context = gateway.contexts.get(0);
		assertThat(context.opening()).isEqualTo(greeting);
		// Tin 11 nằm ngoài cửa sổ 6 tin nhưng memo của nó vẫn là memo mới nhất.
		assertThat(context.memo()).isEqualTo("memo mới");
		assertThat(context.history()).extracting(ChatContext.Turn::content).doesNotContain("tin 11", greeting);
	}

	@Test
	void firstTurnHasOpeningAndNoMemo() throws Exception {
		UUID id = open(a);

		try (Stream stream = client.post(a, id, "{\"content\": \"hello\"}")) {
			stream.all();
		}

		assertThat(gateway.contexts.get(0).opening()).isNotBlank();
		assertThat(gateway.contexts.get(0).memo()).isNull();
		assertThat(gateway.contexts.get(0).history()).isEmpty();
	}

	@Test
	void sixthAndLaterMessagesStillSendOnlyTheWindow() throws Exception {
		UUID id = open(a);
		for (int i = 2; i <= 9; i++) {
			insertMessage(id, i % 2 == 0 ? "USER" : "ASSISTANT", "tin " + i, null, i * 10L);
		}
		jdbc.update("update conversation set message_count = 9 where id = ?", id);

		try (Stream stream = client.post(a, id, "{\"content\": \"x\"}")) {
			stream.all();
		}

		assertThat(gateway.contexts.get(0).history()).hasSizeLessThanOrEqualTo(6);
		assertThat(gateway.contexts.get(0).history().get(0).role()).isEqualTo(ChatContext.Role.USER);
	}

	@Test
	void missingSuggestionBlockStillSavesTheAnswerWithoutSuggestions() throws Exception {
		UUID id = open(a);
		String costBefore = costTokens();
		gateway.behavior = (ctx, listener) -> {
			listener.onDelta("Nice! ");
			listener.onDelta("Tell me more.");
			listener.onComplete(new ChatCompletion("Nice! Tell me more.", Optional.empty(), ScriptedChatGateway.MODEL_KEY));
		};

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			events = stream.all();
		}

		assertThat(events).extracting(Event::name).containsExactly("ready", "delta", "delta", "suggestions", "done");
		assertThat(events.get(3).<List<?>>read("$.suggestions")).isEmpty();
		assertThat(jdbc.queryForObject(
				"select content from chat_message where conversation_id = ? and role = 'ASSISTANT' order by created_at desc limit 1",
				String.class, id)).isEqualTo("Nice! Tell me more.");
		// Provider không báo usage ⇒ không ghi chi phí.
		assertThat(costTokens()).isEqualTo(costBefore);
	}

	@Test
	void brokenSuggestionJsonDropsSuggestionsButKeepsTheAnswer() throws Exception {
		UUID id = open(a);
		gateway.behavior = (ctx, listener) -> {
			String full = "Sounds fun.<suggestions>[{\"en\":\"a\",\"vi\":\"b\"</suggestions>";
			full.chars().forEach(c -> listener.onDelta(String.valueOf((char) c)));
			listener.onComplete(new ChatCompletion(full, Optional.of(new Usage(1, 1)), ScriptedChatGateway.MODEL_KEY));
		};

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			events = stream.all();
		}

		Event suggestions = events.get(events.size() - 2);
		assertThat(suggestions.name()).isEqualTo("suggestions");
		assertThat(suggestions.<List<?>>read("$.suggestions")).isEmpty();
		assertThat(events.get(events.size() - 1).name()).isEqualTo("done");
		assertThat(jdbc.queryForObject(
				"select content from chat_message where conversation_id = ? and role = 'ASSISTANT' order by created_at desc limit 1",
				String.class, id)).isEqualTo("Sounds fun.");
	}

	@Test
	void errorAfterFirstDeltaSavesNothingRefundsAndSendsErrorEvent() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		String costBefore = costTokens();
		gateway.behavior = (ctx, listener) -> {
			listener.onDelta("Hel");
			listener.onError(new ApiException(ErrorCode.AI_UNAVAILABLE));
		};

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			events = stream.all();
		}

		assertThat(events).extracting(Event::name).containsExactly("ready", "delta", "error");
		assertThat(events.get(2).<String>read("$.code")).isEqualTo("AI_UNAVAILABLE");
		assertThat(events.get(2).<String>read("$.message")).isNotBlank();
		// Hoàn lượt xong trước khi gửi event error: đọc ngay không cần chờ.
		assertThat(chatCount(a)).isEqualTo(before);
		assertNothingSaved(id);
		assertThat(costTokens()).isEqualTo(costBefore);
	}

	@Test
	void chainExhaustedBeforeFirstDeltaIsAnErrorEventWithItsCode() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		gateway.behavior = (ctx, listener) -> listener.onError(new ApiException(ErrorCode.AI_CAPACITY_EXHAUSTED));

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			events = stream.all();
		}

		assertThat(events).extracting(Event::name).containsExactly("ready", "error");
		assertThat(events.get(1).<String>read("$.code")).isEqualTo("AI_CAPACITY_EXHAUSTED");
		assertThat(chatCount(a)).isEqualTo(before);
		assertNothingSaved(id);
	}

	@Test
	void gatewayThrowingBecomesAiUnavailableErrorAndRefunds() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		gateway.behavior = (ctx, listener) -> {
			listener.onDelta("Hi");
			throw new IllegalStateException("boom");
		};

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			events = stream.all();
		}

		assertThat(events).extracting(Event::name).containsExactly("ready", "delta", "error");
		assertThat(events.get(2).<String>read("$.code")).isEqualTo("AI_UNAVAILABLE");
		assertThat(chatCount(a)).isEqualTo(before);
		assertNothingSaved(id);
	}

	@Test
	void answerWithOnlySuggestionsIsAnErrorNotASavedEmptyMessage() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		gateway.behavior = (ctx, listener) -> {
			String full = "<suggestions>" + ScriptedChatGateway.SUGGESTIONS + "</suggestions>";
			listener.onDelta(full);
			listener.onComplete(new ChatCompletion(full, Optional.empty(), ScriptedChatGateway.MODEL_KEY));
		};

		List<Event> events;
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			events = stream.all();
		}

		assertThat(events).extracting(Event::name).containsExactly("ready", "error");
		assertThat(chatCount(a)).isEqualTo(before);
		assertNothingSaved(id);
	}

	@Test
	void conversationWithNinetyNineMessagesIs422BeforeTheStream() throws Exception {
		UUID id = open(a);
		jdbc.update("update conversation set message_count = 99 where id = ?", id);
		long before = chatCount(a);

		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(422);
			assertThat(stream.header("content-type")).startsWith("application/problem+json");
			assertThat(JsonPath.<String>read(stream.body(), "$.code")).isEqualTo("CONVERSATION_FULL");
		}

		assertThat(gateway.contexts).isEmpty();
		assertThat(chatCount(a)).isEqualTo(before);
	}

	@Test
	void lastPairThatFitsIsAcceptedAndReachesExactlyOneHundred() throws Exception {
		UUID id = open(a);
		jdbc.update("update conversation set message_count = 98 where id = ?", id);

		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			assertThat(stream.all()).extracting(Event::name).last().isEqualTo("done");
		}

		assertThat(jdbc.queryForObject("select message_count from conversation where id = ?", Integer.class, id))
			.isEqualTo(100);
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(422);
		}
	}

	@Test
	void hundredAndFirstTurnIs429BeforeTheStreamAndDoesNotCallAi() throws Exception {
		UUID id = open(a);
		jdbc.update("update ai_usage_daily set chat_count = 100 where user_id = ?", a.id());

		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(429);
			assertThat(JsonPath.<String>read(stream.body(), "$.code")).isEqualTo("AI_QUOTA_EXCEEDED");
		}

		assertThat(chatCount(a)).isEqualTo(100);
		assertThat(gateway.contexts).isEmpty();
	}

	@Test
	void turnNumberHundredIsStillAccepted() throws Exception {
		UUID id = open(a);
		jdbc.update("update ai_usage_daily set chat_count = 99 where user_id = ?", a.id());

		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			List<Event> events = stream.all();
			assertThat(events).extracting(Event::name).last().isEqualTo("done");
			assertThat(events.get(events.size() - 1).<Integer>read("$.remainingToday")).isZero();
		}
		assertThat(chatCount(a)).isEqualTo(100);
	}

	@Test
	void costCapReachedIs503AiDisabledBeforeTheStreamWithoutSpendingATurn() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		jdbc.update("""
				insert into ai_cost_daily (day, provider, model, estimated_cost_usd) values (?, 'fake', 'fake-cap', ?)""",
				LocalDate.now(ZoneOffset.UTC), new BigDecimal("999"));
		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(503);
			assertThat(JsonPath.<String>read(stream.body(), "$.code")).isEqualTo("AI_DISABLED");
		}
		finally {
			jdbc.update("delete from ai_cost_daily where model = 'fake-cap'");
		}

		assertThat(chatCount(a)).isEqualTo(before);
		assertThat(gateway.contexts).isEmpty();
	}

	@Test
	void invalidContentIs400BeforeTheStreamAndCostsNothing() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		String[] bodies = { "{\"content\": \"\"}", "{\"content\": \"   \"}", "{}", "{\"content\": null}",
				"{\"content\": \"" + "x".repeat(501) + "\"}", "không phải json" };
		for (String body : bodies) {
			try (Stream stream = client.post(a, id, body)) {
				assertThat(stream.status()).as(body).isEqualTo(400);
			}
		}

		assertThat(chatCount(a)).isEqualTo(before);
		assertThat(gateway.contexts).isEmpty();
		try (Stream stream = client.post(a, id, "{\"content\": \"" + "x".repeat(500) + "\"}")) {
			assertThat(stream.all()).extracting(Event::name).last().isEqualTo("done");
		}
	}

	@Test
	void otherUsersOrMissingConversationIs404JsonBeforeTheStream() throws Exception {
		UUID bConversation = open(b);
		long before = chatCount(a);

		try (Stream stream = client.post(a, bConversation, "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(404);
			assertThat(stream.header("content-type")).startsWith("application/problem+json");
			assertThat(JsonPath.<String>read(stream.body(), "$.code")).isEqualTo("NOT_FOUND");
		}
		try (Stream stream = client.post(a, UUID.randomUUID(), "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(404);
		}
		try (Stream stream = client.post(a, "/api/v1/conversations/not-a-uuid/messages", "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(404);
		}

		assertThat(gateway.contexts).isEmpty();
		assertThat(chatCount(a)).isEqualTo(before);
		assertThat(jdbc.queryForObject("select count(*) from chat_message where conversation_id = ?", Integer.class,
				bConversation)).isEqualTo(1);
	}

	@Test
	void unauthenticatedIs401AndMissingCsrfIs403() throws Exception {
		UUID id = open(a);

		try (Stream stream = client.postAnonymous(id, "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(401);
		}
		try (Stream stream = client.postWithoutCsrf(a, id, "{\"content\": \"hi\"}")) {
			assertThat(stream.status()).isEqualTo(403);
			assertThat(JsonPath.<String>read(stream.body(), "$.code")).isEqualTo("CSRF_INVALID");
		}
		assertThat(gateway.contexts).isEmpty();
	}

	@Test
	void clientLeavingCancelsTheProviderCallDoesNotSaveAndRefunds() throws Exception {
		UUID id = open(a);
		long before = chatCount(a);
		AtomicBoolean cancelled = new AtomicBoolean();
		AtomicBoolean completed = new AtomicBoolean();
		gateway.behavior = (ctx, listener) -> {
			try {
				for (int i = 0; i < 200; i++) {
					listener.onDelta("word" + i + " ");
					Thread.sleep(25);
				}
				completed.set(true);
				listener.onComplete(new ChatCompletion("x", Optional.empty(), ScriptedChatGateway.MODEL_KEY));
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
				cancelled.set(true);
			}
			catch (RuntimeException ex) {
				// ProviderChain đóng kết nối tới nhà cung cấp khi onDelta ném lỗi.
				cancelled.set(true);
			}
		};

		try (Stream stream = client.post(a, id, "{\"content\": \"hi\"}")) {
			assertThat(stream.next().name()).isEqualTo("ready");
			assertThat(stream.next().name()).isEqualTo("delta");
		}

		eventually(cancelled::get, "lời gọi tới nhà cung cấp phải bị hủy");
		assertThat(completed).isFalse();
		eventually(() -> chatCount(a) == before, "lượt phải được hoàn");
		assertNothingSaved(id);
	}

	@Test
	void sixSimultaneousStreamsDoNotStarveOtherApisOrThePool() throws Exception {
		List<UUID> conversations = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			conversations.add(open(a));
		}
		CountDownLatch inFlight = new CountDownLatch(6);
		gateway.behavior = (ctx, listener) -> {
			inFlight.countDown();
			try {
				for (int i = 0; i < 25; i++) {
					listener.onDelta("w" + i + " ");
					Thread.sleep(100);
				}
				listener.onComplete(new ChatCompletion("w", Optional.empty(), ScriptedChatGateway.MODEL_KEY));
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
		};
		HikariDataSource pool = dataSource.unwrap(HikariDataSource.class);
		assertThat(pool.getMaximumPoolSize()).isEqualTo(5);

		ExecutorService threads = Executors.newFixedThreadPool(6);
		try {
			List<Future<List<Event>>> streams = new ArrayList<>();
			for (UUID conversation : conversations) {
				streams.add(threads.submit(() -> {
					try (Stream stream = client.post(a, conversation, "{\"content\": \"hi\"}")) {
						return stream.all();
					}
				}));
			}
			assertThat(inFlight.await(10, TimeUnit.SECONDS)).as("6 stream đang chạy").isTrue();

			// Trong lúc 6 stream đang chạy, API khác vẫn trả lời nhanh và stream không giữ kết nối DB.
			int maxActive = 0;
			long slowest = 0;
			for (int i = 0; i < 15; i++) {
				long start = System.nanoTime();
				try (Stream me = client.getAs(a, "/api/v1/auth/me")) {
					assertThat(me.status()).isEqualTo(200);
					me.body();
				}
				slowest = Math.max(slowest, (System.nanoTime() - start) / 1_000_000);
				maxActive = Math.max(maxActive, pool.getHikariPoolMXBean().getActiveConnections());
				Thread.sleep(50);
			}
			assertThat(slowest).as("GET /auth/me chậm nhất (ms) khi 6 stream đang chạy").isLessThan(1500);
			assertThat(maxActive).as("kết nối DB đang dùng khi stream chạy").isLessThanOrEqualTo(2);

			for (Future<List<Event>> stream : streams) {
				assertThat(stream.get(30, TimeUnit.SECONDS)).extracting(Event::name).last().isEqualTo("done");
			}
		}
		finally {
			threads.shutdownNow();
		}
		for (UUID conversation : conversations) {
			assertThat(jdbc.queryForObject("select message_count from conversation where id = ?", Integer.class,
					conversation)).isEqualTo(3);
		}
	}

	@Test
	void whenAllStreamSlotsAreBusyTheNextRequestIs503CapacityBeforeTheStreamAndKeepsItsTurn() throws Exception {
		int slots = 8;
		List<UUID> conversations = new ArrayList<>();
		for (int i = 0; i < slots; i++) {
			conversations.add(open(a));
		}
		UUID other = open(b);
		long bBefore = chatCount(b);
		CountDownLatch inFlight = new CountDownLatch(slots);
		CountDownLatch release = new CountDownLatch(1);
		AtomicInteger calls = new AtomicInteger();
		gateway.behavior = (ctx, listener) -> {
			calls.incrementAndGet();
			inFlight.countDown();
			try {
				release.await(30, TimeUnit.SECONDS);
				listener.onDelta("ok");
				listener.onComplete(new ChatCompletion("ok", Optional.empty(), ScriptedChatGateway.MODEL_KEY));
			}
			catch (InterruptedException ex) {
				Thread.currentThread().interrupt();
			}
		};

		ExecutorService threads = Executors.newFixedThreadPool(slots);
		try {
			List<Future<List<Event>>> streams = new ArrayList<>();
			for (UUID conversation : conversations) {
				streams.add(threads.submit(() -> {
					try (Stream stream = client.post(a, conversation, "{\"content\": \"hi\"}")) {
						return stream.all();
					}
				}));
			}
			assertThat(inFlight.await(10, TimeUnit.SECONDS)).isTrue();

			try (Stream stream = client.post(b, other, "{\"content\": \"hi\"}")) {
				assertThat(stream.status()).isEqualTo(503);
				assertThat(JsonPath.<String>read(stream.body(), "$.code")).isEqualTo("AI_CAPACITY_EXHAUSTED");
			}
			assertThat(chatCount(b)).isEqualTo(bBefore);
			assertThat(calls).hasValue(slots);

			release.countDown();
			for (Future<List<Event>> stream : streams) {
				assertThat(stream.get(30, TimeUnit.SECONDS)).extracting(Event::name).last().isEqualTo("done");
			}
		}
		finally {
			release.countDown();
			threads.shutdownNow();
		}
		// Hết chỗ rồi thì nhận lại bình thường.
		eventually(() -> {
			try (Stream stream = client.post(b, other, "{\"content\": \"hi\"}")) {
				return stream.status() == 200 && stream.all().stream().anyMatch(e -> e.name().equals("done"));
			}
			catch (Exception ex) {
				return false;
			}
		}, "stream mới phải được nhận lại sau khi các stream cũ xong");
	}

	private UUID open(Account account) throws Exception {
		String body = mockMvc.perform(account.json(post("/api/v1/conversations"), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private void assertNothingSaved(UUID conversationId) {
		assertThat(jdbc.queryForObject("select count(*) from chat_message where conversation_id = ?", Integer.class,
				conversationId)).isEqualTo(1);
		assertThat(jdbc.queryForObject("select message_count from conversation where id = ?", Integer.class,
				conversationId)).isEqualTo(1);
	}

	/** Token đã ghi hôm nay cho fake/fake-1 dạng {@code input/output} (0/0 khi chưa có dòng). */
	private String costTokens() {
		return jdbc.queryForObject("""
				select coalesce(sum(input_tokens), 0) || '/' || coalesce(sum(output_tokens), 0) from ai_cost_daily
				where day = ? and provider = 'fake' and model = 'fake-1'""", String.class,
				LocalDate.now(ZoneOffset.UTC));
	}

	private long chatCount(Account account) {
		List<Integer> rows = jdbc.queryForList("select chat_count from ai_usage_daily where user_id = ?",
				Integer.class, account.id());
		return rows.stream().mapToInt(Integer::intValue).sum();
	}

	private void insertMessage(UUID conversationId, String role, String content, String suggestions,
			long offsetSeconds) {
		jdbc.update("""
				insert into chat_message (conversation_id, role, content, suggestions, created_at)
				values (?, ?, ?, ?::jsonb, now() + make_interval(secs => ?))""", conversationId, role, content,
				suggestions, offsetSeconds);
	}

	private static void eventually(BooleanSupplier condition, String message) throws InterruptedException {
		long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
		while (System.nanoTime() < deadline) {
			if (condition.getAsBoolean()) {
				return;
			}
			Thread.sleep(50);
		}
		assertThat(condition.getAsBoolean()).as(message).isTrue();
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

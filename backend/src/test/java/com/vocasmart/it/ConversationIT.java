package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.ChatContext;
import com.vocasmart.ai.gateway.ChatStreamListener;
import com.vocasmart.ai.gateway.ConversationOpening;
import com.vocasmart.ai.gateway.Direction;
import com.vocasmart.ai.gateway.FakeAiGateway;
import com.vocasmart.ai.gateway.TranslationResult;
import com.vocasmart.chat.ChatMessage;
import com.vocasmart.chat.ChatRole;
import com.vocasmart.chat.ConversationService;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.it.TestAccounts.Account;

/**
 * API Chat: chủ đề gợi ý, mở đầu, danh sách, chi tiết, xóa hội thoại (PLAN Task 49, PRD 4.6, kiến trúc 5.2, 8.4).
 * Bật cờ {@code chat}; cổng AI là {@link ScriptedGateway} (mặc định trả như {@link FakeAiGateway}, đổi được kết quả
 * hoặc lỗi theo từng test). Khi tắt cờ xem {@link ConversationDisabledIT}.
 */
@SpringBootTest(properties = { "vocasmart.features.chat=true", "vocasmart.ai.providers.fake.type=fake",
		"vocasmart.ai.chains.chat[0].provider=fake", "vocasmart.ai.chains.chat[0].model=fake-1",
		"vocasmart.ai.chains.chat-opening[0].provider=fake", "vocasmart.ai.chains.chat-opening[0].model=fake-1",
		"vocasmart.ai.pricing[fake/fake-1].input=0", "vocasmart.ai.pricing[fake/fake-1].output=0" })
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, ConversationIT.GatewayConfig.class })
class ConversationIT {

	static final String BASE = "/api/v1/conversations";

	/** Người dùng mới có múi giờ mặc định Asia/Ho_Chi_Minh; ngày của hạn mức tính theo múi giờ này. */
	private static final ZoneId USER_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ScriptedGateway gateway;

	@Autowired
	ConversationService service;

	private Account a;

	private Account b;

	@BeforeEach
	void setUp() throws Exception {
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
		gateway.reset();
	}

	@Test
	void suggestedTopicsAreThreeFixedTopicsWithBothLanguages() throws Exception {
		mockMvc.perform(get("/api/v1/chat/suggested-topics").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items.length()").value(3))
			.andExpect(jsonPath("$.items[0].en").value("Ordering coffee at a cafe"))
			.andExpect(jsonPath("$.items[0].vi").value("Đặt đồ uống tại quán cà phê"))
			.andExpect(jsonPath("$.items[2].en").value("Checking in at an airport hotel"));
	}

	@Test
	void openingSavesConversationAndGreetingWithThreeSuggestionsAndCostsOneTurn() throws Exception {
		ResultActions created = mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"  Quán cà phê  \"}"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.characterName").value("Emma"))
			.andExpect(jsonPath("$.topicEn").value("Daily life"))
			.andExpect(jsonPath("$.topicVi").value("Cuộc sống hằng ngày"))
			.andExpect(jsonPath("$.messageCount").value(1))
			.andExpect(jsonPath("$.messages.length()").value(1))
			.andExpect(jsonPath("$.messages[0].role").value("ASSISTANT"))
			.andExpect(jsonPath("$.messages[0].content").value(
					"Hi! I'm Emma. Let's talk about your daily life. How was your day?"))
			.andExpect(jsonPath("$.messages[0].suggestions.length()").value(3))
			.andExpect(jsonPath("$.messages[0].suggestions[0].en").value("It was busy."))
			.andExpect(jsonPath("$.messages[0].suggestions[0].vi").value("Hôm nay bận rộn."));
		UUID id = UUID.fromString(JsonPath.read(created.andReturn().getResponse().getContentAsString(), "$.id"));

		assertThat(gateway.topics).containsExactly("Quán cà phê");
		assertThat(jdbc.queryForObject("select topic_input from conversation where id = ?", String.class, id))
			.isEqualTo("Quán cà phê");
		assertThat(jdbc.queryForObject("select message_count from conversation where id = ?", Integer.class, id))
			.isEqualTo(1);
		assertThat(jdbc.queryForObject("select count(*) from chat_message where conversation_id = ?", Integer.class,
				id)).isEqualTo(1);
		assertThat(chatCount(a)).isEqualTo(1);
		assertThat(chatCount(b)).isZero();
	}

	@Test
	void detailReturnsAllMessagesInOrderWithParsedSuggestions() throws Exception {
		UUID id = open(a);
		insertMessage(id, "USER", "I like coffee.", null, 10);
		insertMessage(id, "ASSISTANT", "Nice! What kind?", "[{\"en\":\"Latte.\",\"vi\":\"Cà phê sữa.\"}]", 20);

		mockMvc.perform(get(BASE + "/" + id).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(id.toString()))
			.andExpect(jsonPath("$.messages.length()").value(3))
			.andExpect(jsonPath("$.messages[*].role").value(contains("ASSISTANT", "USER", "ASSISTANT")))
			.andExpect(jsonPath("$.messages[1].content").value("I like coffee."))
			.andExpect(jsonPath("$.messages[1].suggestions").value(empty()))
			.andExpect(jsonPath("$.messages[2].suggestions.length()").value(1))
			.andExpect(jsonPath("$.messages[2].suggestions[0].vi").value("Cà phê sữa."));
	}

	@Test
	void listIsNewestFirstAndPaged() throws Exception {
		UUID first = open(a);
		UUID second = open(a);
		UUID third = open(a);
		open(b);
		// Cùng một tick đồng hồ vẫn phải ra đúng thứ tự: đặt updated_at rõ ràng.
		setUpdatedAt(first, 1000);
		setUpdatedAt(second, 3000);
		setUpdatedAt(third, 2000);

		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].id").value(contains(second.toString(), third.toString(), first.toString())))
			.andExpect(jsonPath("$.items[0].characterName").value("Emma"))
			.andExpect(jsonPath("$.items[0].messageCount").value(1))
			.andExpect(jsonPath("$.page").value(0))
			.andExpect(jsonPath("$.size").value(20))
			.andExpect(jsonPath("$.totalItems").value(3))
			.andExpect(jsonPath("$.totalPages").value(1));
		mockMvc.perform(get(BASE).param("page", "1").param("size", "2").with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items[*].id").value(contains(first.toString())))
			.andExpect(jsonPath("$.totalItems").value(3))
			.andExpect(jsonPath("$.totalPages").value(2));
		mockMvc.perform(get(BASE).param("size", "51").with(a.session())).andExpect(status().isBadRequest());
		mockMvc.perform(get(BASE).param("page", "-1").with(a.session())).andExpect(status().isBadRequest());
	}

	@Test
	void listIsEmptyForNewUser() throws Exception {
		mockMvc.perform(get(BASE).with(a.session()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.items").value(empty()))
			.andExpect(jsonPath("$.totalItems").value(0));
	}

	@Test
	void deleteRemovesConversationAndItsMessages() throws Exception {
		UUID id = open(a);
		insertMessage(id, "USER", "Hello", null, 10);
		UUID other = open(a);

		mockMvc.perform(a.json(delete(BASE + "/" + id), "")).andExpect(status().isNoContent());

		assertThat(jdbc.queryForObject("select count(*) from conversation where id = ?", Integer.class, id)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from chat_message where conversation_id = ?", Integer.class,
				id)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from conversation where id = ?", Integer.class, other))
			.isEqualTo(1);
		mockMvc.perform(get(BASE + "/" + id).with(a.session())).andExpect(status().isNotFound());
		mockMvc.perform(a.json(delete(BASE + "/" + id), ""))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
	}

	@Test
	void otherUsersConversationIs404AndUntouched() throws Exception {
		UUID id = open(b);

		mockMvc.perform(get(BASE + "/" + id).with(a.session()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("NOT_FOUND"));
		mockMvc.perform(a.json(delete(BASE + "/" + id), "")).andExpect(status().isNotFound());
		mockMvc.perform(get(BASE).with(a.session())).andExpect(jsonPath("$.items").value(empty()));
		assertThat(jdbc.queryForObject("select count(*) from conversation where id = ?", Integer.class, id))
			.isEqualTo(1);
		mockMvc.perform(get(BASE + "/not-a-uuid").with(a.session())).andExpect(status().isNotFound());
	}

	@Test
	void aiUnavailableRefundsTheTurnAndSavesNothing() throws Exception {
		gateway.next = () -> {
			throw new ApiException(ErrorCode.AI_UNAVAILABLE);
		};
		mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
		assertRefundedAndEmpty(a);
	}

	@Test
	void capacityExhaustedRefundsTheTurn() throws Exception {
		gateway.next = () -> {
			throw new ApiException(ErrorCode.AI_CAPACITY_EXHAUSTED);
		};
		mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.code").value("AI_CAPACITY_EXHAUSTED"));
		assertRefundedAndEmpty(a);
	}

	@Test
	void unexpectedGatewayErrorBecomesAiUnavailableAndRefunds() throws Exception {
		gateway.next = () -> {
			throw new IllegalStateException("boom");
		};
		mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
		assertRefundedAndEmpty(a);
	}

	@Test
	void unusableOpeningBecomesAiUnavailableAndRefunds() throws Exception {
		gateway.next = () -> new ConversationOpening("Emma", "Daily life", "Cuộc sống", "   ", List.of());
		mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
		assertRefundedAndEmpty(a);
	}

	@Test
	void hundredAndFirstTurnIsRejectedWithoutCallingAi() throws Exception {
		setChatCount(a, 99);
		mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"Travel\"}")).andExpect(status().isCreated());
		assertThat(chatCount(a)).isEqualTo(100);
		int calls = gateway.topics.size();

		mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("AI_QUOTA_EXCEEDED"));
		assertThat(chatCount(a)).isEqualTo(100);
		assertThat(gateway.topics).hasSize(calls);
		assertThat(jdbc.queryForObject("select count(*) from conversation where user_id = ?", Integer.class, a.id()))
			.isEqualTo(1);
	}

	@Test
	void costCapReachedReturnsAiDisabledWithoutSpendingATurn() throws Exception {
		LocalDate today = LocalDate.now(ZoneOffset.UTC);
		jdbc.update("""
				insert into ai_cost_daily (day, provider, model, estimated_cost_usd) values (?, 'fake', 'fake-cap', ?)""",
				today, new BigDecimal("999"));
		try {
			mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"Travel\"}"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("AI_DISABLED"));
			assertThat(chatCount(a)).isZero();
			assertThat(gateway.topics).isEmpty();
		}
		finally {
			jdbc.update("delete from ai_cost_daily where model = 'fake-cap'");
		}
	}

	@Test
	void invalidTopicIs400AndCostsNothing() throws Exception {
		String[] bodies = { "{\"topicInput\": \"\"}", "{\"topicInput\": \"   \"}", "{}", "{\"topicInput\": null}",
				"{\"topicInput\": \"" + "x".repeat(101) + "\"}", "không phải json" };
		for (String body : bodies) {
			mockMvc.perform(a.json(post(BASE), body)).andExpect(status().isBadRequest());
		}
		assertThat(chatCount(a)).isZero();
		assertThat(gateway.topics).isEmpty();
		mockMvc.perform(a.json(post(BASE), "{\"topicInput\": \"" + "x".repeat(100) + "\"}"))
			.andExpect(status().isCreated());
	}

	@Test
	void unauthenticatedRequestsAre401AndMissingCsrfIs403() throws Exception {
		UUID id = open(a);
		mockMvc.perform(get("/api/v1/chat/suggested-topics")).andExpect(status().isUnauthorized());
		mockMvc.perform(get(BASE)).andExpect(status().isUnauthorized());
		mockMvc.perform(get(BASE + "/" + id)).andExpect(status().isUnauthorized());
		mockMvc.perform(post(BASE).contentType("application/json").content("{\"topicInput\": \"x\"}"))
			.andExpect(status().is4xxClientError());
		mockMvc.perform(delete(BASE + "/" + id).with(a.session()))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
		mockMvc.perform(post(BASE).with(a.session()).contentType("application/json").content("{\"topicInput\": \"x\"}"))
			.andExpect(status().isForbidden())
			.andExpect(jsonPath("$.code").value("CSRF_INVALID"));
	}

	@Test
	void historyWindowIsSixLatestMessagesStartingWithUser() throws Exception {
		UUID id = open(a);
		// Lời chào (ASSISTANT) + 29 tin xen kẽ USER/ASSISTANT, tin cuối là USER: 30 tin.
		for (int i = 2; i <= 30; i++) {
			insertMessage(id, i % 2 == 0 ? "USER" : "ASSISTANT", "tin " + i, null, i * 10L);
		}
		List<ChatMessage> history = service.recentHistory(a.id(), id);

		// 6 tin gần nhất là 25..30 = A,U,A,U,A,U; bỏ ASSISTANT ở đầu còn 5 tin.
		assertThat(history).extracting(ChatMessage::getContent)
			.containsExactly("tin 26", "tin 27", "tin 28", "tin 29", "tin 30");
		assertThat(history.get(0).getRole()).isEqualTo(ChatRole.USER);
		assertThat(service.recentHistory(b.id(), id)).isEmpty();
	}

	private UUID open(Account account) throws Exception {
		String body = mockMvc.perform(account.json(post(BASE), "{\"topicInput\": \"Travel\"}"))
			.andExpect(status().isCreated())
			.andReturn()
			.getResponse()
			.getContentAsString();
		return UUID.fromString(JsonPath.read(body, "$.id"));
	}

	private void assertRefundedAndEmpty(Account account) {
		assertThat(chatCount(account)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from conversation where user_id = ?", Integer.class,
				account.id())).isZero();
	}

	private int chatCount(Account account) {
		List<Integer> rows = jdbc.queryForList("select chat_count from ai_usage_daily where user_id = ?",
				Integer.class, account.id());
		return rows.stream().mapToInt(Integer::intValue).sum();
	}

	private void setChatCount(Account account, int count) {
		jdbc.update("insert into ai_usage_daily (user_id, day, chat_count) values (?, ?, ?)", account.id(),
				LocalDate.now(USER_ZONE), count);
	}

	/** Chèn tin cách lời chào {@code offsetSeconds} giây để thứ tự không phụ thuộc đồng hồ. */
	private void insertMessage(UUID conversationId, String role, String content, String suggestions,
			long offsetSeconds) {
		jdbc.update("""
				insert into chat_message (conversation_id, role, content, suggestions, created_at)
				values (?, ?, ?, ?::jsonb, now() + make_interval(secs => ?))""", conversationId, role, content,
				suggestions, offsetSeconds);
	}

	private void setUpdatedAt(UUID conversationId, long epochSecondsOffset) {
		jdbc.update("update conversation set updated_at = ? where id = ?",
				java.sql.Timestamp.from(Instant.parse("2026-01-01T00:00:00Z").plusSeconds(epochSecondsOffset)),
				conversationId);
	}

	/** Cổng AI của test: mặc định như {@link FakeAiGateway}, {@link #next} thay kết quả hoặc ném lỗi. */
	static final class ScriptedGateway implements AiGateway {

		private final FakeAiGateway delegate = new FakeAiGateway();

		final List<String> topics = new ArrayList<>();

		volatile Supplier<ConversationOpening> next;

		void reset() {
			topics.clear();
			next = null;
		}

		@Override
		public ConversationOpening openConversation(String topicInput) {
			topics.add(topicInput);
			Supplier<ConversationOpening> scripted = next;
			return scripted != null ? scripted.get() : delegate.openConversation(topicInput);
		}

		@Override
		public TranslationResult translate(String text, Direction direction) {
			return delegate.translate(text, direction);
		}

		@Override
		public void streamChat(ChatContext context, ChatStreamListener listener) {
			delegate.streamChat(context, listener);
		}

	}

	@TestConfiguration
	static class GatewayConfig {

		@Bean
		@Primary
		ScriptedGateway scriptedGateway() {
			return new ScriptedGateway();
		}

	}

}

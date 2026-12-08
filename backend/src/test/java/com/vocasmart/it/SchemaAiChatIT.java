package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;

import com.vocasmart.ai.AiCostDailyRepository;
import com.vocasmart.ai.AiUsageDaily;
import com.vocasmart.ai.AiUsageDailyRepository;
import com.vocasmart.chat.ChatMessage;
import com.vocasmart.chat.ChatMessageRepository;
import com.vocasmart.chat.ChatRole;
import com.vocasmart.chat.Conversation;
import com.vocasmart.chat.ConversationRepository;

/**
 * Migration bảng AI và Chat (PLAN Task 43, kiến trúc mục 4.4): ràng buộc, xóa theo tài khoản và hội thoại, và
 * entity/repository khớp schema (context chạy với {@code ddl-auto=validate}). Xóa tài khoản qua API được kiểm ở
 * {@code UserSettingsIT}.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class SchemaAiChatIT {

	private static final LocalDate DAY = LocalDate.of(2026, 12, 7);

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	ConversationRepository conversations;

	@Autowired
	ChatMessageRepository messages;

	@Autowired
	AiUsageDailyRepository usage;

	@Autowired
	AiCostDailyRepository costs;

	@Test
	void appliesV8AndChecksCorrectionAndMemoColumns() {
		List<String> versions = jdbc.queryForList(
				"select version from flyway_schema_history where success order by installed_rank", String.class);
		assertThat(versions).contains("8");
		UUID userId = insertUser();
		UUID conversationId = insertConversation(userId);
		jdbc.update("""
				insert into chat_message (conversation_id, role, content, correction)
				values (?, 'USER', 'I goed', '{"corrected":"I went","explanation":"x"}'::jsonb)""", conversationId);
		jdbc.update("insert into chat_message (conversation_id, role, content, memo) values (?, 'ASSISTANT', 'Ok', 'm')",
				conversationId);
		// Lời sửa câu chỉ đi với tin USER và phải là đối tượng; memo chỉ đi với tin ASSISTANT và không rỗng.
		assertThatThrownBy(() -> jdbc.update("""
				insert into chat_message (conversation_id, role, content, correction)
				values (?, 'ASSISTANT', 'x', '{"corrected":"y"}'::jsonb)""", conversationId))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update("""
				insert into chat_message (conversation_id, role, content, correction)
				values (?, 'USER', 'x', '["y"]'::jsonb)""", conversationId))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update(
				"insert into chat_message (conversation_id, role, content, memo) values (?, 'USER', 'x', 'm')",
				conversationId))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update(
				"insert into chat_message (conversation_id, role, content, memo) values (?, 'ASSISTANT', 'x', '  ')",
				conversationId))
			.isInstanceOf(DataIntegrityViolationException.class);
		jdbc.update("delete from app_user where id = ?", userId);
	}

	@Test
	void appliesV7() {
		List<String> versions = jdbc.queryForList(
				"select version from flyway_schema_history where success order by installed_rank", String.class);
		assertThat(versions).contains("7");
	}

	// ---------------------------------------------------------------- conversation

	@Test
	void conversationDefaultsToZeroMessages() {
		UUID user = insertUser();
		UUID conversation = insertConversation(user);
		assertThat(jdbc.queryForObject("select message_count from conversation where id = ?", Integer.class,
				conversation))
			.isZero();
	}

	@Test
	void conversationTextsMustNotBeBlankAndTopicInputIsLimited() {
		UUID user = insertUser();
		assertThatThrownBy(() -> insertConversation(user, "  ", "Travel", "Du lịch", "Tom"))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertConversation(user, "Travel", " ", "Du lịch", "Tom"))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertConversation(user, "Travel", "Travel", " ", "Tom"))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertConversation(user, "Travel", "Travel", "Du lịch", " "))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertConversation(user, "x".repeat(101), "Travel", "Du lịch", "Tom"))
			.isInstanceOf(DataIntegrityViolationException.class);
		insertConversation(user, "x".repeat(100), "Travel", "Du lịch", "Tom");
	}

	@Test
	void messageCountStaysBetweenZeroAndHundred() {
		UUID user = insertUser();
		UUID conversation = insertConversation(user);
		jdbc.update("update conversation set message_count = 100 where id = ?", conversation);
		assertThatThrownBy(() -> jdbc.update("update conversation set message_count = 101 where id = ?", conversation))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update("update conversation set message_count = -1 where id = ?", conversation))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void conversationRequiresExistingUser() {
		assertThatThrownBy(() -> insertConversation(UUID.randomUUID()))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void conversationListIsIndexedByUserAndNewestFirst() {
		String definition = jdbc.queryForObject(
				"select indexdef from pg_indexes where indexname = 'conversation_user_updated_idx'", String.class);
		assertThat(definition).contains("(user_id, updated_at DESC)");
	}

	// ---------------------------------------------------------------- chat_message

	@Test
	void messageRoleMustBeUserOrAssistant() {
		UUID conversation = insertConversation(insertUser());
		insertMessage(conversation, "USER", "Hello");
		insertMessage(conversation, "ASSISTANT", "Hi there!");
		assertThatThrownBy(() -> insertMessage(conversation, "SYSTEM", "Bạn là nhân vật"))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void messageContentMustNotBeBlank() {
		UUID conversation = insertConversation(insertUser());
		assertThatThrownBy(() -> insertMessage(conversation, "USER", "   "))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void suggestionsMustBeJsonArrayOrNull() {
		UUID conversation = insertConversation(insertUser());
		jdbc.update("insert into chat_message (conversation_id, role, content, suggestions) "
				+ "values (?, 'ASSISTANT', 'Hi', '[\"Yes\", \"No\", \"Maybe\"]'::jsonb)", conversation);
		jdbc.update("insert into chat_message (conversation_id, role, content) values (?, 'USER', 'Hi')",
				conversation);
		assertThatThrownBy(() -> jdbc.update("insert into chat_message (conversation_id, role, content, suggestions) "
				+ "values (?, 'ASSISTANT', 'Hi', '{\"a\": 1}'::jsonb)", conversation))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void messageRequiresExistingConversation() {
		assertThatThrownBy(() -> insertMessage(UUID.randomUUID(), "USER", "Hello"))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void messagesAreIndexedByConversationAndCreationOrder() {
		String definition = jdbc.queryForObject(
				"select indexdef from pg_indexes where indexname = 'chat_message_conversation_created_idx'",
				String.class);
		assertThat(definition).contains("(conversation_id, created_at, id)");
	}

	@Test
	void deletingConversationDeletesItsMessagesOnly() {
		UUID user = insertUser();
		UUID gone = insertConversation(user);
		UUID kept = insertConversation(user);
		insertMessage(gone, "USER", "Bye");
		insertMessage(kept, "USER", "Stay");

		jdbc.update("delete from conversation where id = ?", gone);

		assertThat(messageCount(gone)).isZero();
		assertThat(messageCount(kept)).isEqualTo(1);
	}

	// ---------------------------------------------------------------- ai_usage_daily

	@Test
	void usageCountsDefaultToZeroAndCannotBeNegative() {
		UUID user = insertUser();
		jdbc.update("insert into ai_usage_daily (user_id, day) values (?, ?)", user, DAY);
		assertThat(jdbc.queryForObject("select chat_count + translate_count from ai_usage_daily where user_id = ?",
				Integer.class, user))
			.isZero();
		assertThatThrownBy(() -> jdbc.update("update ai_usage_daily set chat_count = -1 where user_id = ?", user))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc.update("update ai_usage_daily set translate_count = -1 where user_id = ?", user))
			.isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void usageIsUniquePerUserAndDay() {
		UUID user = insertUser();
		UUID other = insertUser();
		jdbc.update("insert into ai_usage_daily (user_id, day) values (?, ?)", user, DAY);
		assertThatThrownBy(() -> jdbc.update("insert into ai_usage_daily (user_id, day) values (?, ?)", user, DAY))
			.isInstanceOf(DataIntegrityViolationException.class);
		jdbc.update("insert into ai_usage_daily (user_id, day) values (?, ?)", user, DAY.plusDays(1));
		jdbc.update("insert into ai_usage_daily (user_id, day) values (?, ?)", other, DAY);
	}

	// ---------------------------------------------------------------- ai_cost_daily

	@Test
	void costIsUniquePerDayProviderAndModel() {
		String provider = "p" + UUID.randomUUID().toString().substring(0, 8);
		insertCost(provider, "model-a");
		assertThatThrownBy(() -> insertCost(provider, "model-a")).isInstanceOf(DataIntegrityViolationException.class);
		insertCost(provider, "model-b");
		insertCost(provider + "x", "model-a");
	}

	@Test
	void costDefaultsToZeroAndRejectsNegativesAndBlanks() {
		String provider = "p" + UUID.randomUUID().toString().substring(0, 8);
		jdbc.update("insert into ai_cost_daily (day, provider, model) values (?, ?, 'm')", DAY, provider);
		assertThat(jdbc.queryForObject(
				"select input_tokens + output_tokens + estimated_cost_usd from ai_cost_daily where provider = ?",
				BigDecimal.class, provider))
			.isEqualByComparingTo("0");
		assertThatThrownBy(() -> jdbc.update("update ai_cost_daily set input_tokens = -1 where provider = ?", provider))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(
				() -> jdbc.update("update ai_cost_daily set output_tokens = -1 where provider = ?", provider))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> jdbc
			.update("update ai_cost_daily set estimated_cost_usd = -0.01 where provider = ?", provider))
			.isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertCost(" ", "m")).isInstanceOf(DataIntegrityViolationException.class);
		assertThatThrownBy(() -> insertCost(provider + "y", " ")).isInstanceOf(DataIntegrityViolationException.class);
	}

	@Test
	void costIsSystemWideWithoutUserColumn() {
		assertThat(jdbc.queryForObject("""
				select count(*) from information_schema.columns
				where table_schema = 'public' and table_name = 'ai_cost_daily' and column_name like '%user%'""",
				Integer.class))
			.isZero();
	}

	// ---------------------------------------------------------------- xóa tài khoản

	@Test
	void deletingUserDeletesConversationsMessagesAndUsageButKeepsOthersAndCosts() {
		UUID alice = insertUser();
		UUID bob = insertUser();
		UUID aliceConversation = insertConversation(alice);
		UUID bobConversation = insertConversation(bob);
		insertMessage(aliceConversation, "USER", "Hello");
		insertMessage(bobConversation, "USER", "Hello");
		jdbc.update("insert into ai_usage_daily (user_id, day, chat_count) values (?, ?, 3)", alice, DAY);
		jdbc.update("insert into ai_usage_daily (user_id, day, chat_count) values (?, ?, 4)", bob, DAY);
		String provider = "p" + UUID.randomUUID().toString().substring(0, 8);
		insertCost(provider, "m");

		jdbc.update("delete from app_user where id = ?", alice);

		assertThat(jdbc.queryForObject("select count(*) from conversation where user_id = ?", Integer.class, alice))
			.isZero();
		assertThat(messageCount(aliceConversation)).isZero();
		assertThat(jdbc.queryForObject("select count(*) from ai_usage_daily where user_id = ?", Integer.class, alice))
			.isZero();
		assertThat(jdbc.queryForObject("select count(*) from conversation where user_id = ?", Integer.class, bob))
			.isEqualTo(1);
		assertThat(messageCount(bobConversation)).isEqualTo(1);
		assertThat(jdbc.queryForObject("select chat_count from ai_usage_daily where user_id = ?", Integer.class, bob))
			.isEqualTo(4);
		assertThat(jdbc.queryForObject("select count(*) from ai_cost_daily where provider = ?", Integer.class,
				provider))
			.isEqualTo(1);
	}

	// ---------------------------------------------------------------- entity và repository

	@Test
	void repositoriesRoundTripEntitiesAndFilterByOwner() {
		UUID alice = insertUser();
		UUID bob = insertUser();
		Instant now = Instant.parse("2026-12-07T01:00:00Z");
		Conversation conversation = conversations
			.saveAndFlush(new Conversation(alice, "du lịch", "Travel", "Du lịch", "Tom", now));
		conversations.saveAndFlush(new Conversation(alice, "công việc", "Work", "Công việc", "Anna", now.plusSeconds(5)));
		assertThat(conversation.getId()).isNotNull();
		assertThat(conversation.getMessageCount()).isZero();

		assertThat(conversations.findByIdAndUserId(conversation.getId(), alice)).isPresent();
		assertThat(conversations.findByIdAndUserId(conversation.getId(), bob)).isEmpty();
		assertThat(conversations.findByUserIdOrderByUpdatedAtDescIdDesc(alice)).extracting(Conversation::getTopicEn)
			.containsExactly("Work", "Travel");
		assertThat(conversations.countByUserId(bob)).isZero();

		messages.saveAndFlush(new ChatMessage(conversation.getId(), ChatRole.USER, "Hi", null, now));
		messages.saveAndFlush(new ChatMessage(conversation.getId(), ChatRole.ASSISTANT, "Hello!",
				"[\"Fine\",\"And you?\",\"Bye\"]", now.plusSeconds(1)));
		messages.saveAndFlush(new ChatMessage(conversation.getId(), ChatRole.USER, "Where to?", null,
				now.plusSeconds(2)));

		List<ChatMessage> all = messages.findByConversation(alice, conversation.getId());
		assertThat(all).extracting(ChatMessage::getContent).containsExactly("Hi", "Hello!", "Where to?");
		assertThat(all.get(1).getRole()).isEqualTo(ChatRole.ASSISTANT);
		assertThat(all.get(1).getSuggestions()).contains("Fine", "And you?", "Bye");
		assertThat(jdbc.queryForObject("select jsonb_array_length(suggestions) from chat_message where id = ?",
				Integer.class, all.get(1).getId()))
			.isEqualTo(3);
		assertThat(messages.findLatest(alice, conversation.getId(), PageRequest.of(0, 2)))
			.extracting(ChatMessage::getContent)
			.containsExactly("Where to?", "Hello!");
		assertThat(messages.findByConversation(bob, conversation.getId())).isEmpty();
		assertThat(messages.findLatest(bob, conversation.getId(), PageRequest.of(0, 6))).isEmpty();
	}

	@Test
	void usageAndCostRepositoriesReadRows() {
		UUID alice = insertUser();
		UUID bob = insertUser();
		jdbc.update("insert into ai_usage_daily (user_id, day, chat_count, translate_count) values (?, ?, 2, 5)",
				alice, DAY);
		assertThat(usage.findByUserIdAndDay(alice, DAY)).get().satisfies(row -> {
			assertThat(row.getChatCount()).isEqualTo(2);
			assertThat(row.getTranslateCount()).isEqualTo(5);
		});
		assertThat(usage.findByIdAndUserId(new AiUsageDaily.Key(alice, DAY), alice)).isPresent();
		assertThat(usage.findByIdAndUserId(new AiUsageDaily.Key(alice, DAY), bob)).isEmpty();
		assertThat(usage.findByUserIdAndDay(bob, DAY)).isEmpty();
		assertThat(usage.findByUserIdAndDay(alice, DAY.plusDays(1))).isEmpty();

		LocalDate costDay = LocalDate.of(2031, 1, 1);
		jdbc.update("insert into ai_cost_daily values (?, 'groq', 'm1', 100, 50, 0.100000)", costDay);
		jdbc.update("insert into ai_cost_daily values (?, 'gemini', 'm2', 10, 5, 0.250000)", costDay);
		assertThat(costs.findByDayOrderByProviderAscModelAsc(costDay)).extracting(c -> c.getProvider())
			.containsExactly("gemini", "groq");
		assertThat(costs.sumEstimatedCostUsd(costDay)).isEqualByComparingTo("0.35");
		assertThat(costs.sumEstimatedCostUsd(costDay.plusDays(1))).isEqualByComparingTo("0");
	}

	// ---------------------------------------------------------------- helpers

	private UUID insertUser() {
		String username = "u" + UUID.randomUUID().toString().replace("-", "").substring(0, 20);
		return jdbc.queryForObject("""
				insert into app_user (username, display_name, password_hash)
				values (?, 'Người dùng', 'hash') returning id""", UUID.class, username);
	}

	private UUID insertConversation(UUID userId) {
		return insertConversation(userId, "du lịch", "Travel", "Du lịch", "Tom");
	}

	private UUID insertConversation(UUID userId, String topicInput, String topicEn, String topicVi,
			String characterName) {
		return jdbc.queryForObject("""
				insert into conversation (user_id, topic_input, topic_en, topic_vi, character_name)
				values (?, ?, ?, ?, ?) returning id""", UUID.class, userId, topicInput, topicEn, topicVi,
				characterName);
	}

	private void insertMessage(UUID conversationId, String role, String content) {
		jdbc.update("insert into chat_message (conversation_id, role, content) values (?, ?, ?)", conversationId,
				role, content);
	}

	private void insertCost(String provider, String model) {
		jdbc.update("insert into ai_cost_daily (day, provider, model) values (?, ?, ?)", DAY, provider, model);
	}

	private int messageCount(UUID conversationId) {
		return jdbc.queryForObject("select count(*) from chat_message where conversation_id = ?", Integer.class,
				conversationId);
	}

}

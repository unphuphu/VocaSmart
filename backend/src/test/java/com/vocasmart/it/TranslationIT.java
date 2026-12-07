package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

import org.junit.jupiter.api.AfterEach;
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

import com.vocasmart.ai.gateway.AiGateway;
import com.vocasmart.ai.gateway.AiUsageListener;
import com.vocasmart.ai.gateway.ChatContext;
import com.vocasmart.ai.gateway.ChatStreamListener;
import com.vocasmart.ai.gateway.ConversationOpening;
import com.vocasmart.ai.gateway.Direction;
import com.vocasmart.ai.gateway.TranslationResult;
import com.vocasmart.ai.gateway.TranslationResult.Highlight;
import com.vocasmart.ai.gateway.Usage;
import com.vocasmart.common.error.ApiException;
import com.vocasmart.common.error.ErrorCode;
import com.vocasmart.it.TestAccounts.Account;

/**
 * API Dịch (PLAN Task 47, PRD 4.7, kiến trúc 5.5 và 8.5): hai chiều, giới hạn 500 ký tự, {@code remainingToday},
 * hạn mức 100 lượt/ngày, hoàn lượt khi AI lỗi, trần chi phí, chuẩn hóa {@code partOfSpeech}, và request tới AI không
 * chứa thông tin người dùng. Cổng AI là bản ghi lại tham số trong test (key giả chỉ để qua kiểm tra cấu hình, không có lời gọi mạng); cờ tắt xem {@link TranslationDisabledIT}.
 */
@SpringBootTest(properties = { "vocasmart.features.translation=true", "vocasmart.ai.providers.gemini.api-key=test-key",
		"vocasmart.ai.providers.groq.api-key=test-key", "vocasmart.ai.providers.cloudflare.api-key=test-key",
		"vocasmart.ai.providers.cloudflare.base-url=https://cloudflare.test/accounts/test/ai/v1" })
@AutoConfigureMockMvc
@Import({ TestcontainersConfiguration.class, TranslationIT.RecordingGatewayConfig.class })
class TranslationIT {

	static final String BASE = "/api/v1/translations";

	/** Một lần gọi {@code translate} mà cổng AI nhận được: toàn bộ tham số, để kiểm không có dữ liệu người dùng. */
	record Call(String text, Direction direction) {
	}

	/** Giống {@code SpringAiGateway}: báo usage cho {@link AiUsageListener} sau lần dịch thành công. */
	static class RecordingGateway implements AiGateway {

		private final AiUsageListener listener;

		RecordingGateway(AiUsageListener listener) {
			this.listener = listener;
		}

		final List<Call> calls = new CopyOnWriteArrayList<>();

		volatile Supplier<TranslationResult> next = RecordingGateway::sample;

		static TranslationResult sample() {
			return new TranslationResult("Xin chào", List.of(new Highlight("hello", "xin chào", "noun")),
					Optional.of(new Usage(12, 34)), "fake/fake-1");
		}

		@Override
		public TranslationResult translate(String text, Direction direction) {
			calls.add(new Call(text, direction));
			TranslationResult result = next.get();
			if (result.providerModelKey() != null && result.usage().isPresent()) {
				listener.onUsage(result.providerModelKey(), result.usage().get());
			}
			return result;
		}

		@Override
		public ConversationOpening openConversation(String topicInput) {
			throw new UnsupportedOperationException();
		}

		@Override
		public void streamChat(ChatContext context, ChatStreamListener listener) {
			throw new UnsupportedOperationException();
		}

	}

	@TestConfiguration(proxyBeanMethods = false)
	static class RecordingGatewayConfig {

		@Bean
		@Primary
		RecordingGateway recordingGateway(AiUsageListener listener) {
			return new RecordingGateway(listener);
		}

	}

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	RecordingGateway gateway;

	private Account a;

	@BeforeEach
	void setUp() throws Exception {
		a = new TestAccounts(mockMvc, jdbc).register();
		gateway.calls.clear();
		gateway.next = RecordingGateway::sample;
		jdbc.update("delete from ai_cost_daily");
	}

	@AfterEach
	void cleanUp() {
		jdbc.update("delete from ai_cost_daily");
	}

	private static String body(String text, String direction) {
		return "{\"text\": \"%s\", \"direction\": \"%s\"}".formatted(text, direction);
	}

	private int translateCount() {
		return jdbc.queryForObject("select coalesce(sum(translate_count), 0) from ai_usage_daily where user_id = ?",
				Integer.class, a.id());
	}

	@Test
	void translatesBothDirectionsAndCountsDown() throws Exception {
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.translation").value("Xin chào"))
			.andExpect(jsonPath("$.highlights", hasSize(1)))
			.andExpect(jsonPath("$.highlights[0].term").value("hello"))
			.andExpect(jsonPath("$.highlights[0].meaning").value("xin chào"))
			.andExpect(jsonPath("$.highlights[0].partOfSpeech").value("NOUN"))
			.andExpect(jsonPath("$.remainingToday").value(99));
		mockMvc.perform(a.json(post(BASE), body("Xin chào", "VI_EN")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.remainingToday").value(98));

		assertThat(gateway.calls).containsExactly(new Call("Hello", Direction.EN_TO_VI),
				new Call("Xin chào", Direction.VI_TO_EN));
		assertThat(translateCount()).isEqualTo(2);
	}

	@Test
	void textIsTrimmedBeforeGoingToAi() throws Exception {
		mockMvc.perform(a.json(post(BASE), body("  Hello  ", "EN_VI"))).andExpect(status().isOk());
		assertThat(gateway.calls).containsExactly(new Call("Hello", Direction.EN_TO_VI));
	}

	@Test
	void acceptsExactly500CharactersAndRejects501() throws Exception {
		mockMvc.perform(a.json(post(BASE), body("a".repeat(500), "EN_VI"))).andExpect(status().isOk());
		mockMvc.perform(a.json(post(BASE), body("a".repeat(501), "EN_VI")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.text").exists());
		assertThat(gateway.calls).hasSize(1);
		assertThat(translateCount()).isEqualTo(1);
	}

	@Test
	void invalidInputIs400WithFieldErrorsAndCostsNoQuota() throws Exception {
		mockMvc.perform(a.json(post(BASE), body("", "EN_VI")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
			.andExpect(jsonPath("$.errors.text").exists());
		mockMvc.perform(a.json(post(BASE), body("   ", "EN_VI")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.text").exists());
		mockMvc.perform(a.json(post(BASE), "{\"direction\": \"EN_VI\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.text").exists());
		mockMvc.perform(a.json(post(BASE), "{\"text\": \"Hello\"}"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors.direction").exists());
		mockMvc.perform(a.json(post(BASE), body("Hello", "FR_VI")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
		assertThat(gateway.calls).isEmpty();
		assertThat(translateCount()).isZero();
	}

	@Test
	void the101stTranslationIs429AndGatewayIsNotCalled() throws Exception {
		for (int i = 0; i < 100; i++) {
			mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.remainingToday").value(99 - i));
		}
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("AI_QUOTA_EXCEEDED"));
		assertThat(gateway.calls).hasSize(100);
		assertThat(translateCount()).isEqualTo(100);
	}

	@Test
	void quotaIsPerUser() throws Exception {
		Account b = new TestAccounts(mockMvc, jdbc).register();
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI"))).andExpect(status().isOk());
		mockMvc.perform(b.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.remainingToday").value(99));
	}

	@Test
	void unavailableAiIs502AndRefundsTheQuota() throws Exception {
		gateway.next = () -> {
			throw new ApiException(ErrorCode.AI_UNAVAILABLE);
		};
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
		assertThat(translateCount()).isZero();

		gateway.next = RecordingGateway::sample;
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.remainingToday").value(99));
	}

	@Test
	void exhaustedChainIs503AndRefundsTheQuota() throws Exception {
		gateway.next = () -> {
			throw new ApiException(ErrorCode.AI_CAPACITY_EXHAUSTED);
		};
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.code").value("AI_CAPACITY_EXHAUSTED"));
		assertThat(translateCount()).isZero();
	}

	@Test
	void unexpectedGatewayFailureIs502AndRefundsTheQuota() throws Exception {
		gateway.next = () -> {
			throw new IllegalStateException("boom");
		};
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
		assertThat(translateCount()).isZero();
	}

	@Test
	void blankTranslationIs502AndRefundsTheQuota() throws Exception {
		gateway.next = () -> new TranslationResult("  ", List.of());
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
		assertThat(translateCount()).isZero();
	}

	@Test
	void costCapReachedIs503AiDisabledWithoutQuotaOrGatewayCall() throws Exception {
		jdbc.update("""
				insert into ai_cost_daily (day, provider, model, estimated_cost_usd)
				values ((now() at time zone 'UTC')::date, 'gemini', 'gemini-2.5-flash', 1000)""");
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.code").value("AI_DISABLED"));
		assertThat(gateway.calls).isEmpty();
		assertThat(translateCount()).isZero();
	}

	@Test
	void recordsTokenUsageOfSuccessfulCallsExactlyOnce() throws Exception {
		// Cổng báo usage cho AiCostRecordingListener (một chỗ ghi duy nhất); service không ghi thêm.
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI"))).andExpect(status().isOk());
		assertThat(jdbc.queryForMap("""
				select input_tokens, output_tokens from ai_cost_daily where provider = 'fake' and model = 'fake-1'"""))
			.containsEntry("input_tokens", 12L)
			.containsEntry("output_tokens", 34L);
		mockMvc.perform(a.json(post(BASE), body("Hello again", "EN_VI"))).andExpect(status().isOk());
		assertThat(jdbc.queryForMap("""
				select input_tokens, output_tokens from ai_cost_daily where provider = 'fake' and model = 'fake-1'"""))
			.containsEntry("input_tokens", 24L)
			.containsEntry("output_tokens", 68L);
	}

	@Test
	void normalizesHighlights() throws Exception {
		List<Highlight> many = new ArrayList<>();
		many.add(new Highlight("give up", "từ bỏ", "phrasal verb"));
		many.add(new Highlight("run", "chạy", "verb phrase"));
		many.add(new Highlight("big", "to", "Adjective"));
		many.add(new Highlight("  ", "trống", "noun"));
		many.add(new Highlight("slow", "chậm", null));
		for (int i = 0; i < 20; i++) {
			many.add(new Highlight("w" + i, "nghĩa " + i, "NOUN"));
		}
		gateway.next = () -> new TranslationResult(" Xin chào ", many);
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI")))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.translation").value("Xin chào"))
			.andExpect(jsonPath("$.highlights", hasSize(10)))
			.andExpect(jsonPath("$.highlights[0].partOfSpeech").value("PHRASAL_VERB"))
			.andExpect(jsonPath("$.highlights[1].term").value("run"))
			.andExpect(jsonPath("$.highlights[1].partOfSpeech").doesNotExist())
			.andExpect(jsonPath("$.highlights[2].partOfSpeech").value("ADJECTIVE"))
			.andExpect(jsonPath("$.highlights[3].term").value("slow"))
			.andExpect(jsonPath("$.highlights[3].partOfSpeech").doesNotExist());
	}

	@Test
	void requestToAiCarriesOnlyTextAndDirection() throws Exception {
		mockMvc.perform(a.json(post(BASE), body("Hello", "EN_VI"))).andExpect(status().isOk());
		// Cổng AI chỉ nhận (text, direction): không có đường nào để tên đăng nhập hay userId lọt tới AI.
		assertThat(gateway.calls).singleElement().satisfies(call -> {
			assertThat(call.toString()).doesNotContain(a.username()).doesNotContain(a.id().toString());
		});
		assertThat(AiGateway.class.getMethods())
			.filteredOn(m -> m.getName().equals("translate"))
			.allSatisfy(m -> assertThat(m.getParameterTypes()).containsExactly(String.class, Direction.class));
	}

	@Test
	void requiresLogin() throws Exception {
		mockMvc.perform(post(BASE).contentType("application/json")
			.content(body("Hello", "EN_VI"))
			.with(RealCsrf.realCsrf(mockMvc)))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void requiresCsrf() throws Exception {
		mockMvc.perform(post(BASE).with(a.session()).contentType("application/json").content(body("Hello", "EN_VI")))
			.andExpect(status().isForbidden());
		assertThat(gateway.calls).isEmpty();
	}

}

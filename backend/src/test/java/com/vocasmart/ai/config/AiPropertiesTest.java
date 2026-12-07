package com.vocasmart.ai.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.config.AiProperties.Chains;
import com.vocasmart.ai.config.AiProperties.Price;
import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.ai.config.AiProperties.ProviderType;
import com.vocasmart.ai.config.AiProperties.QuotaWindow;
import com.vocasmart.common.config.FeatureProperties;

/** Kiểm tra cấu hình AI lúc khởi động (kiến trúc 8.2): mỗi điều kiện dừng một test, kiểm tra cả thông báo. */
class AiPropertiesTest {

	private static final FeatureProperties ALL_OFF = new FeatureProperties(false, false, false);

	private static final FeatureProperties CHAT_ON = new FeatureProperties(false, true, false);

	private static final FeatureProperties TRANSLATION_ON = new FeatureProperties(true, false, false);

	private static final ChainEntry GROQ = new ChainEntry("groq", "openai/gpt-oss-120b", "low");

	private static final String GROQ_KEY = "gsk-secret-value";

	private static Provider openAi(String apiKey, boolean devOnly) {
		return new Provider(ProviderType.OPENAI_COMPATIBLE, "https://example.test", apiKey, QuotaWindow.ROLLING_24H,
				null, devOnly);
	}

	/** Cấu hình hợp lệ: groq có key, mọi chuỗi chỉ gồm groq, đủ pricing. */
	private static AiProperties valid() {
		return props(Map.of("groq", openAi(GROQ_KEY, false)), new Chains(List.of(GROQ), List.of(GROQ), List.of(GROQ)),
				Map.of(GROQ.key(), new Price(0, 0)));
	}

	private static AiProperties props(Map<String, Provider> providers, Chains chains, Map<String, Price> pricing) {
		return new AiProperties(providers, chains, pricing, 0.66, null, null, null);
	}

	private static void assertFails(AiProperties ai, FeatureProperties features, boolean prod, String... fragments) {
		assertThatThrownBy(() -> AiConfigurationValidator.validate(ai, features, prod))
			.isInstanceOf(AiConfigurationException.class)
			.hasMessageContaining(fragments[0])
			.satisfies(ex -> {
				for (String fragment : fragments) {
					assertThat(ex.getMessage()).contains(fragment);
				}
				assertThat(ex.getMessage()).doesNotContain(GROQ_KEY);
			});
	}

	@Test
	void cauHinhHopLeKhongNemLoi() {
		assertThatCode(() -> AiConfigurationValidator.validate(valid(), new FeatureProperties(true, true, true), true))
			.doesNotThrowAnyException();
	}

	@Test
	void macDinhKhiThieuCauHinh() {
		AiProperties empty = new AiProperties(null, null, null, 0, null, null, null);
		assertThat(empty.attemptTimeout()).isEqualTo(Duration.ofSeconds(10));
		assertThat(empty.requestTimeout()).isEqualTo(Duration.ofSeconds(30));
		assertThat(empty.chat().historyWindow()).isEqualTo(6);
		assertThat(empty.chat().maxOutputTokens()).isEqualTo(600);
	}

	@Test
	void moiTinhNangTatKhongCanKeyChuoiHayGia() {
		AiProperties nothing = new AiProperties(null, null, null, 0, null, null, null);
		assertThatCode(() -> AiConfigurationValidator.validate(nothing, ALL_OFF, true)).doesNotThrowAnyException();
		// Kể cả khi có chuỗi sai (provider không khai báo, thiếu key, dev-only) mà tính năng tắt thì vẫn bỏ qua.
		AiProperties broken = props(Map.of("groq", openAi("", true)), new Chains(List.of(GROQ), List.of(), List.of()),
				Map.of());
		assertThatCode(() -> AiConfigurationValidator.validate(broken, ALL_OFF, true)).doesNotThrowAnyException();
	}

	@Test
	void chuoiRongKhiTinhNangBatThiDung() {
		AiProperties ai = props(Map.of("groq", openAi(GROQ_KEY, false)), new Chains(List.of(GROQ), List.of(), List.of()),
				Map.of(GROQ.key(), new Price(0, 0)));
		assertFails(ai, CHAT_ON, false, "chuỗi 'chat-opening' rỗng");
		assertFails(ai, TRANSLATION_ON, false, "chuỗi 'translation' rỗng");
	}

	@Test
	void chiXetChuoiCuaTinhNangDangBat() {
		// Chỉ bật dịch: chuỗi chat rỗng không phải lỗi.
		AiProperties ai = props(Map.of("groq", openAi(GROQ_KEY, false)), new Chains(List.of(), List.of(), List.of(GROQ)),
				Map.of(GROQ.key(), new Price(0, 0)));
		assertThatCode(() -> AiConfigurationValidator.validate(ai, TRANSLATION_ON, false)).doesNotThrowAnyException();
	}

	@Test
	void thieuDonGiaChoMucTrongChuoiThiDung() {
		AiProperties ai = props(Map.of("groq", openAi(GROQ_KEY, false)), new Chains(List.of(GROQ), List.of(GROQ), List.of(GROQ)),
				Map.of("groq/mot-model-khac", new Price(0, 0)));
		assertFails(ai, CHAT_ON, false, "thiếu đơn giá", "groq/openai/gpt-oss-120b");
	}

	@Test
	void thieuApiKeyCuaNhaCungCapTrongChuoiThiDung() {
		AiProperties ai = props(Map.of("groq", openAi("  ", false)), new Chains(List.of(GROQ), List.of(GROQ), List.of(GROQ)),
				Map.of(GROQ.key(), new Price(0, 0)));
		assertFails(ai, CHAT_ON, false, "thiếu api-key", "'groq'");
	}

	@Test
	void khongDoiKeyCuaNhaCungCapKhongDungTrongChuoi() {
		Map<String, Provider> providers = new HashMap<>();
		providers.put("groq", openAi(GROQ_KEY, false));
		providers.put("gemini", new Provider(ProviderType.OPENAI_COMPATIBLE, "https://example.test", "", QuotaWindow.DAILY,
				"America/Los_Angeles", false));
		AiProperties ai = props(providers, new Chains(List.of(GROQ), List.of(GROQ), List.of(GROQ)),
				Map.of(GROQ.key(), new Price(0, 0)));
		assertThatCode(() -> AiConfigurationValidator.validate(ai, CHAT_ON, true)).doesNotThrowAnyException();
	}

	@Test
	void thieuBaseUrlCuaNhaCungCapOpenAiCompatibleThiDung() {
		Provider noUrl = new Provider(ProviderType.OPENAI_COMPATIBLE, " ", GROQ_KEY, QuotaWindow.ROLLING_24H, null, false);
		AiProperties ai = props(Map.of("groq", noUrl), new Chains(List.of(GROQ), List.of(GROQ), List.of(GROQ)),
				Map.of(GROQ.key(), new Price(0, 0)));
		assertFails(ai, CHAT_ON, false, "thiếu base-url", "'groq'");
	}

	@Test
	void baseUrlCloudflareThieuAccountIdThiDung() {
		ChainEntry cf = new ChainEntry("cloudflare", "@cf/openai/gpt-oss-120b", "low");
		Provider cloudflare = new Provider(ProviderType.OPENAI_COMPATIBLE,
				"https://api.cloudflare.com/client/v4/accounts//ai/v1", "cf-token", QuotaWindow.DAILY, "UTC", false);
		AiProperties ai = props(Map.of("cloudflare", cloudflare), new Chains(List.of(cf), List.of(cf), List.of(cf)),
				Map.of(cf.key(), new Price(0, 0)));
		assertFails(ai, CHAT_ON, false, "account id", "AI_CLOUDFLARE_ACCOUNT_ID");
	}

	@Test
	void quotaWindowDailyPhaiCoMuiGioIanaHopLe() {
		for (String zone : new String[] { null, "", "Khong/CoThat" }) {
			Provider gemini = new Provider(ProviderType.OPENAI_COMPATIBLE, "https://example.test", GROQ_KEY,
					QuotaWindow.DAILY, zone, false);
			ChainEntry entry = new ChainEntry("gemini", "gemini-3.5-flash-lite", "minimal");
			AiProperties ai = props(Map.of("gemini", gemini), new Chains(List.of(entry), List.of(entry), List.of(entry)),
					Map.of(entry.key(), new Price(0, 0)));
			assertFails(ai, CHAT_ON, false, "quota-reset-zone", "'gemini'");
		}
	}

	@Test
	void reasoningEffortRongDuocCoiLaKhongCo() {
		assertThat(new ChainEntry("groq", "m", "  ").reasoningEffort()).isNull();
		assertThat(new ChainEntry("groq", "m", " low ").reasoningEffort()).isEqualTo("low");
	}

	@Test
	void nhaCungCapKhongKhaiBaoThiDung() {
		ChainEntry ghost = new ChainEntry("ghost", "m", null);
		AiProperties ai = props(Map.of("groq", openAi(GROQ_KEY, false)), new Chains(List.of(GROQ), List.of(GROQ), List.of(ghost)),
				Map.of(GROQ.key(), new Price(0, 0), ghost.key(), new Price(0, 0)));
		assertFails(ai, TRANSLATION_ON, false, "'ghost'", "chưa khai báo");
	}

	@Test
	void nhaCungCapDevOnlyTrenProdThiDung() {
		ChainEntry nvidia = new ChainEntry("nvidia", "meta/llama", null);
		AiProperties ai = props(Map.of("nvidia", openAi("nv-key", true)), new Chains(List.of(nvidia), List.of(nvidia), List.of(nvidia)),
				Map.of(nvidia.key(), new Price(0, 0)));
		assertFails(ai, CHAT_ON, true, "dev-only", "'nvidia'", "prod");
		// Ngoài prod thì được.
		assertThatCode(() -> AiConfigurationValidator.validate(ai, CHAT_ON, false)).doesNotThrowAnyException();
	}

	@Test
	void nhaCungCapFakeTrenProdThiDungKhongCanKey() {
		ChainEntry fake = new ChainEntry("fake", "fake-1", null);
		AiProperties ai = props(Map.of("fake", new Provider(ProviderType.FAKE, null, null, null, null, false)),
				new Chains(List.of(fake), List.of(fake), List.of(fake)), Map.of(fake.key(), new Price(0, 0)));
		assertFails(ai, CHAT_ON, true, "dev-only", "'fake'");
		// Ngoài prod: fake không cần key.
		assertThatCode(() -> AiConfigurationValidator.validate(ai, CHAT_ON, false)).doesNotThrowAnyException();
	}

	@Test
	void gomMoiLoiTrongMotThongBao() {
		AiProperties ai = props(Map.of("groq", openAi("", false)), new Chains(List.of(GROQ), List.of(), List.of()), Map.of());
		assertFails(ai, new FeatureProperties(true, true, false), false, "thiếu đơn giá", "thiếu api-key",
				"'chat-opening' rỗng", "'translation' rỗng");
	}

	@Test
	void toStringCuaProviderKhongInKey() {
		assertThat(openAi(GROQ_KEY, false).toString()).doesNotContain(GROQ_KEY);
	}

}

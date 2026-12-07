package com.vocasmart.ai.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.common.config.FeatureProperties;

/**
 * Kiểm tra cấu hình AI lúc khởi động (kiến trúc 8.2, Q12). Chỉ xét chuỗi của tính năng đang BẬT: chat bật thì xét
 * {@code chat} và {@code chat-opening}; dịch bật thì xét {@code translation}. Mọi tính năng AI tắt ⇒ không đòi gì.
 * Thông báo lỗi không bao giờ chứa giá trị key.
 */
@Component
public class AiConfigurationValidator implements InitializingBean {

	private final AiProperties ai;

	private final FeatureProperties features;

	private final boolean prod;

	public AiConfigurationValidator(AiProperties ai, FeatureProperties features, Environment environment) {
		this.ai = ai;
		this.features = features;
		this.prod = environment.acceptsProfiles(Profiles.of("prod"));
	}

	@Override
	public void afterPropertiesSet() {
		validate(ai, features, prod);
	}

	/** Ném {@link AiConfigurationException} gộp mọi lỗi tìm được. */
	public static void validate(AiProperties ai, FeatureProperties features, boolean prod) {
		Map<String, List<ChainEntry>> chains = new LinkedHashMap<>();
		if (features.chat()) {
			chains.put("chat", ai.chains().chat());
			chains.put("chat-opening", ai.chains().chatOpening());
		}
		if (features.translation()) {
			chains.put("translation", ai.chains().translation());
		}
		List<String> errors = new ArrayList<>();
		chains.forEach((name, chain) -> validateChain(ai, name, chain, prod, errors));
		if (!errors.isEmpty()) {
			throw new AiConfigurationException(
					"Cấu hình AI không hợp lệ (vocasmart.ai): " + String.join("; ", errors));
		}
	}

	private static void validateChain(AiProperties ai, String name, List<ChainEntry> chain, boolean prod,
			List<String> errors) {
		if (chain.isEmpty()) {
			errors.add("chuỗi '" + name + "' rỗng trong khi tính năng đang bật");
			return;
		}
		Set<String> reported = new HashSet<>();
		for (ChainEntry entry : chain) {
			Provider provider = ai.providers().get(entry.provider());
			if (provider == null) {
				report(reported, errors, "chuỗi '" + name + "' dùng nhà cung cấp '" + entry.provider()
						+ "' chưa khai báo trong providers");
				continue;
			}
			if (entry.model() == null || entry.model().isBlank()) {
				report(reported, errors, "chuỗi '" + name + "' có mục của '" + entry.provider() + "' thiếu model");
			}
			if (!ai.pricing().containsKey(entry.key())) {
				report(reported, errors, "chuỗi '" + name + "' thiếu đơn giá trong pricing cho '" + entry.key() + "'");
			}
			if (provider.requiresApiKey() && (provider.apiKey() == null || provider.apiKey().isBlank())) {
				report(reported, errors, "chuỗi '" + name + "' dùng nhà cung cấp '" + entry.provider()
						+ "' nhưng thiếu api-key");
			}
			if (prod && provider.isDevOnly()) {
				report(reported, errors, "chuỗi '" + name + "' dùng nhà cung cấp dev-only '" + entry.provider()
						+ "' ở profile prod");
			}
		}
	}

	private static void report(Set<String> reported, List<String> errors, String message) {
		if (reported.add(message)) {
			errors.add(message);
		}
	}

}

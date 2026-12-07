package com.vocasmart.ai.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.chat.client.autoconfigure.ChatClientAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiAudioSpeechAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiAudioTranscriptionAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiChatAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiEmbeddingAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiImageAutoConfiguration;
import org.springframework.ai.model.openai.autoconfigure.OpenAiModerationAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * Chứng minh cấu hình {@code spring.ai.*} trong {@code application.yml} cho phép khởi động khi KHÔNG có key nào
 * (kiến trúc 8.1, Q56): nạp mọi auto-configuration của starter {@code openai} với {@code application.yml} thật.
 * Không cần Docker, không gọi mạng.
 */
class SpringAiNoKeyStartupTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withInitializer(new ConfigDataApplicationContextInitializer())
		.withConfiguration(AutoConfigurations.of(OpenAiChatAutoConfiguration.class,
				OpenAiEmbeddingAutoConfiguration.class, OpenAiImageAutoConfiguration.class,
				OpenAiAudioSpeechAutoConfiguration.class, OpenAiAudioTranscriptionAutoConfiguration.class,
				OpenAiModerationAutoConfiguration.class, ChatClientAutoConfiguration.class));

	@Test
	void khoiDongKhongCoKeVaKhongCoBeanModelNaoCuaStarter() {
		runner.run(context -> {
			assertThat(context).hasNotFailed();
			assertThat(context).doesNotHaveBean(ChatModel.class);
			assertThat(context).doesNotHaveBean(ChatClient.Builder.class);
		});
	}

	@Test
	void doiChungKhiBatLaiAutoConfigurationThiThieuKeLamUngDungDung() {
		// Chứng tỏ test trên có nghĩa: thiếu spring.ai.model.*=none thì starter đòi key và dừng khởi động.
		runner
			.withPropertyValues("spring.ai.model.chat=openai", "spring.ai.model.embedding=openai",
					"spring.ai.model.image=openai", "spring.ai.model.audio.speech=openai",
					"spring.ai.model.audio.transcription=openai", "spring.ai.model.moderation=openai")
			.run(context -> assertThat(context).hasFailed());
	}

}

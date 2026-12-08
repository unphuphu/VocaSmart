package com.vocasmart.ai.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.vocasmart.ai.config.PromptTemplates;
import com.vocasmart.ai.gateway.ChatContext.Role;
import com.vocasmart.ai.gateway.ChatContext.Turn;
import com.vocasmart.ai.gateway.ChatStreamListener.ChatCompletion;
import com.vocasmart.common.error.ApiException;

class FakeAiGatewayTest {

	private final FakeAiGateway gateway = new FakeAiGateway();

	@Test
	void moDauHoiThoaiCoDuTruongVaBaGoiY() {
		ConversationOpening opening = gateway.openConversation("du lịch");
		assertThat(opening.characterName()).isNotBlank();
		assertThat(opening.topicEn()).isNotBlank();
		assertThat(opening.topicVi()).isNotBlank();
		assertThat(opening.greeting()).isNotBlank();
		assertThat(opening.suggestions()).hasSize(3).allSatisfy(s -> {
			assertThat(s.en()).isNotBlank();
			assertThat(s.vi()).isNotBlank();
		});
	}

	@Test
	void ketQuaCoDinhKhongPhuThuocDauVao() {
		assertThat(gateway.openConversation("a")).isEqualTo(gateway.openConversation("b"));
		assertThat(gateway.translate("x", Direction.EN_TO_VI)).isEqualTo(gateway.translate("y", Direction.EN_TO_VI));
	}

	@Test
	void dichHaiChieuTraBanDichVaTuNoiBat() {
		TranslationResult vi = gateway.translate("Hello", Direction.EN_TO_VI);
		TranslationResult en = gateway.translate("Xin chào", Direction.VI_TO_EN);
		assertThat(vi.translation()).isNotBlank().isNotEqualTo(en.translation());
		assertThat(vi.highlights()).isNotEmpty();
		assertThat(en.highlights()).allSatisfy(h -> assertThat(h.term()).isNotBlank());
	}

	@Test
	void streamChatGuiDeltaRoiHoanTatVaKhongBaoLoi() {
		List<String> deltas = new ArrayList<>();
		List<ChatCompletion> completions = new ArrayList<>();
		List<ApiException> errors = new ArrayList<>();
		gateway.streamChat(new ChatContext("Emma", "Daily life", List.of(new Turn(Role.USER, "Hi")), "How are you?"),
				new ChatStreamListener() {
					@Override
					public void onDelta(String text) {
						deltas.add(text);
					}

					@Override
					public void onComplete(ChatCompletion completion) {
						completions.add(completion);
					}

					@Override
					public void onError(ApiException error) {
						errors.add(error);
					}
				});
		assertThat(errors).isEmpty();
		assertThat(completions).hasSize(1);
		assertThat(String.join("", deltas)).isEqualTo(completions.get(0).fullText());
		assertThat(completions.get(0).fullText()).contains("<suggestions>").endsWith("</suggestions>");
		assertThat(completions.get(0).providerModelKey()).isEqualTo(FakeAiGateway.FAKE_MODEL_KEY);
	}

	@Test
	void promptChatSystemThayBienVaKhongConPlaceholder() {
		String prompt = PromptTemplates.render(PromptTemplates.CHAT_SYSTEM,
				java.util.Map.of("character_name", "Emma", "topic_en", "Daily life", "conversation_context", ""));
		assertThat(prompt).contains("Emma", "Daily life", "<suggestions>", "<correction>", "<memo>",
				"Never greet the learner again")
			.doesNotContain("{{")
			.doesNotContain("do not correct grammar");
	}

	@Test
	void giaTriChuaNgoacNhonKhongBiThayTiep() {
		String prompt = PromptTemplates.render(PromptTemplates.CHAT_SYSTEM, java.util.Map.of("character_name", "Emma",
				"topic_en", "{{character_name}}", "conversation_context", "memo {{topic_en}} $1 \\"));
		assertThat(prompt).contains("The conversation topic is: {{character_name}}.", "memo {{topic_en}} $1 \\");
	}

	@Test
	void mauConBienChuaThayThiNemLoi() {
		assertThatThrownBy(() -> PromptTemplates.render(PromptTemplates.CHAT_SYSTEM,
				java.util.Map.of("character_name", "Emma", "topic_en", "Daily life")))
			.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void streamChatSuaCauKhiCoTuSaiVaLuonCoMemo() {
		List<String> deltas = new ArrayList<>();
		ChatStreamListener listener = new ChatStreamListener() {
			@Override
			public void onDelta(String text) {
				deltas.add(text);
			}

			@Override
			public void onComplete(ChatCompletion completion) {
			}

			@Override
			public void onError(ApiException error) {
			}
		};
		gateway.streamChat(new ChatContext("Emma", "Daily life", List.of(), "I goed to \"the\" park"), listener);
		String full = String.join("", deltas);
		assertThat(full).contains("<correction>{\"corrected\":\"I went to \\\"the\\\" park\"", "<memo>");

		deltas.clear();
		gateway.streamChat(new ChatContext("Emma", "Daily life", List.of(), "I went to the park"), listener);
		assertThat(String.join("", deltas)).doesNotContain("<correction>").contains("<memo>");
	}

	@Test
	void promptDichVaMoDauKhongChuaDinhDanhNguoiDung() {
		String translation = PromptTemplates.render(PromptTemplates.TRANSLATION,
				java.util.Map.of("source_language", "English", "target_language", "Vietnamese"));
		String opening = PromptTemplates.render(PromptTemplates.CONVERSATION_OPENING, java.util.Map.of());
		for (String prompt : List.of(translation, opening,
				PromptTemplates.render(PromptTemplates.CHAT_SYSTEM, java.util.Map.of("character_name", "A", "topic_en", "B", "conversation_context", "")))) {
			assertThat(prompt.toLowerCase()).doesNotContain("username", "displayname", "userid", "user_id");
		}
		assertThat(translation).contains("English", "Vietnamese");
	}

}

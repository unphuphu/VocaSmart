package com.vocasmart.ai.gateway;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;

import com.openai.core.JsonValue;
import com.openai.models.completions.CompletionUsage;
import com.vocasmart.ai.config.AiProperties;
import com.vocasmart.ai.config.AiProperties.ChainEntry;
import com.vocasmart.ai.config.AiProperties.Provider;
import com.vocasmart.ai.config.AiProperties.ProviderType;
import com.vocasmart.ai.config.PromptTemplates;
import com.vocasmart.ai.gateway.TranslationResult.Highlight;
import com.vocasmart.ai.provider.ProviderChain;
import com.vocasmart.ai.provider.ProviderChain.Result;
import com.vocasmart.ai.provider.ProviderException;
import com.vocasmart.ai.provider.ProviderStreamClient;
import com.vocasmart.ai.provider.SpringAiErrors;

/**
 * {@link AiGateway} thật (kiến trúc 8.1): gọi qua {@link ProviderChain}.
 *
 * <ul>
 * <li>{@code openConversation} và {@code translate} gọi không stream bằng Spring AI {@code ChatClient} trên một
 * {@code OpenAiChatModel} cho mỗi mục của chuỗi ({@code baseUrl}, {@code apiKey}, {@code reasoningEffort} nằm trong
 * options, {@code maxRetries(0)} vì việc thử lại do chuỗi quyết định), rồi parse JSON bằng
 * {@code BeanOutputConverter} và validate lại; sai định dạng ⇒ chuyển mục.</li>
 * <li>{@code streamChat} dùng {@link ProviderStreamClient} (không dùng {@code ChatModel.stream()}, Q56).</li>
 * </ul>
 *
 * Key chỉ lấy từ cấu hình: key rỗng ⇒ mục bị coi là bị từ chối (401), không có key thay thế. Không log nội dung người
 * dùng hay AI; chỉ gửi bối cảnh hội thoại tới nhà cung cấp, không có username, displayName, userId (mục 8.7).
 */
public class SpringAiGateway implements AiGateway {

	/** Trần token đầu ra cho các lời gọi JSON (dịch, mở đầu): lớn hơn 600 của chat vì dịch 500 ký tự kèm highlight. */
	static final int JSON_MAX_OUTPUT_TOKENS = 1500;

	static final int MAX_TEXT = 2000;

	static final int MAX_HIGHLIGHTS = 5;

	/** 6 từ loại của ứng dụng (PRD 4.2, {@code PartOfSpeech}); giá trị khác bị bỏ khỏi highlight, không phải lỗi. */
	static final Set<String> PARTS_OF_SPEECH = Set.of("verb", "noun", "adjective", "adverb", "phrasal_verb", "phrase");

	record RawHighlight(String term, String meaning, String partOfSpeech) {
	}

	record RawTranslation(String translation, List<RawHighlight> highlights) {
	}

	record RawSuggestion(String en, String vi) {
	}

	record RawOpening(String characterName, String topicEn, String topicVi, String greeting,
			List<RawSuggestion> suggestions) {
	}

	/** Kết quả đã validate cùng token dùng. */
	private record Called<T>(T value, Usage usage) {
	}

	private final AiProperties properties;

	private final ProviderChain chain;

	private final ProviderStreamClient streamClient;

	private final AiUsageListener usageListener;

	private final Map<String, ChatClient> clients = new ConcurrentHashMap<>();

	public SpringAiGateway(AiProperties properties, ProviderChain chain, ProviderStreamClient streamClient,
			AiUsageListener usageListener) {
		this.properties = properties;
		this.chain = chain;
		this.streamClient = streamClient;
		this.usageListener = usageListener;
	}

	@Override
	public ConversationOpening openConversation(String topicInput) {
		String system = PromptTemplates.render(PromptTemplates.CONVERSATION_OPENING, Map.of());
		return callJson(properties.chains().chatOpening(), system, topicInput, RawOpening.class,
				SpringAiGateway::validateOpening).value().value();
	}

	@Override
	public TranslationResult translate(String text, Direction direction) {
		String source = direction == Direction.EN_TO_VI ? "English" : "Vietnamese";
		String target = direction == Direction.EN_TO_VI ? "Vietnamese" : "English";
		String system = PromptTemplates.render(PromptTemplates.TRANSLATION,
				Map.of("source_language", source, "target_language", target));
		Result<Called<TranslationResult>> result = callJson(properties.chains().translation(), system, text,
				RawTranslation.class, SpringAiGateway::validateTranslation);
		TranslationResult translation = result.value().value();
		// Usage cũng được điền vào kết quả cho nhất quán; chi phí đã được ghi qua AiUsageListener, service không ghi nữa.
		return new TranslationResult(translation.translation(), translation.highlights(),
				Optional.of(result.value().usage()), result.entry().key());
	}

	@Override
	public void streamChat(ChatContext context, ChatStreamListener listener) {
		String system = PromptTemplates.render(PromptTemplates.CHAT_SYSTEM, Map.of("character_name",
				context.characterName(), "topic_en", context.topicEn(), "conversation_context", conversationContext(context)));
		List<ProviderStreamClient.Message> messages = new ArrayList<>();
		messages.add(new ProviderStreamClient.Message("system", system));
		for (ChatContext.Turn turn : context.history()) {
			messages.add(new ProviderStreamClient.Message(
					turn.role() == ChatContext.Role.USER ? "user" : "assistant", turn.content()));
		}
		messages.add(new ProviderStreamClient.Message("user", context.userMessage()));
		chain.stream(properties.chains().chat(), (entry, timeout, onDelta) -> {
			Provider provider = usableProvider(entry);
			return streamClient.stream(new ProviderStreamClient.Request(provider.baseUrl(), provider.apiKey(),
					entry.model(), entry.reasoningEffort(), properties.chat().maxOutputTokens(), messages), timeout,
					onDelta);
		}, listener);
	}

	/**
	 * Bối cảnh ngoài cửa sổ lịch sử (Q58): lời chào đầu và ghi nhớ hội thoại mới nhất, để AI không chào lại hay hỏi lại
	 * khi 6 tin gần nhất không còn chứa phần đầu hội thoại. Rỗng khi không có gì.
	 */
	static String conversationContext(ChatContext context) {
		StringBuilder text = new StringBuilder();
		if (context.opening() != null && !context.opening().isBlank()) {
			text.append("You opened this conversation by saying: \"").append(oneLine(context.opening())).append("\"\n");
		}
		if (context.memo() != null && !context.memo().isBlank()) {
			text.append("Previous memo of the conversation (older messages are not shown to you): ")
				.append(oneLine(context.memo()))
				.append('\n');
		}
		return text.toString();
	}

	private static String oneLine(String value) {
		return value.strip().replaceAll("\\s+", " ");
	}

	private <R, T> Result<Called<T>> callJson(List<ChainEntry> entries, String system, String user, Class<R> rawType,
			Function<R, T> validator) {
		Result<Called<T>> result = chain.call(entries, entry -> {
			try {
				return callEntry(entry, system, user, rawType, validator);
			}
			catch (RuntimeException ex) {
				throw SpringAiErrors.map(ex);
			}
		});
		usageListener.onUsage(result.entry().key(), result.value().usage());
		return result;
	}

	private <R, T> Called<T> callEntry(ChainEntry entry, String system, String user, Class<R> rawType,
			Function<R, T> validator) {
		ChatResponse response = client(entry, JSON_MAX_OUTPUT_TOKENS).prompt()
			.system(system)
			.user(user)
			.call()
			.chatResponse();
		String text = response == null || response.getResult() == null ? null : response.getResult().getOutput().getText();
		if (text == null || text.isBlank()) {
			throw ProviderException.badOutput(null);
		}
		R raw;
		try {
			raw = new BeanOutputConverter<>(rawType).convert(text);
		}
		catch (RuntimeException ex) {
			throw ProviderException.badOutput(ex);
		}
		if (raw == null) {
			throw ProviderException.badOutput(null);
		}
		return new Called<>(validator.apply(raw), usage(response));
	}

	/** Một {@code ChatClient} cho mỗi mục; tạo khi dùng lần đầu nên khởi động không cần key. */
	private ChatClient client(ChainEntry entry, int maxTokens) {
		return clients.computeIfAbsent(entry.key() + "|" + entry.reasoningEffort() + "|" + maxTokens, k -> {
			Provider provider = usableProvider(entry);
			OpenAiChatOptions.Builder options = OpenAiChatOptions.builder()
				.baseUrl(provider.baseUrl())
				.apiKey(provider.apiKey())
				.model(entry.model())
				.maxTokens(maxTokens)
				.maxRetries(0)
				.timeout(properties.attemptTimeout());
			if (entry.reasoningEffort() != null) {
				options.reasoningEffort(entry.reasoningEffort());
			}
			return ChatClient.create(OpenAiChatModel.builder().options(options.build()).build());
		});
	}

	/** Nhà cung cấp gọi được: đã khai báo, tương thích OpenAI, có key trong cấu hình (không có key dự phòng). */
	private Provider usableProvider(ChainEntry entry) {
		Provider provider = properties.providers().get(entry.provider());
		if (provider == null || provider.type() != ProviderType.OPENAI_COMPATIBLE) {
			throw ProviderException.http(400, Map.of(), "");
		}
		if (provider.apiKey() == null || provider.apiKey().isBlank()) {
			throw ProviderException.http(401, Map.of(), "");
		}
		return provider;
	}

	private static Usage usage(ChatResponse response) {
		org.springframework.ai.chat.metadata.Usage usage = response.getMetadata().getUsage();
		if (usage == null) {
			return new Usage(0, 0);
		}
		double neurons = 0;
		if (usage.getNativeUsage() instanceof CompletionUsage native_) {
			JsonValue value = native_._additionalProperties().get("neurons");
			Object number = value == null ? null : value.asNumber().orElse(null);
			if (number instanceof Number n) {
				neurons = n.doubleValue();
			}
		}
		return Usage.of(orZero(usage.getPromptTokens()), orZero(usage.getCompletionTokens()),
				orZero(usage.getTotalTokens()), neurons);
	}

	private static long orZero(Integer value) {
		return value == null ? 0 : value;
	}

	static TranslationResult validateTranslation(RawTranslation raw) {
		String translation = raw.translation();
		if (translation == null || translation.isBlank() || translation.length() > MAX_TEXT) {
			throw ProviderException.badOutput(null);
		}
		List<Highlight> highlights = new ArrayList<>();
		if (raw.highlights() != null) {
			for (RawHighlight h : raw.highlights()) {
				if (highlights.size() == MAX_HIGHLIGHTS) {
					break;
				}
				if (h == null || blank(h.term()) || blank(h.meaning()) || h.term().length() > 200
						|| h.meaning().length() > 300) {
					continue;
				}
				highlights.add(new Highlight(h.term().strip(), h.meaning().strip(), partOfSpeech(h.partOfSpeech())));
			}
		}
		return new TranslationResult(translation.strip(), highlights);
	}

	/** Từ loại ngoài 6 giá trị (ví dụ "verb phrase", "preposition") ⇒ bỏ trường (kiến trúc 8.5), không chuyển mục. */
	static String partOfSpeech(String value) {
		if (value == null) {
			return null;
		}
		String normalized = value.strip().toLowerCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
		return PARTS_OF_SPEECH.contains(normalized) ? normalized : null;
	}

	static ConversationOpening validateOpening(RawOpening raw) {
		if (blank(raw.characterName()) || raw.characterName().length() > 100 || blank(raw.topicEn())
				|| raw.topicEn().length() > 200 || blank(raw.topicVi()) || raw.topicVi().length() > 200
				|| blank(raw.greeting()) || raw.greeting().length() > 500 || raw.suggestions() == null) {
			throw ProviderException.badOutput(null);
		}
		List<Suggestion> suggestions = new ArrayList<>();
		for (RawSuggestion s : raw.suggestions()) {
			if (s == null || blank(s.en()) || blank(s.vi()) || s.en().length() > 200 || s.vi().length() > 200) {
				throw ProviderException.badOutput(null);
			}
			if (suggestions.size() < 3) {
				suggestions.add(new Suggestion(s.en().strip(), s.vi().strip()));
			}
		}
		if (suggestions.size() != 3) {
			throw ProviderException.badOutput(null);
		}
		return new ConversationOpening(raw.characterName().strip(), raw.topicEn().strip(), raw.topicVi().strip(),
				raw.greeting().strip(), suggestions);
	}

	private static boolean blank(String value) {
		return value == null || value.isBlank();
	}

}

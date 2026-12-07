package spike;

import com.openai.errors.OpenAIServiceException;
import java.time.Duration;
import java.util.LinkedHashMap;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;

/** Spike Task 42: nhiều OpenAiChatModel khác base-url trong cùng ứng dụng (không auto-config ChatClient, không cần key thật). */
@SpringBootApplication
public class Spike {
  public record Tr(String translation, String partOfSpeech) {}

  static OpenAiChatModel model(String baseUrl, String model, String effort) {
    var o = OpenAiChatOptions.builder().baseUrl(baseUrl).apiKey("proxy-injected").model(model)
        .maxTokens(600).maxRetries(0).timeout(Duration.ofSeconds(30)).streamOptions(OpenAiChatOptions.StreamOptions.builder().includeUsage(true).includeObfuscation(false).build());
    if (effort != null) o.reasoningEffort(effort);
    return OpenAiChatModel.builder().options(o.build()).build();
  }

  public static void main(String[] a) {
    String cfId = System.getenv("AI_CLOUDFLARE_ACCOUNT_ID");
    try (ConfigurableApplicationContext ctx = SpringApplication.run(Spike.class, a)) {
      System.out.println("KHỞI ĐỘNG OK, không có key nào trong cấu hình. Bean ChatClient.Builder: " + ctx.getBeanNamesForType(ChatClient.Builder.class).length);
      var models = new LinkedHashMap<String, OpenAiChatModel>();
      models.put("groq/gpt-oss-120b", model("https://api.groq.com/openai/v1", "openai/gpt-oss-120b", "low"));
      models.put("gemini/3.5-flash-lite", model("https://generativelanguage.googleapis.com/v1beta/openai", "gemini-3.5-flash-lite", "minimal"));
      if (cfId != null) models.put("cf/llama-3.3-70b", model("https://api.cloudflare.com/client/v4/accounts/" + cfId + "/ai/v1", "@cf/meta/llama-3.3-70b-instruct-fp8-fast", null));
      for (var e : models.entrySet()) {
        System.out.println("\n### " + e.getKey());
        var client = ChatClient.create(e.getValue());
        try {
          long t0 = System.currentTimeMillis();
          ChatResponse r = e.getValue().call(new Prompt(new UserMessage("Say hi in 3 words.")));
          var u = r.getMetadata().getUsage();
          System.out.println("call: " + r.getResult().getOutput().getText() + " | " + (System.currentTimeMillis() - t0) + "ms | usage prompt=" + u.getPromptTokens() + " completion=" + u.getCompletionTokens() + " total=" + u.getTotalTokens());
          Tr tr = client.prompt().user("Translate 'to give up' into Vietnamese. Give partOfSpeech (noun|verb|adjective|adverb|other).").call().entity(Tr.class);
          System.out.println("entity(): " + tr);
          StringBuilder sb = new StringBuilder();
          var last = new ChatResponse[1];
          e.getValue().stream(new Prompt(new UserMessage("Name two fruits."))).doOnNext(c -> {
            last[0] = c;
            if (c.getResult() != null && c.getResult().getOutput().getText() != null) sb.append(c.getResult().getOutput().getText());
          }).blockLast();
          var su = last[0].getMetadata().getUsage();
          System.out.println("stream: '" + sb + "' usage cuối: prompt=" + su.getPromptTokens() + " completion=" + su.getCompletionTokens());
        } catch (Exception ex) {
          Throwable t = ex;
          while (t != null && !(t instanceof OpenAIServiceException)) t = t.getCause();
          String m = String.valueOf(ex.getMessage());
          System.out.println("LỖI " + ex.getClass().getName() + ": " + m.substring(0, Math.min(200, m.length())));
          if (t instanceof OpenAIServiceException se) System.out.println("  OpenAIServiceException status=" + se.statusCode() + " class=" + se.getClass().getSimpleName() + " headers=" + se.headers().names());
        }
      }
    }
  }
}

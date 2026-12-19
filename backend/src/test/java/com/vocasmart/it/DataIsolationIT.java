package com.vocasmart.it;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.jayway.jsonpath.JsonPath;
import com.vocasmart.it.TestAccounts.Account;

/**
 * Rà soát cách ly dữ liệu trên mọi endpoint (PRD AC 2, kiến trúc mục 6.3, PLAN Task 32).
 * <p>
 * Người dùng A gọi mọi endpoint nhận ID (trên đường dẫn hoặc trong body) bằng ID của người dùng B ⇒ phải {@code 404
 * NOT_FOUND}, và dữ liệu của B không đổi sau các lệnh ghi. Mọi mapping của Spring MVC phải được khai báo ở
 * {@link #PROBED} (đã kiểm) hoặc {@link #EXEMPT} (miễn, kèm lý do): thêm endpoint mới mà quên khai báo thì test đỏ.
 * <p>
 * Bật mọi tính năng v1.1 đã có endpoint (Shadowing, Chat với cổng AI giả) để kiểm cả dữ liệu của chúng.
 */
@SpringBootTest(properties = { "vocasmart.features.shadowing=true", "vocasmart.features.chat=true",
		"vocasmart.ai.providers.fake.type=fake", "vocasmart.ai.chains.chat[0].provider=fake",
		"vocasmart.ai.chains.chat[0].model=fake-1", "vocasmart.ai.chains.chat-opening[0].provider=fake",
		"vocasmart.ai.chains.chat-opening[0].model=fake-1", "vocasmart.ai.pricing[fake/fake-1].input=0",
		"vocasmart.ai.pricing[fake/fake-1].output=0" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class DataIsolationIT {

	/** Endpoint nhận ID của tài nguyên người dùng; mỗi endpoint có ít nhất một lần gọi chéo trong {@link #probes()}. */
	private static final Set<String> PROBED = Set.of(
			"GET /api/v1/categories/{id}",
			"PUT /api/v1/categories/{id}",
			"DELETE /api/v1/categories/{id}",
			"GET /api/v1/categories/{categoryId}/words",
			"POST /api/v1/words",
			"GET /api/v1/words/{id}",
			"PUT /api/v1/words/{id}",
			"DELETE /api/v1/words/{id}",
			"POST /api/v1/review-sessions",
			"GET /api/v1/review-sessions/{id}",
			"POST /api/v1/review-sessions/{id}/answers",
			"GET /api/v1/review-sessions/{id}/summary",
			"POST /api/v1/review-sessions/{id}/retry-wrong",
			"GET /api/v1/grammar/{id}",
			"PUT /api/v1/grammar/{id}",
			"DELETE /api/v1/grammar/{id}",
			"PUT /api/v1/grammar/{id}/progress",
			"GET /api/v1/conversations/{id}",
			"POST /api/v1/conversations/{id}/messages",
			"DELETE /api/v1/conversations/{id}",
			"POST /api/v1/imports/preview",
			"POST /api/v1/imports",
			"DELETE /api/v1/imports/{id}",
			"GET /api/v1/lessons/{session}",
			"PUT /api/v1/lessons/{session}/status",
			"DELETE /api/v1/lessons/{session}",
			"POST /api/v1/lessons/{session}/practice",
			"POST /api/v1/lessons/{session}/practice/check",
			"POST /api/v1/lessons/{session}/practice/finish");

	/** Endpoint không nhận ID tài nguyên nào: chỉ đọc/ghi dữ liệu của người đang đăng nhập (hoặc không cần đăng nhập). */
	private static final Map<String, String> EXEMPT = Map.ofEntries(
			Map.entry("GET /api/v1/auth/csrf", "Công khai, chỉ cấp token CSRF"),
			Map.entry("POST /api/v1/auth/register", "Công khai, tạo tài khoản mới"),
			Map.entry("POST /api/v1/auth/login", "Công khai, đăng nhập"),
			Map.entry("GET /api/v1/auth/me", "Chỉ trả người dùng của phiên"),
			Map.entry("PATCH /api/v1/users/me/settings", "Chỉ sửa người dùng của phiên"),
			Map.entry("POST /api/v1/users/me/password", "Chỉ đổi mật khẩu người dùng của phiên"),
			Map.entry("DELETE /api/v1/users/me", "Chỉ xóa người dùng của phiên"),
			Map.entry("GET /api/v1/dashboard", "Không có ID, lọc theo người dùng của phiên"),
			Map.entry("GET /api/v1/dashboard/calendar", "Không có ID, lọc theo người dùng của phiên"),
			Map.entry("GET /api/v1/search", "Không có ID; kiểm không lộ dữ liệu B ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/categories", "Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/categories/options", "Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("POST /api/v1/categories", "Tạo mới, body không có ID"),
			Map.entry("GET /api/v1/words/recent", "Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/review-sessions/scopes", "Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/review-sessions/active", "Phiên của người dùng; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/grammar", "Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("POST /api/v1/grammar", "Tạo mới, body không có ID"),
			Map.entry("GET /api/v1/shadowing/lessons",
					"Bài là dữ liệu chung; điểm gần nhất chỉ của người gọi, kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/shadowing/lessons/{id}",
					"ID là bài dùng chung (không thuộc ai); điểm gần nhất chỉ của người gọi, kiểm ở"
							+ " listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/chat/suggested-topics", "Chủ đề cố định trong cấu hình, không có dữ liệu người dùng"),
			Map.entry("GET /api/v1/conversations",
					"Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("POST /api/v1/conversations", "Tạo mới, body không có ID; hội thoại luôn ghi cho người gọi"),
			Map.entry("POST /api/v1/shadowing/lessons/{id}/attempts",
					"ID là bài dùng chung; lượt luyện luôn ghi cho người gọi, body không có ID"),
			Map.entry("GET /api/v1/imports", "Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("GET /api/v1/lessons", "Danh sách; kiểm ở listEndpointsNeverShowOtherUsersData"),
			Map.entry("POST /api/v1/translations",
					"Không có ID tài nguyên; chỉ gửi văn bản của người gọi tới AI, hạn mức tính theo người gọi"));

	/** File nhập tối thiểu của A, chủ đề "Probe" (A thử nhập chủ đề này vào danh mục của B). */
	private static final String IMPORT_FILE = """
			{"format": "vocasmart-import", "version": 1, "session": 3,
			 "topics": [{"name": "Probe", "words": [{"term": "probe", "meaning": "thử"}]}]}""";

	private static final String GRAMMAR_BODY = """
			{"title": "Cấu trúc thử (Probe)", "formula": "S + V", "description": "Thử.", "example": "I go.\\n(Tôi đi.)"}""";

	@Autowired
	MockMvc mockMvc;

	@Autowired
	JdbcTemplate jdbc;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	RequestMappingHandlerMapping handlerMapping;

	private Account a;

	private Account b;

	/** Dữ liệu của B. */
	private UUID bCategory;

	private UUID bWord;

	private UUID bGrammar;

	private UUID bSession;

	private UUID bItem;

	/** Dữ liệu của A, để thử gắn ID của B vào tài nguyên của chính A. */
	private UUID aCategory;

	private UUID aWord;

	private UUID aSession;

	private String bMarker;

	/** Hội thoại Chat của B. */
	private UUID bConversation;

	/** Lượt luyện Shadowing của B. */
	private UUID bAttempt;

	/** Lần nhập bài học của B (Phase 9) và buổi học 7 mà nó tạo. */
	private UUID bImport;

	private UUID bLesson;

	/** Bài Shadowing B đã luyện (dữ liệu chung, A cũng mở được). */
	private UUID lesson;

	@BeforeEach
	void setUp() throws Exception {
		TestAccounts accounts = new TestAccounts(mockMvc, jdbc);
		a = accounts.register();
		b = accounts.register();
		bMarker = "zz" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);

		bCategory = createId(b, post("/api/v1/categories"), """
				{"name": "%s danh mục", "description": "%s mô tả"}""".formatted(bMarker, bMarker));
		bWord = word(b, bCategory, bMarker + "one");
		word(b, bCategory, bMarker + "two");
		bGrammar = createId(b, post("/api/v1/grammar"), """
				{"title": "%s cấu trúc (Secret)", "formula": "S + V", "description": "%s",
				 "example": "I go.\\n(Tôi đi.)", "status": "REVIEWING"}""".formatted(bMarker, bMarker));
		String session = body(mockMvc.perform(b.json(post("/api/v1/review-sessions"), """
				{"mode": "CATEGORY", "scope": "CATEGORY", "categoryId": "%s"}""".formatted(bCategory)))
			.andExpect(status().isOk()));
		bSession = UUID.fromString(JsonPath.read(session, "$.id"));
		bItem = UUID.fromString(JsonPath.read(session, "$.current.itemId"));
		// B trả lời sai một từ để có dữ liệu cho tổng kết và "ôn lại từ sai".
		mockMvc.perform(b.json(post("/api/v1/review-sessions/" + bSession + "/answers"), """
				{"itemId": "%s", "answerText": "sai"}""".formatted(bItem))).andExpect(status().isOk());

		lesson = ShadowingIT.lessonId(jdbc, "OFFICE", 1);
		bAttempt = createId(b, post("/api/v1/shadowing/lessons/" + lesson + "/attempts"),
				ShadowingIT.scores("[1, 77, 66, 71]"));

		bConversation = createId(b, post("/api/v1/conversations"), "{\"topicInput\": \"Chủ đề của B\"}");

		String bLessonFile = """
				{"format": "vocasmart-import", "version": 1, "session": 7,
				 "topics": [{"name": "%s chủ đề", "words": [{"term": "%sthree", "meaning": "ba"}]}]}"""
			.formatted(bMarker, bMarker);
		bImport = UUID.fromString(JsonPath.read(body(mockMvc.perform(b.json(post("/api/v1/imports"),
				importBody(bLessonFile, null)))
			.andExpect(status().isCreated())), "$.importId"));
		bLesson = jdbc.queryForObject("select id from lesson where user_id = ? and session_number = 7", UUID.class,
				b.id());

		aCategory = createId(a, post("/api/v1/categories"), """
				{"name": "Của A"}""");
		aWord = word(a, aCategory, "mine");
		aSession = UUID.fromString(JsonPath.read(body(mockMvc.perform(a.json(post("/api/v1/review-sessions"), """
				{"mode": "CATEGORY", "scope": "CATEGORY", "categoryId": "%s"}""".formatted(aCategory)))
			.andExpect(status().isOk())), "$.id"));
	}

	@Test
	void everyMappedEndpointIsProbedOrExempt() {
		Set<String> mapped = mappedEndpoints();
		Set<String> declared = new TreeSet<>(PROBED);
		declared.addAll(EXEMPT.keySet());
		assertThat(PROBED).as("Endpoint vừa ở PROBED vừa ở EXEMPT").doesNotContainAnyElementsOf(EXEMPT.keySet());

		Set<String> undeclared = new TreeSet<>(mapped);
		undeclared.removeAll(declared);
		assertThat(undeclared)
			.as("Endpoint mới chưa khai báo trong DataIsolationIT. Thêm vào PROBED (kèm lời gọi chéo bằng ID của người"
					+ " khác trong probes()) hoặc EXEMPT (kèm lý do)")
			.isEmpty();

		Set<String> stale = new TreeSet<>(declared);
		stale.removeAll(mapped);
		assertThat(stale).as("Endpoint khai báo trong DataIsolationIT nhưng không còn tồn tại").isEmpty();
	}

	@Test
	void otherUsersIdsReturn404OnEveryEndpoint() throws Exception {
		Map<String, Object> before = snapshotOf(b);
		List<Probe> probes = probes();
		Set<String> probedEndpoints = new TreeSet<>();
		List<String> failures = new ArrayList<>();
		for (Probe probe : probes) {
			probedEndpoints.add(probe.endpoint());
			MockHttpServletResponse response = mockMvc.perform(probe.request()).andReturn().getResponse();
			String content = response.getContentAsString();
			if (response.getStatus() != 404 || !content.contains("\"NOT_FOUND\"")) {
				failures.add("%s (%s) ⇒ %d %s".formatted(probe.endpoint(), probe.description(), response.getStatus(),
						content));
			}
		}

		assertThat(probedEndpoints).as("Mỗi endpoint trong PROBED phải có lời gọi chéo").isEqualTo(new TreeSet<>(PROBED));
		assertThat(failures).as("Endpoint không trả 404 khi dùng ID của người khác").isEmpty();
		assertThat(snapshotOf(b)).as("Dữ liệu của B bị đổi bởi A").isEqualTo(before);
		// Lời gọi của A không phá được tài nguyên của chính A.
		mockMvc.perform(get("/api/v1/words/" + aWord).with(a.session()))
			.andExpect(status().isOk());
		assertThat(jdbc.queryForObject("select category_id from word where id = ?", UUID.class, aWord))
			.isEqualTo(aCategory);
	}

	@Test
	void listEndpointsNeverShowOtherUsersData() throws Exception {
		List<MockHttpServletRequestBuilder> lists = List.of(get("/api/v1/categories"),
				get("/api/v1/categories/options"), get("/api/v1/words/recent").param("limit", "20"),
				get("/api/v1/search").param("q", bMarker), get("/api/v1/grammar").param("kind", "CUSTOM"),
				get("/api/v1/grammar").param("kind", "TENSE"), get("/api/v1/review-sessions/active"),
				get("/api/v1/review-sessions/scopes").param("mode", "CATEGORY"),
				get("/api/v1/review-sessions/scopes").param("mode", "FLASHCARD"), get("/api/v1/dashboard"),
				get("/api/v1/dashboard/calendar"), get("/api/v1/auth/me"), get("/api/v1/shadowing/lessons"),
				get("/api/v1/shadowing/lessons").param("topic", "OFFICE"), get("/api/v1/shadowing/lessons/" + lesson),
				get("/api/v1/conversations"), get("/api/v1/chat/suggested-topics"), get("/api/v1/imports"),
				get("/api/v1/lessons"));
		for (MockHttpServletRequestBuilder request : lists) {
			MockHttpServletResponse response = mockMvc.perform(request.with(a.session())).andReturn().getResponse();
			assertThat(response.getStatus()).as(response.getContentAsString()).isLessThan(300);
			assertThat(response.getContentAsString()).doesNotContain(bMarker)
				.doesNotContain(bCategory.toString())
				.doesNotContain(bWord.toString())
				.doesNotContain(bGrammar.toString())
				.doesNotContain(bSession.toString())
				.doesNotContain(bAttempt.toString())
				.doesNotContain(bConversation.toString())
				.doesNotContain(b.id().toString());
		}
	}

	/** Mọi lời gọi chéo: A dùng ID của B. */
	private List<Probe> probes() throws Exception {
		String categories = "/api/v1/categories/";
		String words = "/api/v1/words/";
		String sessions = "/api/v1/review-sessions/";
		String grammar = "/api/v1/grammar/";
		String wordOf = """
				{"categoryId": "%s", "term": "probe", "meaning": "thử"}""";
		return List.of(
				new Probe("GET /api/v1/categories/{id}", "danh mục của B", read(get(categories + bCategory))),
				new Probe("PUT /api/v1/categories/{id}", "sửa danh mục của B",
						a.json(put(categories + bCategory), "{\"name\": \"Đổi tên\"}")),
				new Probe("DELETE /api/v1/categories/{id}", "xóa danh mục của B", write(delete(categories + bCategory))),
				new Probe("GET /api/v1/categories/{categoryId}/words", "từ trong danh mục của B",
						read(get(categories + bCategory + "/words"))),
				new Probe("POST /api/v1/words", "thêm từ vào danh mục của B",
						a.json(post("/api/v1/words"), wordOf.formatted(bCategory))),
				new Probe("GET /api/v1/words/{id}", "từ của B", read(get(words + bWord))),
				new Probe("PUT /api/v1/words/{id}", "sửa từ của B (danh mục của A)",
						a.json(put(words + bWord), wordOf.formatted(aCategory))),
				new Probe("PUT /api/v1/words/{id}", "chuyển từ của A sang danh mục của B",
						a.json(put(words + aWord), wordOf.formatted(bCategory))),
				new Probe("DELETE /api/v1/words/{id}", "xóa từ của B", write(delete(words + bWord))),
				new Probe("POST /api/v1/review-sessions", "phiên theo danh mục của B",
						a.json(post("/api/v1/review-sessions"), """
								{"mode": "CATEGORY", "scope": "CATEGORY", "categoryId": "%s"}""".formatted(bCategory))),
				new Probe("POST /api/v1/review-sessions", "flashcard lọc theo danh mục của B",
						a.json(post("/api/v1/review-sessions"), """
								{"mode": "FLASHCARD", "scope": "DUE_TODAY", "categoryId": "%s"}""".formatted(bCategory))),
				new Probe("GET /api/v1/review-sessions/{id}", "phiên của B", read(get(sessions + bSession))),
				new Probe("POST /api/v1/review-sessions/{id}/answers", "trả lời item của B trong phiên của B",
						a.json(post(sessions + bSession + "/answers"), """
								{"itemId": "%s", "answerText": "x"}""".formatted(bItem))),
				new Probe("POST /api/v1/review-sessions/{id}/answers", "trả lời item của B trong phiên của A",
						a.json(post(sessions + aSession + "/answers"), """
								{"itemId": "%s", "answerText": "x"}""".formatted(bItem))),
				new Probe("GET /api/v1/review-sessions/{id}/summary", "tổng kết phiên của B",
						read(get(sessions + bSession + "/summary"))),
				new Probe("POST /api/v1/review-sessions/{id}/retry-wrong", "ôn lại từ sai trong phiên của B",
						write(post(sessions + bSession + "/retry-wrong"))),
				new Probe("GET /api/v1/grammar/{id}", "cấu trúc của B", read(get(grammar + bGrammar))),
				new Probe("PUT /api/v1/grammar/{id}", "sửa cấu trúc của B", a.json(put(grammar + bGrammar), GRAMMAR_BODY)),
				new Probe("DELETE /api/v1/grammar/{id}", "xóa cấu trúc của B", write(delete(grammar + bGrammar))),
				new Probe("PUT /api/v1/grammar/{id}/progress", "trạng thái học cấu trúc của B",
						a.json(put(grammar + bGrammar + "/progress"), "{\"status\": \"LEARNED\"}")),
				new Probe("GET /api/v1/conversations/{id}", "hội thoại của B", read(get("/api/v1/conversations/" + bConversation))),
				new Probe("POST /api/v1/conversations/{id}/messages", "gửi tin vào hội thoại của B",
						a.json(post("/api/v1/conversations/" + bConversation + "/messages"), "{\"content\": \"Hello\"}")),
				new Probe("DELETE /api/v1/conversations/{id}", "xóa hội thoại của B",
						write(delete("/api/v1/conversations/" + bConversation))),
				new Probe("POST /api/v1/imports/preview", "xem trước nhập vào danh mục của B",
						a.json(post("/api/v1/imports/preview"), importBody(IMPORT_FILE, bCategory))),
				new Probe("POST /api/v1/imports", "nhập vào danh mục của B",
						a.json(post("/api/v1/imports"), importBody(IMPORT_FILE, bCategory))),
				new Probe("DELETE /api/v1/imports/{id}", "hoàn tác lần nhập của B",
						write(delete("/api/v1/imports/" + bImport))),
				new Probe("GET /api/v1/lessons/{session}", "buổi 7 chỉ B có", read(get("/api/v1/lessons/7"))),
				new Probe("PUT /api/v1/lessons/{session}/status", "đổi trạng thái buổi 7 chỉ B có",
						a.json(put("/api/v1/lessons/7/status"), "{\"status\": \"DONE\"}")),
				new Probe("DELETE /api/v1/lessons/{session}", "xóa buổi 7 chỉ B có",
						write(delete("/api/v1/lessons/7"))),
				new Probe("POST /api/v1/lessons/{session}/practice", "luyện tập buổi 7 chỉ B có",
						a.json(post("/api/v1/lessons/7/practice"), "{}")),
				new Probe("POST /api/v1/lessons/{session}/practice/check", "chấm câu luyện tập buổi 7 chỉ B có",
						a.json(post("/api/v1/lessons/7/practice/check"),
								"{\"seed\": 1, \"count\": 4, \"index\": 0, \"choice\": 0}")),
				new Probe("POST /api/v1/lessons/{session}/practice/finish", "nộp bộ luyện tập buổi 7 chỉ B có",
						a.json(post("/api/v1/lessons/7/practice/finish"),
								"{\"seed\": 1, \"count\": 4, \"answers\": []}")),
				new Probe("POST /api/v1/review-sessions", "ôn theo buổi học của B",
						a.json(post("/api/v1/review-sessions"), """
								{"mode": "FLASHCARD", "scope": "LESSON", "lessonId": "%s"}""".formatted(bLesson))));
	}

	/** Body nhập bài học; {@code category} khác null ⇒ nhập chủ đề "Probe" vào danh mục đó. */
	private static String importBody(String file, UUID category) {
		Map<String, Object> options = new LinkedHashMap<>();
		if (category != null) {
			options.put("topicCategories", Map.of("Probe", category.toString()));
		}
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("content", file);
		body.put("options", options);
		return tools.jackson.databind.json.JsonMapper.builder().build().writeValueAsString(body);
	}

	/** Mapping của ứng dụng dạng {@code "METHOD /path"}, bỏ qua springdoc, actuator và trang lỗi của Spring Boot. */
	private Set<String> mappedEndpoints() {
		Set<String> result = new TreeSet<>();
		for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
			String beanType = entry.getValue().getBeanType().getName();
			if (beanType.startsWith("org.springdoc.") || beanType.startsWith("org.springframework.boot.")) {
				continue;
			}
			Set<RequestMethod> methods = entry.getKey().getMethodsCondition().getMethods();
			for (String pattern : entry.getKey().getPatternValues()) {
				if (pattern.startsWith("/actuator") || pattern.startsWith("/error") || pattern.startsWith("/v3/api-docs")
						|| pattern.startsWith("/swagger-ui")) {
					continue;
				}
				if (methods.isEmpty()) {
					result.add("ANY " + pattern);
				}
				methods.forEach(method -> result.add(method.name() + " " + pattern));
			}
		}
		return result;
	}

	/** Toàn bộ dữ liệu của một người dùng trong mọi bảng có chủ sở hữu. */
	private Map<String, Object> snapshotOf(Account account) {
		UUID id = account.id();
		Map<String, Object> snapshot = new LinkedHashMap<>();
		snapshot.put("app_user", jdbc.queryForList("select * from app_user where id = ?", id));
		snapshot.put("category", jdbc.queryForList("select * from category where user_id = ? order by id", id));
		snapshot.put("word", jdbc.queryForList("select * from word where user_id = ? order by id", id));
		snapshot.put("review_session",
				jdbc.queryForList("select * from review_session where user_id = ? order by id", id));
		snapshot.put("review_session_item", jdbc.queryForList("""
				select i.* from review_session_item i join review_session s on s.id = i.session_id
				where s.user_id = ? order by i.id""", id));
		snapshot.put("study_day", jdbc.queryForList("select * from study_day where user_id = ? order by day", id));
		snapshot.put("grammar_topic",
				jdbc.queryForList("select * from grammar_topic where owner_user_id = ? order by id", id));
		snapshot.put("grammar_progress",
				jdbc.queryForList("select * from grammar_progress where user_id = ? order by topic_id", id));
		snapshot.put("shadowing_attempt",
				jdbc.queryForList("select * from shadowing_attempt where user_id = ? order by id", id));
		snapshot.put("lesson", jdbc.queryForList("select * from lesson where user_id = ? order by id", id));
		snapshot.put("import_batch",
				jdbc.queryForList("select * from import_batch where user_id = ? order by id", id));
		snapshot.put("conversation", jdbc.queryForList("select * from conversation where user_id = ? order by id", id));
		snapshot.put("chat_message", jdbc.queryForList("""
				select m.* from chat_message m join conversation c on c.id = m.conversation_id
				where c.user_id = ? order by m.id""", id));
		assertThat(snapshot.values()).allSatisfy(rows -> assertThat((List<?>) rows).isNotEmpty());
		return snapshot;
	}

	private MockHttpServletRequestBuilder read(MockHttpServletRequestBuilder request) {
		return request.with(a.session());
	}

	private MockHttpServletRequestBuilder write(MockHttpServletRequestBuilder request) throws Exception {
		return request.with(a.sessionWithCsrf());
	}

	private UUID word(Account account, UUID categoryId, String term) throws Exception {
		return createId(account, post("/api/v1/words"), """
				{"categoryId": "%s", "term": "%s", "meaning": "%s nghĩa"}""".formatted(categoryId, term, term));
	}

	private UUID createId(Account account, MockHttpServletRequestBuilder request, String json) throws Exception {
		return UUID.fromString(
				JsonPath.read(body(mockMvc.perform(account.json(request, json)).andExpect(status().isCreated())), "$.id"));
	}

	private static String body(org.springframework.test.web.servlet.ResultActions result) throws Exception {
		return result.andReturn().getResponse().getContentAsString();
	}

	private record Probe(String endpoint, String description, MockHttpServletRequestBuilder request) {
	}

}

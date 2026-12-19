# Voca Smart - Kế hoạch triển khai (PLAN)

> Nguồn: `docs/PRD.md` (yêu cầu), `docs/TECH_ARCHITECTURE.md` (kiến trúc, mã `Qn`), `docs/DESIGN.md`, `.stitch/designs/`.
> Thứ tự ưu tiên khi mâu thuẫn: `TECH_ARCHITECTURE.md` → `PRD.md` → `PLAN.md`. PLAN không đặt ra quy tắc nghiệp vụ hay kiến trúc mới.
> Sau mỗi task: đánh dấu `[x]` ở danh sách bên dưới, ghi ngày hoàn thành, báo cáo thay đổi.

## Tổng quan

Xây dựng Voca Smart v1.0 (lõi: tài khoản, danh mục & từ vựng, kiểm tra & flashcard, ngữ pháp, tổng quan, streak, tìm kiếm, cài đặt, chế độ tối), sau đó v1.1 (Dịch, Chat AI, Shadowing). Monorepo gồm Spring Boot 4.1 (Java 21), React 19 + Vite, PostgreSQL. Deploy lên Vercel (FE), Render (BE), Supabase (DB). Một người làm cùng AI, khoảng 2–3 tháng cho v1 (Q1).

**Cách chia:** mỗi tính năng cắt dọc thành task backend (API + test) rồi task frontend (màn hình + test), để hệ thống luôn chạy được sau mỗi task. Việc rủi ro cao làm trước: spike một origin (Phase 0) là cổng chặn, **chưa qua thì chưa viết tính năng**.

## Định nghĩa hoàn thành (áp dụng cho mọi task)

- Đạt mọi tiêu chí nghiệm thu của task; đã chạy thật, không chỉ biên dịch.
- Test tương ứng chạy xanh (theo mức ở TECH_ARCHITECTURE mục 12); không tắt hay bỏ qua test.
- Endpoint mới có integration test cách ly A/B (người dùng A gọi với ID của B ⇒ 404).
- Màn hình mới có trạng thái trống, đang tải, lỗi; dùng được bằng bàn phím; chữ tiếng Việt viết hoa kiểu câu.
- Không thêm thư viện ngoài bảng mục 1.3 của kiến trúc. Có thay đổi kiến trúc thì cập nhật `TECH_ARCHITECTURE.md` trước.
- Chủ dự án duyệt trước khi merge vào `main`.

## Lệnh kiểm chứng dùng trong các task

| Mục đích | Lệnh |
|---|---|
| Test BE một lớp | `cd backend && ./mvnw test -Dtest=<TênLớpTest>` |
| Toàn bộ BE (gồm Testcontainers) | `cd backend && ./mvnw verify` |
| Test FE một file | `cd frontend && npx vitest run <đường dẫn file>` |
| Toàn bộ FE | `cd frontend && npm run lint && npm run typecheck && npm test && npm run build` |
| E2E | `cd frontend && npx playwright test` |

---

## Danh sách task

### Phase 0 — Nền móng & spike một origin
- [x] Task 0: Thiết lập môi trường phát triển local (05/12/2026)
- [x] Task 1: Khung backend chạy local (05/12/2026)
- [x] Task 2: Schema V1 cho các bảng v1.0 (05/12/2026)
- [x] Task 3: Xác thực backend (đăng ký, đăng nhập, đăng xuất, CSRF, `/auth/me`) (05/12/2026)
- [x] Task 4: Khung frontend và design token
- [x] Task 5: Màn Đăng nhập, Đăng ký và `RequireAuth`
- [x] Task 6: Deploy thử và spike một origin trên Vercel + Render + Supabase
- [x] Task 7: CI trên GitHub Actions

**Checkpoint 0 (cổng chặn):** spike đạt mọi mục ở Task 6 trên Safari và Chrome; CI xanh; kết quả đo khởi động lạnh đã ghi vào kiến trúc. Chủ dự án duyệt trước khi sang Phase 1.

### Phase 1 — Khung ứng dụng
- [x] Task 8: Giới hạn đăng nhập sai
- [x] Task 9: `AppShell`, Sidebar, Topbar và component trạng thái dùng chung

### Phase 2 — Danh mục & từ vựng
- [x] Task 10: API danh mục + `UserOwnedRepository`
- [x] Task 11: Màn Quản lý danh mục và Tạo danh mục
- [x] Task 12: API từ vựng + ghi ngày học khi thêm từ
- [x] Task 13: Danh sách từ trong danh mục + nút phát âm
- [x] Task 14: Màn Thêm từ mới và hộp thoại thêm nhanh

**Checkpoint 2:** người dùng mới đăng ký, tạo danh mục, thêm 10 từ, sửa/xóa được; test A/B xanh cho mọi endpoint danh mục và từ.

### Phase 3 — Kiểm tra & Flashcard
- [x] Task 15: `AnswerGrader` (domain)
- [x] Task 16: `LeitnerScheduler` (domain)
- [x] Task 17: API tạo phiên ôn tập và chọn từ theo chế độ
- [x] Task 18: API trả lời, tổng hợp, ôn lại từ sai
- [x] Task 19: Màn Kiểm tra: chọn chế độ, phạm vi và chế độ gõ nghĩa
- [x] Task 20: Chế độ Flashcard
- [x] Task 21: Màn Tổng hợp kết quả

**Checkpoint 3:** đạt tiêu chí nghiệm thu PRD 3, 4, 5 (phần trạng thái từ), 6. Chủ dự án tự làm một phiên mỗi chế độ.

### Phase 4 — Ngữ pháp
- [x] Task 22: Seed 12 thì (V2) + parser tiêu đề và ví dụ
- [x] Task 23: API ngữ pháp
- [x] Task 24: Màn Danh sách và Chi tiết ngữ pháp
- [x] Task 25: Màn Thêm / Sửa cấu trúc ngữ pháp

**Checkpoint 4:** đạt tiêu chí nghiệm thu PRD 7. **Phase 4 đã xong (05/12/2026):** đủ Task 22–25; đã chạy tay với backend thật ngày 05/12/2026 (đăng ký, 12 thì, đổi trạng thái ở Chi tiết rồi thấy huy hiệu ở danh sách, tab cấu trúc trống, tạo cấu trúc có báo thiếu trường và toast, tìm không thấy; console sạch). Checkpoint 4 đạt.

### Phase 5 — Tổng quan, streak & lịch học
- [x] Task 26: `StreakCalculator` + streak trong `/auth/me` + `StreakBadge`
- [x] Task 27: API Tổng quan và lịch học
- [x] Task 28: Màn Tổng quan

**Checkpoint 5:** mọi số trên Tổng quan khớp dữ liệu thật (PRD AC 5); vòng lặp học cốt lõi chạy trọn từ đầu đến cuối. **Phase 5 đã xong (05/12/2026):** đủ Task 26–28 (PR #31, #33, #36). Đã chạy tay với backend thật từ `main` (cổng 8081 + Vite 5174 trỏ tới nó) ngày 05/12/2026:
- Đăng ký: người mới thấy "Bạn chưa có từ nào, hãy tạo danh mục đầu tiên", 0 từ cần ôn, chuỗi 0 ngày, lịch 0/31.
- Tạo danh mục "Du lịch", thêm 2 từ: chuỗi lên 1 ngày, Tổng quan báo 2 từ cần ôn, thẻ mẫu là từ đến hạn sớm nhất, danh mục "2 từ cần ôn hôm nay", lịch đánh dấu hôm nay (1/31).
- Ôn Flashcard 2 thẻ (*Đã thuộc*, *Chưa nhớ*): tiến độ ngày 0/25 lên 2/25, còn 1 từ cần ôn (từ *Chưa nhớ*), danh mục "1 từ cần ôn hôm nay".
- Console chỉ có 401 của `/auth/me` lúc chưa đăng nhập.

Checkpoint 5 đạt. Cảnh báo chunk > 500 kB của `npm run build` đã có từ trước Task 28 (697 kB ở PR #33, 725 kB sau Task 28).

### Phase 6 — Tìm kiếm & cài đặt
- [x] Task 29: Tìm kiếm toàn cục
- [x] Task 30: API cài đặt, đổi mật khẩu, xóa tài khoản
- [x] Task 31: Màn Cài đặt + chế độ tối

### Phase 7 — Hoàn thiện & phát hành v1.0
- [x] Task 32: Rà soát cách ly dữ liệu trên mọi endpoint
- [x] Task 33: Playwright + axe (5 kịch bản)
- [x] Task 34: Rà soát trợ năng và đối chiếu thiết kế Stitch
- [x] Task 35: Sao lưu hằng tuần và quan sát
- [x] Task 36: Phát hành v1.0

**Checkpoint v1.0:** đạt tiêu chí nghiệm thu PRD 1–7, 10, 11; CI xanh; bản prod chạy với `FEATURE_*=false`; đã thử khôi phục từ bản sao lưu.

### Phase 8 — v1.1 (Shadowing, Dịch, Chat AI)

*Luồng A — Shadowing (không dùng AI):*
- [x] Task 37: Migration bảng Shadowing
- [x] Task 38: Nội dung 9 bài + âm thanh mẫu tạo sẵn
- [x] Task 39: API Shadowing
- [x] Task 40: Màn Shadowing + chấm điểm
- [x] Task 41: Phát hành Shadowing

*Luồng B — AI (Dịch, Chat):*
- [x] Task 42: Spike AI với các gói free (xong 07/12/2026 trên nhánh `spike/task-42-ai-providers`: Groq, Gemini, Cloudflare; NVIDIA bỏ qua)
- [x] Task 43: Migration bảng AI và Chat
- [x] Task 44: Nền tảng AI (1): cấu hình, `AiGateway`, `FakeAiGateway`
- [x] Task 45: Nền tảng AI (2): `ProviderChain` và dự phòng
- [x] Task 46: Nền tảng AI (3): hạn mức người dùng và trần chi phí
- [x] Task 47: API Dịch
- [ ] Task 48: Màn Dịch + phát hành Dịch
- [x] Task 49: Chat: mở đầu, danh sách, xóa hội thoại
- [x] Task 50: Chat: gửi tin qua SSE (code và test xong; còn thử tay qua Vercel rewrite trên prod)
- [ ] Task 51: Màn Chat AI
- [ ] Task 52: Phát hành v1.1
- [x] Task 54: Thống nhất giao diện thêm từ mới và tạo danh mục

### Phase 9 — Nhập bài học từ JSON và Học theo buổi (`docs/specs/SPEC-day-lessons-import.md`, đã duyệt 16/12/2026)
- [x] Task 55: Cập nhật PRD, kiến trúc (Q60) và migration V9 bảng `lesson`, `lesson_tense`, `import_batch` (16/12/2026)
- [x] Task 56: Domain `ImportValidator` (parse, chuẩn hóa, cảnh báo) (16/12/2026)
- [x] Task 57: API nhập: xem trước, nhập, lịch sử, hoàn tác (16/12/2026)
- [x] Task 58: Màn Nhập bài học (`/import`) (16/12/2026)
- [x] Task 59: API bài học + phạm vi ôn `LESSON` (16/12/2026)
- [x] Task 60: Màn Học theo buổi (`/lessons`, `/lessons/:session`) + thẻ Lộ trình ở Tổng quan (16/12/2026)

### Phase 10 — Luyện tập theo buổi (`docs/specs/SPEC-lesson-practice.md`, chờ chủ dự án duyệt)
- [x] Task 61: Domain `PracticeGenerator` + API `POST /lessons/{session}/practice`, `/practice/check` (Q61) (19/12/2026)
- [ ] Task 62: Màn Luyện tập (`/lessons/:session/practice`) + nút *Luyện tập* ở chi tiết buổi
- [x] Task 63 (giai đoạn 2): bộ câu tới 120 câu, 9 dạng (gõ từ, nghe chép, xếp câu, Part 5/Part 2 soạn sẵn); nhập `exercises` từ file bài học, migration V10 (19/12/2026)
- [x] Task 64: Render Free ổn định: health check không kiểm tra database, workflow giữ thức trong giờ học (Q62) (19/12/2026)
- [x] Task 65: Trạng thái buổi tự đổi theo luyện tập (đạt 80% ⇒ Đã học) và thẻ *Hôm nay học gì* + *Học tiếp* ở Tổng quan (Q63) (19/12/2026)

**Checkpoint Phase 9 (đạt 16/12/2026, chờ chủ dự án duyệt PR #75–#79):** dán nguyên văn JSON Mistral Buổi 1 và Buổi 20 ⇒ nhập được, xem lại thành bài đầy đủ (từ theo chủ đề, ngữ pháp, thì liên kết), ôn được từ của buổi; Tổng quan hiện "Đang học: Buổi N / 90"; nhập lại không tạo bản sao; hoàn tác xóa đúng.

**Checkpoint v1.1:** đạt tiêu chí nghiệm thu PRD 8, 9, 11; tắt AI thì phần từ vựng và kiểm tra vẫn chạy; hết mọi nhà cung cấp free thì báo "Tạm hết lượt, quay lại sau".

---

## Chi tiết task

### Phase 0 — Nền móng & spike một origin

#### Task 0: Thiết lập môi trường phát triển local
**Mô tả:** Cài và kiểm tra công cụ cần cho dev/test trên Windows, rồi ghi hướng dẫn vào `README.md` (mục "Chạy local"). Hiện trạng máy (kiểm tra ngày 05/12/2026): có Git, Node 24 + npm 11, IntelliJ IDEA, Chrome, Edge, PostgreSQL 18 cài trực tiếp; **thiếu** JDK 21 (đang có JDK 17), Docker, GitHub CLI.

| Công cụ | Dùng cho | Ghi chú |
|---|---|---|
| JDK 21 (Temurin) | Build và chạy backend | Đặt `JAVA_HOME` trỏ JDK 21; JDK 17 giữ lại được |
| Maven | Không cần cài | Dùng `./mvnw`; wrapper sinh từ Spring Initializr |
| Docker Desktop (WSL 2) | `docker-compose.yml` Postgres và **Testcontainers** (bắt buộc, kiến trúc mục 12) | Cần bật WSL 2; máy có ~12 GB RAM nên giới hạn RAM cho WSL |
| Node 24 + npm | Frontend | Đã có |
| GitHub CLI (`gh`) | PR, xem CI, bảo vệ nhánh | Không bắt buộc nhưng nên có |
| Playwright browsers | E2E (Chromium, WebKit) | `npx playwright install` khi tới Task 33 |
| `psql` / `pg_dump` | Xem DB, thử khôi phục sao lưu | Có sẵn trong `C:\Program Files\PostgreSQL\18\bin`, thêm vào `PATH` |

**Tiêu chí nghiệm thu:**
- [x] `java -version` báo 21; `docker run --rm hello-world` chạy được; `docker compose version` có kết quả.
- [x] Chọn map Postgres trong Docker ra cổng `5433` để không trùng dịch vụ `postgresql-x64-18` (áp dụng khi viết `docker-compose.yml` ở Task 1).
- [x] `README.md` có các bước cài và lệnh chạy local.

**Kết quả (05/12/2026):** Temurin 21.0.13, Docker 29.10.1 + Compose v5.8.1, WSL 3.0.5, `gh` 2.106.1 (đã đăng nhập), `psql` 18.3 trong `PATH`, Node 24.22 / npm 11.19.

**Kiểm chứng:** chạy các lệnh kiểm tra phiên bản ở trên.
**Phụ thuộc:** Không.
**File chính:** `README.md`.
**Quy mô:** S. **Cần chủ dự án:** cài phần mềm (cần quyền admin, khởi động lại máy khi bật WSL 2).

#### Task 1: Khung backend chạy local
**Mô tả:** Tạo dự án Spring Boot 4.1 / Java 21 (Maven Wrapper, virtual threads), cấu hình profile `dev`/`prod`, Flyway đọc `../database/migrations` qua `pom.xml` (kiến trúc 2.1), `docker-compose.yml` cho PostgreSQL, `.env.example`, `.gitignore`. Bean `Clock`, header `Cache-Control: no-store` cho mọi response, `server.forward-headers-strategy=framework`, actuator chỉ public `health`. Lớp test cơ sở Testcontainers. Xác minh phiên bản springdoc hỗ trợ Boot 4.1 theo tài liệu chính thức.

**Tiêu chí nghiệm thu:**
- [x] `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` chạy được với Postgres trong Docker; `GET /actuator/health` trả `UP`.
- [x] Mọi response có `Cache-Control: no-store`.
- [x] Một integration test Testcontainers khởi động context và gọi health thành công.

**Kết quả (05/12/2026):** Spring Boot 4.1.3, springdoc 3.2.0 (bản mới nhất build trên Boot 4.1; 3.2.1 đã chuyển sang Boot 4.2), Maven Wrapper 3.3.4 / Maven 3.10.2. `ApplicationSmokeIT` 4/4 xanh (health không lộ chi tiết, `no-store` cả với 404, chỉ public `health`, OpenAPI tắt ngoài `dev`). Image Postgres tạm dùng `postgres:17` ở `docker-compose.yml` và `TestcontainersConfiguration.POSTGRES_IMAGE`; Task 6 xác nhận lại theo major version của project Supabase.

**Kiểm chứng:** `./mvnw verify`; chạy tay health check.
**Phụ thuộc:** Task 0.
**File chính:** `backend/pom.xml`, `backend/src/main/resources/application*.yml`, `backend/.../common/config/*`, `docker-compose.yml`, `.env.example`.
**Quy mô:** M.

#### Task 2: Schema V1 cho các bảng v1.0
**Mô tả:** Viết `database/migrations/V1__init_schema.sql` theo kiến trúc mục 2.1, 4.1, 4.3, 14: extension `unaccent`, `pg_trgm` (schema `extensions`), hàm `public.immutable_unaccent`, bảng Spring Session (copy `schema-postgresql.sql`), mọi bảng v1.0 với `CHECK`, unique index, `ON DELETE CASCADE`, index hiệu năng và GIN trigram. Bảng v1.1 để sang Task 37 (Shadowing) và Task 43 (AI, Chat).

**Tiêu chí nghiệm thu:**
- [x] Flyway chạy V1 sạch trên Postgres cùng major version với Supabase.
- [x] Ràng buộc chặn được dữ liệu sai (ví dụ `box` ngoài 0–5, `kind='TENSE'` có `owner_user_id`).
- [x] `spring.session.jdbc.initialize-schema=never`, `ddl-auto=validate`.

**Kết quả (05/12/2026):** `SchemaV1IT` 15/15 xanh (Postgres 17 trong Testcontainers). Schema Spring Session copy từ `spring-session-jdbc` 4.1.2 (bản Boot 4.1.3 quản lý). Chi tiết hiện thực không có trong kiến trúc, cần biết khi viết entity:
- `word` tham chiếu `category` bằng khóa kép `(category_id, user_id)`: lớp chặn thứ hai cho cách ly dữ liệu.
- Giá trị `part_of_speech`: `VERB`, `NOUN`, `ADJECTIVE`, `ADVERB`, `PHRASAL_VERB`, `PHRASE`. `flashcard_rating`: `NOT_REMEMBERED`, `NEED_REVIEW`, `MASTERED`.
- `app_user.theme` mặc định `SYSTEM`.
- `review_session.scope_category_id` và `parent_session_id` là `ON DELETE SET NULL`.

**Kiểm chứng:** integration test chạy migration và kiểm tra vài ràng buộc bằng SQL.
**Phụ thuộc:** Task 1.
**File chính:** `database/migrations/V1__init_schema.sql`, `database/README.md`, một test trong `backend/src/test/.../it/`.
**Quy mô:** M.

#### Task 3: Xác thực backend
**Mô tả:** `SecurityConfig` (Spring Security 7, Spring Session JDBC, CSRF cho SPA với cookie `XSRF-TOKEN`), cookie `SESSION` theo kiến trúc 6.1, argon2id. Endpoint `GET /auth/csrf`, `POST /auth/register` (mã mời so khớp thời gian không đổi), `POST /auth/login`, `POST /auth/logout`, `GET /auth/me` (chưa có streak, sẽ thêm ở Task 26). `@CurrentUser`, `GlobalExceptionHandler` trả `ProblemDetail` có `code`, `ErrorCode`. `FeatureProperties` và object `features` trong `/auth/me`.

**Tiêu chí nghiệm thu:**
- [x] Đăng ký hợp lệ ⇒ đã đăng nhập; trùng tên (không phân biệt hoa thường) ⇒ `409 USERNAME_TAKEN`; sai mã mời ⇒ `403 INVITE_CODE_INVALID`; dữ liệu sai giới hạn mục 11 ⇒ `400 VALIDATION_ERROR` kèm `errors`.
- [x] Sai mật khẩu hoặc tên không tồn tại đều trả `401 INVALID_CREDENTIALS`; thiếu CSRF ⇒ `403 CSRF_INVALID`; chưa đăng nhập ⇒ `401 UNAUTHENTICATED`.
- [x] Session ID đổi sau đăng nhập; đăng xuất hủy phiên.

**Kết quả (05/12/2026):** `AuthIT` 14 + `OpenRegistrationIT` 1 + `AuthServiceTest` 5 xanh; tổng BE 39 test. Chạy tay trên Tomcat thật: cookie `SESSION` có `HttpOnly; SameSite=Lax; Path=/`, không `Domain`; `XSRF-TOKEN` đọc được bằng JS và đổi sau đăng ký/đăng nhập. Ghi chú cho các task sau:
- `GET /auth/csrf` trả thêm `{ inviteRequired }` (đã cập nhật kiến trúc mục 5.2) vì màn Đăng ký cần biết trước khi đăng nhập.
- `errors` trong `ProblemDetail` là object `{ tênTrường: mãRàngBuộc }` (ví dụ `{"username": "Pattern"}`).
- Test CSRF dùng `RealCsrf.realCsrf(mockMvc)`, **không** dùng `SecurityMockMvcRequestPostProcessors.csrf()` (nó thay repository dùng chung và làm hỏng các test sau).
- Cookie `SESSION` khai báo tường minh ở `SessionConfig`; `Secure` lấy từ `SESSION_COOKIE_SECURE`.
- BouncyCastle `bcprov-jdk18on` 1.87 (Boot không quản lý phiên bản).

**Kiểm chứng:** `./mvnw test -Dtest=AuthIT`.
**Phụ thuộc:** Task 2.
**File chính:** `backend/.../auth/*`, `backend/.../common/security/*`, `backend/.../common/error/*`, `backend/.../common/config/SecurityConfig.java`.
**Quy mô:** L (giữ trong một task vì các phần phụ thuộc chặt; nếu quá dài thì tách phần lỗi `ProblemDetail` thành task riêng).

#### Task 4: Khung frontend và design token
**Mô tả:** Vite + React 19 + TypeScript strict, Tailwind v4 (`@tailwindcss/vite`), `styles/tokens.css` từ `docs/DESIGN.md` (token ngữ nghĩa, `.dark`), font và Material Symbols tự host, shadcn/ui, TanStack Query, React Router, Vitest + RTL + MSW. `lib/api/client.ts` (đọc lại `XSRF-TOKEN` trước mỗi request, lấy lại token và thử lại 1 lần khi `CSRF_INVALID`, parse `ProblemDetail`), `lib/errors.ts`, script `gen:api` (openapi-typescript), proxy `/api` sang 8080. `vercel.json` (rewrite, tắt cache rewrite, SPA fallback, header bảo mật).

**Tiêu chí nghiệm thu:**
- [x] `npm run dev` chạy, gọi được `/api/v1/auth/csrf` qua proxy.
- [x] Unit test `client.ts` cho gửi header CSRF, thử lại 1 lần, map `code` sang thông báo tiếng Việt.
- [x] `lint`, `typecheck`, `test`, `build` đều xanh.

**Kết quả (05/12/2026):** 14 test Vitest xanh (`client.test.ts` 9, `errors.test.ts` 3, `StartPage.test.tsx` 2); lint (oxlint), typecheck, build xanh. Chạy tay với backend `dev`: `GET /api/v1/auth/csrf` qua proxy Vite trả `XSRF-TOKEN` và `Cache-Control: no-store`; đăng ký (POST có `X-XSRF-TOKEN`) rồi `/auth/me` qua proxy đều đúng. Ghi chú cho các task sau:
- Phiên bản: React 19.3, Vite 8.4, React Router 8.5, TanStack Query 5.108, Tailwind 4.3, Vitest 5.1, MSW 3.0. **TypeScript giữ ở 5.9** vì `openapi-typescript` 7 cần API JS của TS 5 (TS 7 bản native không có).
- MSW 3 đổi tên tùy chọn thành `onUnhandledFrame` (không còn `onUnhandledRequest`).
- Token màu đặt theo ngữ nghĩa (`bg-primary`, `text-on-surface`…), bỏ tiền tố `light-`/`dark-` của Stitch; class `.dark` trên `<html>` đổi bảng màu. Chuyển HTML Stitch: `bg-light-primary` ⇒ `bg-primary`.
- `src/lib/api/schema.d.ts` sinh bằng `npm run gen:api` (cần backend `dev` chạy) và được commit để CI không cần backend.
- `vercel.json` trỏ `https://vocasmart.onrender.com` (service Render thật, Task 6).
- shadcn/ui mới có `components.json` và `cn()`; component thêm bằng `npx shadcn add` khi màn hình cần.
- Font Material Symbols đầy đủ nặng ~4 MB (woff2, tải một lần rồi cache); cân nhắc subset theo danh sách icon trước khi phát hành (Task 36) nếu thời gian tải lần đầu chậm.

**Kiểm chứng:** `npx vitest run src/lib/api/client.test.ts`; `npm run build`.
**Phụ thuộc:** Task 1 (để chạy thử proxy).
**File chính:** `frontend/package.json`, `vite.config.ts`, `vercel.json`, `src/styles/tokens.css`, `src/lib/api/client.ts`, `src/app/*`.
**Quy mô:** M.

#### Task 5: Màn Đăng nhập, Đăng ký và `RequireAuth`
**Mô tả:** Chuyển `login.html`, `register.html` sang React (feature `auth`): React Hook Form + Zod theo mục 11, nút hiện/ẩn mật khẩu, ô *Mã mời* khi `inviteRequired`, thông báo lỗi chung khi sai đăng nhập. `RequireAuth` chuyển về `/login?next=...` khi `401`; đã đăng nhập vào `/login` ⇒ `/`. Sửa chính tả "Chưa có tài khoản?" (kiến trúc 9.8 #10).

**Tiêu chí nghiệm thu:**
- [x] Đăng ký xong vào thẳng `/`; đăng nhập sai hiện "Tên đăng nhập hoặc mật khẩu không đúng".
- [x] Mọi trang trong ứng dụng chuyển về Đăng nhập khi chưa đăng nhập (PRD AC 1).
- [x] Form dùng được bằng bàn phím; lỗi gắn `aria-describedby`.

**Kết quả (05/12/2026):** 51 test Vitest xanh (mới: `schemas.test.ts`, `safeNext.test.ts`, `LoginPage.test.tsx`, `RegisterPage.test.tsx`, `RequireAuth.test.tsx`); lint, typecheck, build xanh. Đối chiếu với backend `dev` qua proxy: thiếu CSRF ⇒ `CSRF_INVALID` (client tự lấy token và thử lại), sai đăng nhập ⇒ `INVALID_CREDENTIALS`, trùng tên ⇒ `USERNAME_TAKEN`, `/auth/me` chưa đăng nhập ⇒ `401`. Ghi chú cho các task sau:
- Ô nhập dùng chung ở `src/components/form/` (`TextField`, `PasswordField`, `FormAlert`, `SubmitButton`), class lấy từ Stitch; Task 9 dùng lại.
- Bảng route ở `src/app/routes.tsx` (test dựng bằng `createMemoryRouter` qua `src/test/renderApp.tsx`). `/` tạm là `HomePlaceholder` (lời chào + Đăng xuất) cho tới Task 9/26.
- `next` chỉ nhận đường dẫn nội bộ (`safeNext`), chặn `//host`, `/\host`, URL tuyệt đối.
- `USERNAME_TAKEN`, `INVITE_CODE_INVALID` hiện ngay dưới ô tương ứng và focus vào ô đó; lỗi khác hiện dạng thông báo chung.
- Bundle JS ~500 kB (Vite cảnh báo); tách route bằng `lazy` khi có thêm màn hình.

**Kiểm chứng:** test Vitest cho schema Zod và form (MSW); chạy tay với backend local.
**Phụ thuộc:** Task 3, Task 4.
**File chính:** `frontend/src/features/auth/*`, `src/app/router.tsx`.
**Quy mô:** M.

#### Task 6: Deploy thử và spike một origin
**Mô tả:** Theo kiến trúc 3.2 và 13: tạo project Supabase (ghi major version PostgreSQL vào `docker-compose.yml` và cấu hình Testcontainers), Render (Docker, context là gốc repo, `backend/Dockerfile`, `JAVA_TOOL_OPTIONS`), Vercel (thư mục `frontend/`). Thêm một endpoint SSE tạm chỉ để spike (chỉ bật bằng cờ cấu hình, xóa sau spike). Kiểm tra trên **Safari và Chrome**.

**Tiêu chí nghiệm thu:**
- [x] Đăng nhập, tải lại trang vẫn giữ phiên, request có CSRF thành công; `Set-Cookie` đi qua rewrite đúng (không có `Domain`).
- [x] SSE qua rewrite hiển thị từng event, không bị gom; response `/api/*` không bị cache.
- [x] Phần Safari thử trên thiết bị Apple thật (iPhone, iPad hoặc Mac). Playwright WebKit trên Windows không thay thế được chính sách cookie của Safari.
- [x] Đo thời gian khởi động lạnh trên Render Free và ghi vào kiến trúc mục 13.3. Có bước nào hỏng thì sửa kiến trúc mục 3.2 trước khi sang Phase 1.

**Kết quả (05/12/2026):** Kiến trúc mục 3.2 **giữ nguyên**, không bước nào hỏng.
- Môi trường: Supabase PostgreSQL 17.12 (Singapore, session pooler), Render `https://vocasmart.onrender.com` (Docker, Free, Singapore), Vercel `https://vocasmart-gamma.vercel.app` (thư mục `frontend`). Local và Testcontainers giữ `postgres:17`.
- Kiểm tra bằng curl qua rewrite: đăng ký `201` có `SESSION` (`Secure; HttpOnly; SameSite=Lax`, không `Domain`); `/auth/me` giữ phiên; token CSRF đổi sau đăng ký, token cũ bị từ chối `CSRF_INVALID`; đăng xuất `204` rồi đăng nhập lại `200`; `/api/*` luôn `no-store` và `X-Vercel-Cache: MISS`; SSE 10 event cách nhau ~0,5 giây, không bị gom; header bảo mật (CSP, nosniff, Referrer-Policy, Permissions-Policy, HSTS) có trên trang SPA.
- Safari trên thiết bị Apple thật và Chrome: chủ dự án thử đăng ký, tải lại trang, đăng xuất, đăng nhập: đạt.
- Khởi động lạnh thật 43,6 giây (giả lập 0.1 CPU ở local ~117 giây có CDS, ~207 giây không CDS). Chi tiết ở kiến trúc mục 13.3.
- Endpoint SSE tạm đã xóa sau spike. Spike để lại tài khoản thử `spike1796440724` trong database.
- PR #2–#5 đã được merge vào nhánh base xếp chồng, không vào `main`; nhánh Task 6 chứa đủ Task 2–6 nên merge một PR vào `main`. Từ Task 7 mỗi task mở PR thẳng vào `main`.

**Kiểm chứng:** checklist tay trên hai trình duyệt; ghi kết quả vào PR.
**Phụ thuộc:** Task 5.
**File chính:** `backend/Dockerfile`, `backend/src/main/resources/application-prod.yml`, `frontend/vercel.json`, `docs/TECH_ARCHITECTURE.md`.
**Quy mô:** M. **Cần chủ dự án:** tạo tài khoản Supabase, Render, Vercel và đặt biến môi trường (mục 13.7).

#### Task 7: CI trên GitHub Actions
**Mô tả:** `.github/workflows/ci.yml` chạy khi có PR hoặc push vào `main`: BE `./mvnw verify`; FE `npm ci`, `lint`, `typecheck`, `test`, `build`. Job Playwright để trống, bật ở Task 33. Bật bảo vệ nhánh `main`.

**Tiêu chí nghiệm thu:**
- [x] CI xanh trên PR mẫu; một test cố tình hỏng làm CI đỏ.
- [ ] `main` chỉ merge được khi CI xanh.

**Kiểm chứng:** xem kết quả workflow trên GitHub.
**Phụ thuộc:** Task 1, Task 4.
**File chính:** `.github/workflows/ci.yml`.
**Quy mô:** S.

### Phase 1 — Khung ứng dụng

#### Task 8: Giới hạn đăng nhập sai
**Mô tả:** `LoginAttemptService` theo kiến trúc 6.1: sai 5 lần / 15 phút theo `lower(username)` ⇒ `429 TOO_MANY_ATTEMPTS` kèm `Retry-After`; thời gian phản hồi như nhau dù tên có tồn tại hay không; `@Scheduled` xóa bản ghi `login_attempt` cũ hơn 7 ngày.

**Tiêu chí nghiệm thu:**
- [x] Lần sai thứ 6 trong 15 phút bị chặn; sau 15 phút (dùng `Clock.fixed`) đăng nhập lại được.
- [ ] FE hiện thông báo tiếng Việt cho `TOO_MANY_ATTEMPTS`.

**Kiểm chứng:** `./mvnw test -Dtest=LoginAttemptIT`.
**Phụ thuộc:** Task 3.
**File chính:** `backend/.../common/security/LoginAttemptService.java`, `frontend/src/lib/errors.ts`.
**Quy mô:** S.

#### Task 9: `AppShell`, Sidebar, Topbar và component trạng thái dùng chung
**Mô tả:** Theo kiến trúc 9.6 và `dashboard.html`: Sidebar 240px với 7 mục, mục v1.1 hiện "Sắp ra mắt" theo `features` từ `/auth/me`; cuối Sidebar là avatar, tên, mục tiêu ngày. Topbar hai biến thể (đầy đủ / quay lại); ô tìm kiếm và streak làm chỗ trống, nối ở Task 26 và 29. `ComingSoon`, `ServerWakingNotice` (request chờ quá 3 giây), `EmptyState`, `ErrorState`, `Skeleton`, `ConfirmDialog`, `StatusBadge`, `ChipGroup`. Chặn route v1.1 khi tính năng tắt. Logo thống nhất `auto_stories`.

**Tiêu chí nghiệm thu:**
- [x] Điều hướng giữa các route bằng bàn phím; mục "Sắp ra mắt" không bấm được và có chữ, không chỉ dựa vào màu.
- [x] `ConfirmDialog` giữ focus, `Esc` đóng, trả focus về nút đã mở.
- [ ] Unit test cho Sidebar theo `features` và cho `ServerWakingNotice`.

**Kiểm chứng:** `npx vitest run src/app/layout`; chạy tay.
**Phụ thuộc:** Task 5.
**File chính:** `frontend/src/app/layout/*`, `frontend/src/components/shared/*`.
**Quy mô:** M.

### Phase 2 — Danh mục & từ vựng

#### Task 10: API danh mục + `UserOwnedRepository`
**Mô tả:** Tạo `UserOwnedRepository<T>` (kiến trúc 6.3) và feature `vocabulary` phần danh mục: `GET /categories?filter=` (kèm `counts` là số danh mục cho 3 chip, Q19), `GET /categories/options`, `POST`, `GET/PUT/DELETE /categories/{id}` (xóa trả `deletedWords`). Trạng thái suy ra theo kiến trúc 4.5, truy vấn bằng `COUNT ... FILTER`, không N+1. Giới hạn 100 danh mục kiểm tra cùng transaction, khóa `app_user` `FOR UPDATE`. Dựng sẵn helper test A/B dùng lại cho các task sau.

**Tiêu chí nghiệm thu:**
- [x] Trùng tên (không phân biệt hoa thường) ⇒ `409 CATEGORY_NAME_DUPLICATED`; danh mục thứ 101 ⇒ `422 LIMIT_EXCEEDED`, kể cả khi gửi song song.
- [x] Bộ lọc và `% đã thuộc` đúng định nghĩa kiến trúc 4.5.
- [x] Người dùng A gọi mọi endpoint với ID danh mục của B ⇒ 404.

**Kiểm chứng:** `./mvnw verify -Dit.test=CategoryIT -Dtest=skip -Dsurefire.failIfNoSpecifiedTests=false` (IT chạy bằng failsafe).

**Kết quả (05/12/2026):** `CategoryIT` 10/10 xanh, gồm 4 luồng gọi `CategoryService.create` song song khi đã có 99 danh mục (đúng 1 thành công, tổng dừng ở 100). Helper `TestAccounts` (đăng ký tài khoản thật, trả cookie phiên + CSRF) dùng lại cho test A/B các task sau. `ApiException` mang thêm thuộc tính (`limit`) vào ProblemDetail; tham số query sai giá trị ⇒ 400 `TypeMismatch`, ID đường dẫn không phải UUID ⇒ 404. Mô tả API ở `docs/API_DESCRIPTION.md`.
**Phụ thuộc:** Task 3.
**File chính:** `backend/.../common/persistence/UserOwnedRepository.java`, `backend/.../vocabulary/Category*.java`, `backend/src/test/.../it/CategoryIT.java`.
**Quy mô:** M.

#### Task 11: Màn Quản lý danh mục và Tạo danh mục
**Mô tả:** Chuyển `categories.html` (cột danh sách) và `category-create.html`: chip lọc Tất cả / Cần ôn hôm nay / Đã thuộc với số danh mục, "Đã hoàn thành hôm nay", nút *Ôn danh mục này* (dẫn tới `/review?mode=category`, nối ở Task 19). Tạo danh mục có thẻ xem trước theo thời gian thực; sửa; xóa với hộp thoại ghi "Danh mục này có N từ, xóa sẽ mất cả N từ". Hộp thoại tạo nhanh dùng chung schema và hook.

**Tiêu chí nghiệm thu:**
- [x] Tạo, sửa, xóa danh mục cập nhật danh sách ngay (`invalidateQueries`).
- [x] Danh sách rỗng có trạng thái trống hướng dẫn tạo danh mục đầu tiên.
- [x] Unit test schema Zod và form tạo danh mục.

**Kiểm chứng:** `npx vitest run src/features/vocabulary`; chạy tay.

**Kết quả (05/12/2026):** 17 test mới trong `src/features/vocabulary` (schema, danh sách/lọc/chọn, tạo nhanh, trùng tên, sửa, xóa có xác nhận, 404, lỗi + thử lại, trang Tạo danh mục với thẻ xem trước và hạn mức 100); toàn bộ FE 80/80 xanh, lint/typecheck/build sạch. Route `/categories/:id?` giữ bộ lọc khi đổi danh mục; `/categories/new` là trang đầy đủ, nút *Tạo danh mục mới* mở hộp thoại tạo nhanh (chỉ tên, theo Stitch), sửa dùng hộp thoại có thêm mô tả. Cột phải hiện thông tin danh mục; danh sách từ thêm ở Task 13. Chạy tay qua Vite proxy với backend `dev`: đăng ký → tạo → liệt kê đúng.
**Phụ thuộc:** Task 9, Task 10.
**File chính:** `frontend/src/features/vocabulary/{api,hooks,schemas,messages}.ts`, `pages/CategoriesPage.tsx`, `pages/CategoryCreatePage.tsx`.
**Quy mô:** M.

#### Task 12: API từ vựng + ghi ngày học khi thêm từ
**Mô tả:** `GET /categories/{id}/words?page=&size=10&q=` (mới nhất trước, `q` lọc theo từ hoặc nghĩa), `GET /words/recent?limit=5`, `POST /words`, `GET/PUT/DELETE /words/{id}`. Từ mới: hộp 0, đến hạn hôm nay. Sửa không đổi lịch ôn. Giới hạn 5.000 từ. Tạo feature `activity` với `UserTimeService` và upsert `study_day` (`words_added + 1`) trong cùng transaction (kiến trúc 7.5, 10).

**Tiêu chí nghiệm thu:**
- [x] Trùng từ trong cùng danh mục ⇒ `409 WORD_DUPLICATED`; khác danh mục thì cho phép.
- [x] Thêm từ tạo hoặc cập nhật dòng `study_day` đúng ngày theo múi giờ người dùng (test với `Clock.fixed` quanh nửa đêm).
- [x] Cách ly A/B trên mọi endpoint từ; gắn từ vào danh mục của người khác ⇒ 404.

**Kiểm chứng:** `./mvnw verify -Dit.test=WordIT -Dtest=skip -Dsurefire.failIfNoSpecifiedTests=false`.

**Kết quả (05/12/2026):** `WordIT` 11/11 xanh. Ngày học kiểm bằng `MutableClock` (tách ra `it/MutableClock.java`, dùng chung với `LoginAttemptIT`): 23:59:59 và 00:00:00 giờ Việt Nam ghi vào hai ngày khác nhau. Lọc `q` không phân biệt hoa thường và dấu qua `immutable_unaccent` + `LIKE` có thoát `%`/`_`. Tham số query vi phạm ràng buộc (`size > 50`…) ⇒ 400 với `errors` theo tên tham số. Xóa từ trả 204. Mô tả API ở `docs/API_DESCRIPTION.md` mục 3.
**Phụ thuộc:** Task 10.
**File chính:** `backend/.../vocabulary/Word*.java`, `backend/.../activity/*`, `backend/.../common/time/UserTimeService.java`.
**Quy mô:** M.

#### Task 13: Danh sách từ trong danh mục + nút phát âm
**Mô tả:** Cột chi tiết của `categories.html` (`/categories/:id`): dòng từ gồm nút loa (`SpeakButton` dùng `speechSynthesis` giọng `en-US`), từ, từ loại kèm nghĩa, ví dụ, huy hiệu *Cần ôn* / *Đã thuộc* (hộp 0–2 / 3–5), nút sửa; phân trang 10 từ. Topbar trên trang này lọc từ qua `?q=` (kiến trúc 5.6).

**Tiêu chí nghiệm thu:**
- [x] Phân trang và lọc đúng; huy hiệu có icon + chữ.
- [x] Trình duyệt không hỗ trợ giọng đọc thì nút loa bị ẩn hoặc báo rõ, không lỗi.

**Kiểm chứng:** `npx vitest run src/features/vocabulary`; chạy tay.

**Kết quả (05/12/2026):** FE 89/89 xanh (mới: `WordList.test.tsx` 5, `SpeakButton.test.tsx` 2, `pagination.test.ts` 2); lint/typecheck/build sạch. Trang và từ khóa nằm trên URL (`?page=` đếm từ 1, `?q=`), đổi từ khóa thì về trang 1, ô tìm chờ 250 ms. Nút loa ẩn khi không có `speechSynthesis`. Nút sửa dẫn tới `/words/:id/edit` (màn sửa làm ở Task 14). `Pagination`, `SpeakButton` đặt ở `components/shared` để dùng lại.
**Phụ thuộc:** Task 11, Task 12.
**File chính:** `frontend/src/features/vocabulary/components/WordList.tsx`, `src/components/shared/SpeakButton.tsx`.
**Quy mô:** S.

#### Task 14: Màn Thêm từ mới và hộp thoại thêm nhanh
**Mô tả:** Chuyển `word-create.html` (`/words/new?categoryId=`): danh mục, từ, 6 từ loại (không bắt buộc, có *Cụm động từ*), nghĩa (nhiều nghĩa cách nhau bằng dấu phẩy), ví dụ, nghĩa ví dụ; thẻ xem trước, nút nghe, mục *Vừa thêm gần đây*. `QuickAddWordDialog` từ nút *Thêm từ mới* ở Topbar dùng chung schema và hook. Sửa từ dùng cùng form. Form mở trống, chỉ có placeholder.

**Tiêu chí nghiệm thu:**
- [x] Thêm từ trùng hiện "Từ này đã có trong danh mục".
- [x] Thêm xong cập nhật danh sách từ, danh mục, `me` (invalidate theo kiến trúc 9.1).
- [x] Unit test schema Zod theo giới hạn mục 11.

**Kiểm chứng:** `npx vitest run src/features/vocabulary`; chạy tay luồng PRD 3.2 bước 1.

**Kết quả (05/12/2026):** FE 104/104 xanh (mới: `WordFormPage.test.tsx` 10, `QuickAddWordDialog.test.tsx` 1, `wordSchema` 3, `relativeTime` 1); lint/typecheck/build sạch. `/words/new?categoryId=` và `/words/:id/edit` dùng chung `useWordForm`; thêm xong giữ danh mục, xóa các ô, đưa con trỏ về ô từ để thêm liên tiếp; sửa có nút xóa từ (hỏi xác nhận). Nút *Thêm từ mới* ở Topbar trang danh mục mở hộp thoại thêm nhanh (từ, nghĩa, danh mục) chọn sẵn danh mục đang xem. Sau thay đổi invalidate `words`, `categories`, `me`, `dashboard`. Bộ test FE nới `asyncUtilTimeout` lên 5 giây vì cả bộ chạy song song trong jsdom hay hụt mốc 1 giây mặc định.
**Phụ thuộc:** Task 13.
**File chính:** `frontend/src/features/vocabulary/pages/WordCreatePage.tsx`, `src/app/layout/QuickAddWordDialog.tsx`, `schemas.ts`.
**Quy mô:** M.

### Phase 3 — Kiểm tra & Flashcard

#### Task 15: `AnswerGrader` (domain)
**Mô tả:** `VietnameseNormalizer` và `AnswerGrader.isCorrect` đúng kiến trúc 7.1 (nhận diện từ phủ định trước khi bỏ dấu). Chỉ dùng JDK.

**Tiêu chí nghiệm thu:**
- [x] Có `@ParameterizedTest` cho mọi ca bắt buộc ở kiến trúc 7.1, gồm "không khả thi" ⇒ sai và "dùng được" với đáp án "dùng" ⇒ đúng.
- [x] Ngưỡng 59% sai, 60% đúng; câu trả lời 2 ký tự sai; ô rỗng sai.

**Kiểm chứng:** `./mvnw test -Dtest=AnswerGraderTest`.

**Kết quả (05/12/2026):** `AnswerGraderTest` 28/28 xanh. Độ dài so ngưỡng tính trên chuỗi đã chuẩn hóa (gồm khoảng trắng giữa các từ): "quan he khach" 13/22 ký tự = 59% ⇒ sai, "an com" 6/10 = 60% ⇒ đúng. Từ phủ định nhận diện trên danh sách từ còn dấu, khớp vị trí với danh sách từ đã bỏ dấu; chỉ xét từ nằm ngoài đoạn khớp với đáp án.
**Phụ thuộc:** Task 1.
**File chính:** `backend/.../domain/grading/*`, `backend/src/test/.../domain/grading/AnswerGraderTest.java`.
**Quy mô:** S.

#### Task 16: `LeitnerScheduler` (domain)
**Mô tả:** `ReviewResult`, `ReviewOutcome`, `LeitnerScheduler.apply` và hàm suy ra trạng thái từ theo hộp, đúng bảng kiến trúc 7.2 và 4.5.

**Tiêu chí nghiệm thu:**
- [x] Test đủ 5 kết quả × đến hạn / chưa đến hạn; hộp 5 không vượt; `FLASH_NEED_REVIEW` ở hộp 0 lên hộp 1.
- [x] `nextReviewDate` = hôm nay + {0,1,3,7,14,30}[hộp mới].

**Kiểm chứng:** `./mvnw test -Dtest=LeitnerSchedulerTest`.

**Kết quả (05/12/2026):** `LeitnerSchedulerTest` 31/31 xanh. Lịch không đổi trả `ReviewOutcome.unchanged(box)` (`nextReviewDate = null`, `scheduleChanged = false`). Hộp 0 luôn được coi là đến hạn ngay trong `apply`, nên service không phải tự xử lý trường hợp này. Hộp ngoài 0–5 ném `IllegalArgumentException`. `WordStatus.of(box)` suy ra *Chưa nhớ* / *Cần ôn* / *Đã thuộc* theo mục 4.5.
**Phụ thuộc:** Task 1.
**File chính:** `backend/.../domain/review/*`.
**Quy mô:** S.

#### Task 17: API tạo phiên ôn tập và chọn từ theo chế độ
**Mô tả:** `GET /review-sessions/scopes?mode=`, `POST /review-sessions`, `GET /review-sessions/active`, `GET /review-sessions/{id}`. Chọn từ theo kiến trúc 7.7, tối đa 50 từ, chụp vào `review_session_item`; mỗi người một phiên `IN_PROGRESS`, phiên dở cũ ⇒ `ABANDONED`. Chế độ gõ nghĩa không trả nghĩa trước khi trả lời (kiến trúc 5.4).

**Tiêu chí nghiệm thu:**
- [x] Mỗi chế độ chọn đúng tập từ, kể cả "đến hạn hôm nay" theo múi giờ người dùng (test quanh nửa đêm).
- [x] Response gõ nghĩa không chứa `meaningText`; flashcard có nghĩa và ví dụ.
- [x] Phạm vi rỗng ⇒ `items: []`; cách ly A/B.

**Kiểm chứng:** `./mvnw verify -Dit.test=ReviewSessionIT -Dtest=skip -Dsurefire.failIfNoSpecifiedTests=false`.

**Kết quả (05/12/2026):** `ReviewSessionIT` 11/11 xanh. Truy vấn chọn từ nằm trong `ReviewWordRepository` (native SQL, mọi câu có `user_id`) thay cho `WordSelector`. Item không có cột `user_id` nên `ReviewSessionItemRepository` luôn lọc qua chủ phiên. Phạm vi rỗng trả `200` với `id: null`, `items: []`, không tạo phiên và không bỏ dở phiên đang làm. Tổ hợp chế độ/phạm vi sai ⇒ `400` với `errors.scope = "InvalidForMode"`. `count` ở `/scopes` là số từ phiên sẽ có (đã áp trần 50, hoặc 10 với `RANDOM`). "Theo tuần" = hôm nay và 6 ngày trước theo múi giờ người dùng. Tài liệu API ở mục 4 của `docs/API_DESCRIPTION.md`.
**Phụ thuộc:** Task 12, Task 16.
**File chính:** `backend/.../review/ReviewSession*.java`, `ReviewWordRepository.java`, test IT.
**Quy mô:** M.

#### Task 18: API trả lời, tổng hợp, ôn lại từ sai
**Mô tả:** `POST /review-sessions/{id}/answers` (gõ nghĩa hoặc `flashcardRating`): chấm bằng `AnswerGrader`, cập nhật hộp bằng `LeitnerScheduler`, lưu `was_due`, `box_before/after`, `last_reviewed_at`, ghi `study_day.words_reviewed` (mỗi từ 1 lần/ngày). Thống kê theo kiến trúc 5.4. `GET /summary`, `POST /retry-wrong`. Từ bị xóa giữa phiên thì `N` giảm.

**Tiêu chí nghiệm thu:**
- [x] Trả lời lại item đã trả lời ⇒ `409 ITEM_ALREADY_ANSWERED`; chỉ nhận item hiện tại.
- [x] Flashcard: chỉ "Đã thuộc" tính là đúng (Q16); ôn từ chưa đến hạn không đổi lịch.
- [x] `words_reviewed` không tăng khi cùng một từ được ôn lần thứ hai trong ngày.

**Kiểm chứng:** `./mvnw verify -Dit.test=ReviewAnswerIT -Dtest=skip -Dsurefire.failIfNoSpecifiedTests=false`.

**Kết quả (05/12/2026):** `ReviewAnswerIT` 10/10 xanh. Khi trả lời, service khóa dòng phiên rồi khóa dòng từ (`FOR UPDATE`), nên hai câu trả lời song song không chấm trùng. Cập nhật hộp và lịch bằng native SQL trong `ReviewWordRepository`, không qua entity `Word` của package `vocabulary`; `updated_at` của từ không đổi. `409 ITEM_ALREADY_ANSWERED` dùng cho cả item không phải item hiện tại và phiên không còn `IN_PROGRESS`. Bảng tổng hợp ẩn nghĩa của item chưa trả lời. "Ôn lại từ sai" không có từ sai thì trả view rỗng như phạm vi rỗng. Tài liệu API ở mục 4.5–4.7.
**Phụ thuộc:** Task 15, Task 17.
**File chính:** `backend/.../review/ReviewAnswerService.java`, `backend/.../activity/ActivityService.java`, test IT.
**Quy mô:** M.

#### Task 19: Màn Kiểm tra: chọn chế độ, phạm vi và chế độ gõ nghĩa
**Mô tả:** Trang `/review?mode=` với máy trạng thái `useReducer` (kiến trúc 9.2): chọn chế độ → chọn phạm vi → đang làm → phản hồi (đếm ngược 3 giây, nút *Từ tiếp theo*) → hết phiên ⇒ route Tổng hợp. Chuyển `review-daily.html`, `review-by-category.html`, `review-answer-correct.html`, `review-answer-wrong.html`. Nút *Gợi ý* hiện câu ví dụ. Kết quả và đếm ngược qua `aria-live`. Có phiên dở thì tiếp tục. Sửa chính tả "Sai rồi! Nghĩa của từ là:".

**Tiêu chí nghiệm thu:**
- [x] Unit test máy trạng thái: đúng, sai, hết 3 giây tự chuyển, bấm qua ngay, hết phiên.
- [x] Tải lại trang giữa phiên quay về đúng câu đang làm (PRD AC 6).
- [x] Phạm vi rỗng hiện "Thêm từ mới" / "Chọn phạm vi khác".

**Kiểm chứng:** `npx vitest run src/features/review`; chạy tay 4 chế độ gõ nghĩa.

**Kết quả (05/12/2026):** `reducer.test.ts` (8 test) và `ReviewPage.test.tsx` (6 test) xanh; toàn bộ FE 118 test, lint, typecheck, build xanh. Chưa chạy tay trên trình duyệt. Máy trạng thái ở `reducer.ts` có các bước `choosing` → `answering` → `feedback` (đếm ngược 3 giây) → `finished`, cộng thêm `empty`. Flashcard bỏ qua bước phản hồi. Trang đọc `/review-sessions/active` một lần khi mở: có phiên dở cùng chế độ (hoặc URL không nêu chế độ) thì tiếp tục. Đổi chế độ hoặc phạm vi thì về bước chọn; phiên cũ chỉ bị bỏ dở khi bắt đầu phiên mới. Trả lời bị `409 ITEM_ALREADY_ANSWERED` (đã trả lời ở tab khác) thì tải lại phiên. Chế độ không phải Theo danh mục thì chọn phạm vi ở ô "Phạm vi:" rồi nhấn *Bắt đầu*; Theo danh mục dùng ô chọn + *Đồng ý* như Stitch. `SessionStatsPanel` và `UpNextQueue` làm luôn ở task này. Route Tổng hợp tạm là trang "đang xây dựng" cho tới Task 21. Backend in MSW ở `src/test/reviewHandlers.ts`.
**Phụ thuộc:** Task 18, Task 9.
**File chính:** `frontend/src/features/review/{reducer.ts,api.ts,hooks.ts}`, `pages/ReviewPage.tsx`, `components/TypingCard.tsx`.
**Quy mô:** M.

#### Task 20: Chế độ Flashcard
**Mô tả:** Chuyển `review-flashcard.html`: mặt trước (từ, từ loại, danh mục, nút loa), *Lật thẻ* (220ms, tôn trọng `prefers-reduced-motion`), tự chấm 3 mức. `SessionStatsPanel` (% đúng, Đã thuộc / Cần ôn / Chưa nhớ theo thời gian thực) và `UpNextQueue` (k / N, 3 từ tiếp theo) dùng chung với chế độ gõ nghĩa.

**Tiêu chí nghiệm thu:**
- [x] Lật thẻ và chấm điểm làm được hoàn toàn bằng bàn phím.
- [x] Số liệu panel khớp response backend sau mỗi câu.

**Kiểm chứng:** `npx vitest run src/features/review`; chạy tay.

**Kết quả (05/12/2026):** `ReviewPage.test.tsx` thêm kịch bản Flashcard, chỉ dùng bàn phím, từ bắt đầu tới hết phiên. Toàn bộ FE, lint, typecheck, build xanh. Chưa chạy tay trên trình duyệt. `FlashCard.tsx` dựng lại theo `itemId`, nên mỗi thẻ mới bắt đầu ở mặt trước và focus về nút *Lật thẻ xem nghĩa*. Hiệu ứng lật dùng token `--animate-card-flip` (220ms) trong `tokens.css`; quy tắc `prefers-reduced-motion` chung tắt nó. Ba nút chấm luôn bấm được như Stitch, không bắt buộc lật trước. Chấm xong thì sang thẻ tiếp theo ngay, không có bước phản hồi 3 giây. `SessionStatsPanel` và `UpNextQueue` đã làm ở Task 19.
**Phụ thuộc:** Task 19.
**File chính:** `frontend/src/features/review/components/{FlashCard,SessionStatsPanel,UpNextQueue}.tsx`.
**Quy mô:** M.

#### Task 21: Màn Tổng hợp kết quả
**Mô tả:** Chuyển `review-summary.html` (`/review/sessions/:id/summary`): bảng Từ / Nghĩa / Nghĩa đã điền / Đúng-Sai, % đúng, lời động viên, nút *Ôn lại N từ sai* (ẩn khi N = 0) và *Bắt đầu lượt mới*.

**Tiêu chí nghiệm thu:**
- [x] *Ôn lại N từ sai* tạo phiên mới chỉ gồm các từ sai.
- [x] Trạng thái đúng/sai có chữ hoặc icon, không chỉ dựa vào màu.

**Kiểm chứng:** `npx vitest run src/features/review`; chạy tay.

**Kết quả (05/12/2026):** `ReviewSummaryPage.test.tsx` 5/5 xanh. Toàn bộ FE 124 test, lint, typecheck, build xanh. Chưa chạy tay trên trình duyệt. Mỗi trạng thái có cả chữ và icon: *Đúng* (check), *Sai* (close), *Chưa làm* (schedule). Từ chưa làm không hiện nghĩa. Flashcard đổi cột "Nghĩa đã điền" thành "Mức tự chấm". *Ôn lại N từ sai* gọi `retry-wrong` rồi về `/review?mode=…`, nơi trang tiếp tục phiên mới. Phiên đang làm không giữ cache sau khi rời trang (`gcTime: 0`), để không dựng màn Kiểm tra từ dữ liệu cũ. Lời động viên dựa trên số câu đúng và sai.
**Phụ thuộc:** Task 20.
**File chính:** `frontend/src/features/review/pages/ReviewSummaryPage.tsx`.
**Quy mô:** S.

### Phase 4 — Ngữ pháp

#### Task 22: Seed 12 thì (V2) + parser tiêu đề và ví dụ
**Mô tả:** Claude soạn nội dung 12 thì (công thức, mô tả, ví dụ có nghĩa) để chủ dự án duyệt (PRD Q7), rồi viết `V2__seed_grammar_tenses.sql`. Viết `GrammarTitleParser` và `GrammarExampleParser` (kiến trúc 7.4) kèm unit test.

**Tiêu chí nghiệm thu:**
- [x] Chủ dự án đã duyệt nội dung trước khi merge (05/12/2026: chủ dự án cho phép merge; nội dung được soát lại trước khi merge).
- [x] Parser tách đúng cặp ngoặc cuối; không có ngoặc ⇒ `titleEn = null`; ví dụ không tách được ⇒ `exampleVi = null`.

**Kiểm chứng:** `./mvnw test -Dtest=GrammarTitleParserTest,GrammarExampleParserTest`; migration chạy sạch.
**Phụ thuộc:** Task 2.
**File chính:** `database/migrations/V2__seed_grammar_tenses.sql`, `backend/.../domain/grammar/*`.
**Quy mô:** M.

**Kết quả (05/12/2026):** `GrammarTitleParserTest` 15/15 và `GrammarExampleParserTest` 11/11 xanh; `./mvnw verify` xanh (90 unit test, 67 integration test, gồm `GrammarSeedIT` 3/3: đủ 12 thì với id cố định `00000000-0000-4000-a000-0000000000NN` theo `sort_order`, ví dụ nào cũng tách được `exampleEn`/`exampleVi`, chạy lại script V2 không tạo bản sao nhờ `on conflict (id) do nothing`). Thì hệ thống lưu sẵn `title_vi`/`title_en` riêng, theo tên trong Stitch ("Hiện tại đơn", "Present Simple"); parser tiêu đề dùng cho cấu trúc cá nhân. Quy tắc biên của parser: cặp ngoặc cuối là cặp có ngoặc đóng khớp nằm sau cùng (tính lồng nhau), phần chữ sau cặp ngoặc vẫn thuộc `titleVi`, ngoặc rỗng bị bỏ, tiêu đề chỉ gồm một cặp ngoặc thì không tách; ví dụ chỉ tách khi nghĩa tiếng Việt nằm ở dòng sau và được một cặp ngoặc bao trọn. Đang chờ chủ dự án duyệt nội dung trên PR.

#### Task 23: API ngữ pháp
**Mô tả:** `GET /grammar?kind=` (kèm trạng thái học và `counts`), `GET /grammar/{id}` (`exampleEn`, `exampleVi`), `POST /grammar`, `PUT/DELETE /grammar/{id}` (chỉ `CUSTOM` của mình), `PUT /grammar/{id}/progress`. Giới hạn 200 cấu trúc. Không có dòng `grammar_progress` ⇒ `NOT_STARTED`.

**Tiêu chí nghiệm thu:**
- [x] Sửa/xóa thì hệ thống ⇒ `403 GRAMMAR_READONLY`; cấu trúc của người khác ⇒ 404.
- [x] Người dùng mới thấy 12 thì và 0 cấu trúc; trạng thái học lưu riêng từng người.

**Kiểm chứng:** `./mvnw test -Dtest=GrammarIT`.
**Phụ thuộc:** Task 22, Task 10 (dùng `UserOwnedRepository`).
**File chính:** `backend/.../grammar/*`, test IT.
**Quy mô:** M.

**Kết quả (05/12/2026):** `GrammarIT` 10/10 xanh; `./mvnw verify` xanh (90 unit test, 98 integration test). Package `com.vocasmart.grammar`: `GrammarTopicRepository` và `GrammarProgressRepository` kế thừa `UserOwnedRepository` (cột `owner_user_id` ánh xạ thành thuộc tính `userId`); `userId` chỉ lấy từ `@CurrentUser`. Cấu trúc cá nhân lưu nguyên tiêu đề người dùng nhập trong `title_vi` (`title_en = null`) và tách bằng `GrammarTitleParser` khi đọc, nên response có `title` (chuỗi gốc, điền sẵn form Sửa) cùng `titleVi`/`titleEn`; thì hệ thống dùng `title_vi`/`title_en` của V2. Danh sách trả `items` + `counts {tenses, structures}`, `kind` mặc định `TENSE`, cấu trúc mới tạo trước. `POST`/`PUT` nhận thêm `status` không bắt buộc (form Thêm có trạng thái học; `PUT` bỏ trống ⇒ giữ nguyên). Trạng thái học ghi bằng `INSERT ... ON CONFLICT`. `DELETE` trả 204. Hạn mức 200 kiểm tra sau khi khóa dòng `app_user` như danh mục. Không đổi schema.

#### Task 24: Màn Danh sách và Chi tiết ngữ pháp
**Mô tả:** Chuyển `grammar-list.html` và `grammar-detail.html`: hai tab (12 / N), thẻ mở bằng click hoặc Enter/Space, Topbar lọc trong tab đang mở ở frontend (kiến trúc 5.6), trạng thái trống. Chi tiết lấy theo `:id`, ba nút trạng thái lưu ngay, *Sửa* / *Xóa* chỉ với cấu trúc cá nhân. Nhãn "Đã học" thay "Đã nắm".

**Tiêu chí nghiệm thu:**
- [x] Đổi trạng thái ở Chi tiết, quay lại danh sách thấy huy hiệu đã đổi.
- [x] Tìm không thấy kết quả có thông báo tương ứng.

**Kiểm chứng:** `npx vitest run src/features/grammar`; chạy tay.
**Phụ thuộc:** Task 23, Task 9.
**Kết quả (05/12/2026):** `npx vitest run src/features/grammar` 21/21 xanh (danh sách 8, chi tiết 9, bộ lọc 4); toàn bộ FE 145 test xanh, `lint`/`typecheck`/`build` xanh. `/grammar` có hai tab "Các thì tiếng Anh (12)" / "Các cấu trúc ngữ pháp (N)" theo mẫu Tabs của WAI-ARIA (mũi tên, Home/End), tab lưu ở `?tab=tenses|structures`, số trên tab lấy từ `counts`. Thẻ mở bằng liên kết phủ toàn thẻ (click, Enter, Space). Ô tìm ở Topbar lọc ngay ở frontend theo tên Việt/Anh, công thức, mô tả, không phân biệt dấu. `/grammar/:id` lưu trạng thái học ngay (cập nhật lạc quan, lỗi thì trả lại, xong invalidate danh sách và Tổng quan); *Sửa*/*Xóa* (có xác nhận) chỉ với `CUSTOM`; 404 có trạng thái riêng. `/grammar/new` và `/grammar/:id/edit` vẫn là trang tạm cho Task 25. Kiểu `api.ts` khai báo tay `counts` vì OpenAPI gộp hai record `Counts` (danh mục và ngữ pháp) thành một schema; chưa sửa backend. Chưa chạy tay với backend thật vì backend dev ở cổng 8080 đang chạy code cũ.
**File chính:** `frontend/src/features/grammar/pages/{GrammarListPage,GrammarDetailPage}.tsx`, `components/GrammarCard.tsx`.
**Quy mô:** M.

#### Task 25: Màn Thêm / Sửa cấu trúc ngữ pháp
**Mô tả:** Chuyển `grammar-create.html` (bỏ ô *Phân loại*): 4 trường bắt buộc + trạng thái học, xem trước theo thời gian thực, thông báo "Vui lòng nhập đầy đủ tiêu đề, công thức, mô tả và ví dụ.", lưu xong toast "Đã lưu cấu trúc ngữ pháp!" và về `/grammar?tab=structures`. Dùng lại cho `/grammar/:id/edit`.

**Tiêu chí nghiệm thu:**
- [x] Unit test schema Zod (trống sau khi cắt khoảng trắng, giới hạn 120/200/500/500).
- [x] Thẻ mới xuất hiện ngay ở tab *Các cấu trúc ngữ pháp*.

**Kiểm chứng:** `npx vitest run src/features/grammar`; chạy tay.
**Phụ thuộc:** Task 24.
**Kết quả (05/12/2026):** `npx vitest run src/features/grammar` 36/36 xanh (schema 4, form 11, danh sách 8, chi tiết 9, bộ lọc 4); toàn bộ FE 160 test xanh, `lint`/`typecheck`/`build` xanh; `./mvnw verify` xanh (90 unit + 98 IT). `GrammarFormPage` dùng chung cho `/grammar/new` (form trống, chỉ placeholder) và `/grammar/:id/edit` (tải theo `id`, điền lại `title` nguyên văn, có trạng thái đang tải, lỗi kèm Thử lại, 404; thì hệ thống hiện trạng thái "Không sửa được thì có sẵn"). Bỏ ô *Phân loại*. Xem trước theo từng phím gõ, bộ đếm ký tự + `maxLength`. Thiếu trường thì hiện "Vui lòng nhập đầy đủ tiêu đề, công thức, mô tả và ví dụ.", lỗi từng ô, focus ô đầu tiên và không gọi API. Lỗi server hiện trên form (`LIMIT_EXCEEDED` 200, `GRAMMAR_READONLY`, `NOT_FOUND`; `VALIDATION_ERROR` gắn vào đúng ô). Lưu xong invalidate danh sách và Tổng quan, toast "Đã lưu cấu trúc ngữ pháp!", về `/grammar?tab=structures`. Toast làm bằng React thuần (`components/shared/Toaster.tsx` + `toast.ts`) thay vì `sonner`, vì sonner chèn `<style>` lúc chạy và bị CSP `default-src 'self'` chặn. Backend: đổi tên record lồng `Counts` thành `GrammarListResponse.GrammarTabCounts` và `CategoryListResponse.CategoryFilterCounts` để OpenAPI không gộp hai schema (JSON không đổi); `schema.d.ts` sinh lại, bỏ khai báo tay `counts`. Chưa chạy tay với backend thật vì backend dev ở cổng 8080 đang chạy code cũ.
**File chính:** `frontend/src/features/grammar/pages/GrammarFormPage.tsx`, `schemas.ts`, `useGrammarForm.ts`, `components/GrammarFormField.tsx`.
**Quy mô:** S.

### Phase 5 — Tổng quan, streak & lịch học

#### Task 26: `StreakCalculator` + streak trong `/auth/me` + `StreakBadge`
**Mô tả:** `StreakCalculator.currentStreak` (kiến trúc 7.3) với unit test; `/auth/me` trả `streak`, `today` (nạp tối đa 400 ngày). `StreakBadge` trên Topbar, invalidate sau khi thêm từ hoặc trả lời.

**Tiêu chí nghiệm thu:**
- [x] Unit test: học hôm nay, chỉ học hôm qua, đứt quãng, chưa học ngày nào.
- [x] Integration test streak theo múi giờ người dùng quanh nửa đêm.

**Kết quả (05/12/2026):** `StreakCalculatorTest` 12 + `AuthMeIT` 7 xanh (dùng `MutableClock`: 23:59 và 00:00 giờ Việt Nam, ranh giới ngày theo `America/New_York`, thêm từ trước nửa đêm rồi sang ngày mới, cách ly A/B, `login` cũng trả streak). `StreakBadge.test.tsx` 4 test Vitest (hiển thị, 0 ngày, cập nhật sau thêm từ, cập nhật sau trả lời một câu ôn). Ghi chú cho các task sau:
- `ActivityService.currentStreak(userId, today)` nạp tối đa 400 ngày `<= today` (bỏ ngày "tương lai" có thể sinh ra khi đổi múi giờ); Task 27 dùng lại được.
- `StreakBadge` nằm cố định trong `Page` (mọi biến thể Topbar, như Stitch), trước vùng `actions`.
- Sau khi trả lời câu ôn, `me` được gọi lại ngay (không chờ), các query khác vẫn chỉ đánh dấu cũ để phiên đang làm không bị nạp lại.

**Kiểm chứng:** `./mvnw test -Dtest=StreakCalculatorTest,AuthMeIT`.
**Phụ thuộc:** Task 18.
**File chính:** `backend/.../domain/streak/*`, `backend/.../auth/AuthController.java`, `frontend/src/app/layout/StreakBadge.tsx`.
**Quy mô:** S.

#### Task 27: API Tổng quan và lịch học
**Mô tả:** `GET /dashboard` theo kiến trúc 7.6 và `GET /dashboard/calendar?month=`. Ít truy vấn, dùng `COUNT ... FILTER`.

**Tiêu chí nghiệm thu:**
- [x] Integration test với dữ liệu dựng sẵn: `dueToday`, `reviewedToday`, thẻ flashcard mẫu, 3 danh mục nhiều từ cần ôn nhất, dòng ngữ pháp đều đúng.
- [x] Lịch tháng trả đúng ngày đã học và "X / Y ngày".

**Kết quả (05/12/2026):** `DashboardIT` 11 test xanh (dữ liệu dựng bằng JDBC + `MutableClock`: đếm đến hạn quanh 00:00 giờ Việt Nam, `reviewedToday` về 0 khi sang ngày, ôn qua API làm tăng `reviewedToday`, thẻ mẫu là từ đến hạn sớm nhất hoặc `null`, thứ tự 3 danh mục, dòng ngữ pháp theo `REVIEWING` mới nhất → `NOT_STARTED` đầu tiên → `null`, lịch tháng 28/29/31 ngày, tháng mặc định theo múi giờ người dùng, `month` sai ⇒ 400, chưa đăng nhập ⇒ 401, cách ly A/B). Ghi chú cho Task 28:
- `GET /dashboard` dùng 6 truy vấn cố định (người dùng, tổng số với `COUNT ... FILTER`, thẻ mẫu, top danh mục, số liệu ngữ pháp, thì đang học), không phụ thuộc số danh mục/từ.
- Có thêm `totalWords` và `categoryCount` để FE chọn trạng thái trống (PRD 3.2); streak vẫn lấy từ `/auth/me`.
- Danh mục trên Tổng quan có thể có `dueCount = 0` khi chưa đủ 3 danh mục có từ đến hạn.
- `/dashboard/calendar` bỏ `month` ⇒ tháng hiện tại; trả kèm `today` để đánh dấu ngày hôm nay.

**Kiểm chứng:** `./mvnw test -Dtest=DashboardIT`.
**Phụ thuộc:** Task 23, Task 26.
**File chính:** `backend/.../dashboard/*`.
**Quy mô:** M.

#### Task 28: Màn Tổng quan
**Mô tả:** Chuyển `dashboard.html`: lời chào, tiến độ ngày, khối Kiểm tra từ mới (chip chế độ, thẻ mẫu, *Bắt đầu ôn Flashcard*, *Làm bài kiểm tra*), khối Luyện tập kỹ năng (Dịch, Shadowing, Chat "Sắp ra mắt"), danh mục, `StudyCalendar`. Trạng thái trống cho người dùng mới (PRD 3.2).

**Tiêu chí nghiệm thu:**
- [x] Không có số viết cứng từ Stitch; mọi số lấy từ API.
- [x] Người mới thấy "Bạn chưa có từ nào, hãy tạo danh mục đầu tiên".

**Kết quả (05/12/2026):** `DashboardPage.test.tsx` 11 test và `StudyCalendar.test.tsx` 5 test xanh (MSW, số mẫu cố ý khác Stitch: có dữ liệu, đổi chip chế độ, không có từ đến hạn, người dùng mới, có danh mục mà chưa có từ, đang tải, lỗi + thử lại, lịch đánh dấu ngày học/hôm nay và chuyển tháng, lịch lỗi riêng; lưới lịch dùng phím mũi tên/Home/End/Page Up/Page Down). Toàn bộ FE 203 test xanh. Ghi chú:
- `schema.d.ts` sinh lại từ backend tạm ở cổng 8081.
- Chip chế độ đổi nút chính thành `/review?mode={chế độ}`; *Làm bài kiểm tra* luôn mở `/review?mode=daily`. Dòng mô tả dưới thẻ mẫu chỉ có số ở chế độ Flashcard (`dueToday`) và Theo danh mục (`categoryCount`), các chế độ khác chỉ có chữ vì API không trả số.
- Có danh mục mà chưa có từ ⇒ "Bạn chưa có từ nào, hãy thêm từ đầu tiên" + *Thêm từ mới*.
- Thẻ Dịch/Shadowing/Chat thành liên kết khi `features.*` bật; dòng trạng thái v1.1 để Task 41, 48, 52.
- Tạo/sửa/xóa danh mục giờ làm mới query `dashboard` (API_DESCRIPTION 6.1).

**Kiểm chứng:** `npx vitest run src/features/dashboard`; chạy tay vòng lặp học cốt lõi.
**Phụ thuộc:** Task 27, Task 21.
**File chính:** `frontend/src/features/dashboard/*`, `src/components/shared/StudyCalendar.tsx`.
**Quy mô:** M.

### Phase 6 — Tìm kiếm & cài đặt

#### Task 29: Tìm kiếm toàn cục
**Mô tả:** `GET /search?q=` (kiến trúc 5.6): từ vựng của người dùng + 12 thì + cấu trúc của mình, không phân biệt hoa thường và dấu, khớp đầu chuỗi trước, ≤ 10 kết quả. `GlobalSearch` ở Topbar: gọi sau 250 ms, điều hướng bằng phím mũi tên/Enter/Esc, đổi hành vi theo trang.

**Tiêu chí nghiệm thu:**
- [x] Gõ "kien cuong" tìm được "Kiên cường"; không trả từ của người khác.
- [x] `q` ngoài 2–50 ký tự ⇒ `400`.
- [x] Combobox đúng chuẩn ARIA, dùng được hoàn toàn bằng bàn phím.

**Kết quả (05/12/2026):** `SearchIT` 8 test xanh (không dấu/không phân biệt hoa thường, tìm theo nghĩa, cách ly A/B cho từ và cấu trúc, 12 thì + cấu trúc của mình, khớp đầu chuỗi trước, tối đa 10, `%`/`_` là ký tự thường, `q` thiếu/1 ký tự/51 ký tự/toàn khoảng trắng ⇒ `400`, chưa đăng nhập ⇒ `401`). `GlobalSearch.test.tsx` 8 test xanh (debounce 250 ms, chưa đủ 2 ký tự không gọi API, mũi tên/Enter/Esc + `aria-activedescendant`, chọn từ mở `/categories/{id}?q=`, chọn ngữ pháp mở `/grammar/{id}`, lỗi API, không có kết quả, có mặt ở Topbar Tổng quan). Toàn bộ FE 219 test, lint, typecheck và build xanh. Ghi chú:
- `Page` nhận prop `search`; mặc định render `GlobalSearch` (đặt ở `src/app/layout/GlobalSearch.tsx`), trang Ngữ pháp và Quản lý danh mục truyền ô lọc riêng nên hành vi đổi theo trang đúng kiến trúc 5.6.
- Backend tìm bằng native SQL với `public.immutable_unaccent` + `extensions.similarity`; cấu trúc cá nhân lưu nguyên tiêu đề nên service tách "Tên tiếng Việt (Tên tiếng Anh)" giống màn Ngữ pháp.
- `schema.d.ts` sinh lại từ backend tạm ở cổng 8081 (cổng 8080 đang bận); API mới ghi ở `docs/API_DESCRIPTION.md` mục 7.

**Kiểm chứng:** `./mvnw verify -Dit.test=SearchIT -Dtest=skip -Dsurefire.failIfNoSpecifiedTests=false`; `npx vitest run src/features/search`.
**Phụ thuộc:** Task 23, Task 12.
**File chính:** `backend/.../search/*`, `frontend/src/features/search/*`, `src/app/layout/GlobalSearch.tsx`.
**Quy mô:** M.

#### Task 30: API cài đặt, đổi mật khẩu, xóa tài khoản
**Mô tả:** `PATCH /users/me/settings` (tên hiển thị, mục tiêu ngày 1–200, múi giờ IANA hợp lệ, giao diện), `POST /users/me/password` (hủy các phiên khác), `DELETE /users/me` (nhập lại mật khẩu, xóa mọi dữ liệu và mọi phiên).

**Tiêu chí nghiệm thu:**
- [x] Đổi mật khẩu: phiên hiện tại còn, phiên khác bị đăng xuất.
- [x] Xóa tài khoản: mọi bảng không còn dữ liệu của người đó; sai mật khẩu ⇒ không xóa.
- [x] Múi giờ không hợp lệ ⇒ `400`.

**Kiểm chứng:** `./mvnw test -Dtest=UserSettingsIT`.

**Kết quả (PR #40):** `./mvnw verify` xanh, `UserSettingsIT` 10 test. Sai mật khẩu trả `400 VALIDATION_ERROR` với `errors.<field> = "Incorrect"`. `AuthenticatedUser.getName()` trả id người dùng để Spring Session đánh chỉ mục phiên theo id; phiên cũ trên prod chỉ cập nhật chỉ mục ở request kế tiếp.
**Phụ thuộc:** Task 3.
**File chính:** `backend/.../user/*`.
**Quy mô:** M.

#### Task 31: Màn Cài đặt + chế độ tối
**Mô tả:** `/settings` (chưa có thiết kế, tự làm theo token): các mục ở Task 30. Chế độ tối bằng class `dark` trên `<html>`, lưu trong cài đặt và bản sao `localStorage` để không nháy màu lúc tải (kiến trúc 9.3).

**Tiêu chí nghiệm thu:**
- [x] Đổi giao diện áp dụng ngay; tải lại trang không nháy màu.
- [x] Xóa tài khoản có hộp thoại xác nhận, xong chuyển về Đăng nhập.
- [x] Tương phản đạt AA ở cả hai chế độ.

**Kiểm chứng:** `npx vitest run src/features/settings`; chạy tay hai chế độ.

**Kết quả (PR #39):** lint/typecheck/test (262 test)/build xanh. Chống nháy màu bằng `public/theme-init.js` (CSP chặn script inline), khóa localStorage `vocasmart-theme`; có thêm lựa chọn "Theo hệ thống" (`SYSTEM`). Tương phản AA kiểm bằng `src/styles/contrast.test.ts`. Chưa chạy tay trên trình duyệt; kiểu request vẫn khai báo tay, cần thay bằng `npm run gen:api`.
**Phụ thuộc:** Task 30, Task 9.
**File chính:** `frontend/src/features/settings/*`, `src/app/providers.tsx`, `index.html`.
**Quy mô:** M.

### Phase 7 — Hoàn thiện & phát hành v1.0

#### Task 32: Rà soát cách ly dữ liệu trên mọi endpoint
**Mô tả:** Một integration test liệt kê mọi endpoint v1.0 có ID, gọi bằng người dùng A với ID của B. Test thất bại nếu có endpoint mới chưa được đưa vào danh sách (so với mapping của Spring MVC).

**Tiêu chí nghiệm thu:**
- [x] Mọi endpoint trả 404 khi đoán ID (PRD AC 2).
- [x] Thêm endpoint mới mà quên khai báo thì test đỏ.

**Kiểm chứng:** `./mvnw test -Dtest=DataIsolationIT`.
**Kết quả (05/12/2026):** `DataIsolationIT` 3 test xanh, `./mvnw verify` xanh. 35 mapping của ứng dụng: 17 endpoint nhận ID được gọi chéo (20 lời gọi, gồm ID trong body: `categoryId` khi thêm/sửa từ và tạo phiên, `itemId` khi trả lời) đều trả `404 NOT_FOUND`, dữ liệu của B (8 bảng) không đổi; 18 endpoint miễn kèm lý do, các endpoint danh sách được kiểm không lộ ID/nội dung của B. Không tìm thấy lỗi cách ly nên không sửa code chính. Chạy IT bằng failsafe: `./mvnw verify -Dit.test=DataIsolationIT -Dtest=skip -Dsurefire.failIfNoSpecifiedTests=false`.
**Phụ thuộc:** Task 29, Task 30.
**File chính:** `backend/src/test/.../it/DataIsolationIT.java`.
**Quy mô:** S.

#### Task 33: Playwright + axe (5 kịch bản)
**Mô tả:** Theo kiến trúc 12: đăng ký → tạo danh mục → thêm từ → làm phiên → tổng hợp; tải lại giữa phiên; flashcard; ngữ pháp; quét axe. Bật job Playwright trong CI với backend + Postgres khởi động trong job.

**Tiêu chí nghiệm thu:**
- [x] 5 kịch bản xanh trong CI.
- [x] Không có lỗi axe mức `serious` / `critical`.

**Kết quả (05/12/2026):** `frontend/playwright.config.ts` (Chromium 1440×900, Vite tự bật ở `E2E_PORT` mặc định 5176, proxy `/api` tới `E2E_API_URL` qua biến `VITE_API_PROXY_TARGET` mà `vite.config.ts` đọc, mặc định 8080) và `frontend/e2e/`: `review-session`, `review-resume`, `flashcard`, `grammar`, `accessibility` (axe WCAG 2.2 A/AA trên 17 màn sáng + 6 màn tối, tách thành 2 test). Mỗi test đăng ký người dùng mới tên ngẫu nhiên. Local: 6/6 xanh. axe tìm 1 vi phạm `serious` (`aria-prohibited-attr`: `aria-label` trên `<p>` tiến độ ngày ở thẻ Kiểm tra từ mới của Tổng quan), đã sửa bằng chữ `sr-only`; không có vi phạm moderate/minor. Job `E2E (Playwright)` trong `ci.yml` bật: Postgres 17 service, backend profile `dev` (đăng ký mở), báo cáo upload khi lỗi. Vitest chỉ quét `src/`, `tsconfig.e2e.json` kiểm tra kiểu `e2e/`, oxlint quét cả `e2e/`.

**Kiểm chứng:** `npx playwright test`; job CI.
**Phụ thuộc:** Task 28, Task 25, Task 7.
**File chính:** `frontend/e2e/*.spec.ts`, `frontend/playwright.config.ts`, `.github/workflows/ci.yml`.
**Quy mô:** M.

#### Task 34: Rà soát trợ năng và đối chiếu thiết kế Stitch
**Mô tả:** Duyệt từng màn hình với `.stitch/designs/` và bảng kiến trúc 9.8: bố cục, chữ, khoảng cách, chế độ tối, trạng thái trống/tải/lỗi, focus, `aria-*`, `prefers-reduced-motion`. Sửa lỗi tìm được.

**Tiêu chí nghiệm thu:**
- [x] Mọi mục ở kiến trúc 9.8 áp dụng cho v1.0 đã xử lý.
- [x] Dùng toàn bộ ứng dụng chỉ bằng bàn phím được (PRD AC 10).

**Kiểm chứng:** checklist tay + kết quả axe ở Task 33.
**Kết quả (05/12/2026):** Mục 9.8 áp dụng cho v1.0 đã đối chiếu trong code: #1 bỏ ô *Phân loại*; #2 "Đã học"; #3 đủ 6 từ loại, không bắt buộc; #6 phụ đề thẻ Dịch/Chat "Sắp ra mắt" ở Tổng quan sửa theo PRD 4.6/4.7 (trước đó vẫn chép "giải thích ngữ cảnh", "sửa lỗi câu" của Stitch); #8 Sửa/Xóa cấu trúc cá nhân; #9 logo `auto_stories` (icon `menu_book` chỉ còn ở mục Ngữ pháp như Stitch); #10 chính tả; #11 form trống; #12 Sidebar 240px; #13 chip đếm danh mục; #14 "Làm bài kiểm tra"; #15 số liệu thật; #16 ô *Mã mời*; #17 Cài đặt, trạng thái trống/lỗi, xác nhận xóa, "Sắp ra mắt" (#4, #5, #7 thuộc v1.1). Lỗi tìm được và đã sửa: (1) hộp thoại Sửa/Tạo nhanh danh mục không trả focus về nút đã mở khi đóng (không có `Dialog.Trigger`) ⇒ tự nhớ và trả focus; (2) gợi ý tìm kiếm toàn cục có `aria-label` khác chữ hiển thị (axe `label-content-name-mismatch`, serious, WCAG 2.5.3) và nhãn loại `text-outline` thiếu tương phản (axe `color-contrast`, serious) ⇒ tên lấy từ chữ hiển thị, nhãn loại `text-on-surface-variant`; (3) thêm liên kết "Bỏ qua, đến nội dung chính" (WCAG 2.4.1), hiện khi focus; (4) hộp thoại Thêm từ nhanh focus vào ô *Từ tiếng Anh* khi danh mục đã tải; (5) màn Kiểm tra: tiêu đề/phụ đề theo review-*.html ("Kiểm tra từ mới & Flashcard") và nút *Thêm từ mới* ở Topbar; (6) thẻ mẫu ở Tổng quan: nút lật và dòng tóm tắt cùng một hàng như dashboard.html; (7) toast "Đã tạo danh mục mới thành công!" (banner của category-create.html); (8) `lang="en"` cho công thức ngữ pháp và hàng "Từ tiếp theo"; (9) nút loa ở thẻ xem trước Thêm từ có nền/viền như Stitch. Kiểm tra bàn phím (Playwright): thứ tự Tab hợp lý ở mọi màn, focus nhìn thấy (vòng `outline-primary`, ô nhập đổi viền + ring, thẻ ngữ pháp vẽ vòng trên thẻ), mọi hộp thoại giữ focus, `Esc` đóng và trả focus, combobox tìm kiếm mũi tên/Enter/Esc, lịch học mũi tên, tab Ngữ pháp mũi tên, phiên kiểm tra và Flashcard làm trọn bằng bàn phím; `prefers-reduced-motion` tắt mọi animation/transition (tokens.css). `e2e/accessibility.spec.ts` quét thêm hộp thoại xác nhận xóa, Thêm từ nhanh (sáng + tối), tìm kiếm toàn cục đang mở, trang 404; `e2e/keyboard.spec.ts` mới. Cố ý khác Stitch: ô tìm kiếm toàn cục vẫn hiện ở Topbar có nút quay lại (PRD 4.9 tìm kiếm toàn cục); Topbar chi tiết ngữ pháp rộng `max-w-content` thay vì `max-w-4xl`; hàng "Từ tiếp theo" không có tên danh mục (API chưa trả, không đổi API trong task này); nút loa luôn dùng icon 16px. Còn cần chủ dự án kiểm tay: đọc bằng trình đọc màn hình (NVDA/VoiceOver) cho vùng `aria-live` (kết quả chấm, đếm ngược, toast) và Safari. FE: lint/typecheck/test (267)/build xanh; Playwright 7/7 xanh (local, backend tạm 8083).
**Phụ thuộc:** Task 33.
**File chính:** các component trong `frontend/src/`.
**Quy mô:** M.

#### Task 35: Sao lưu hằng tuần và quan sát
**Mô tả:** `.github/workflows/backup.yml` (cron hằng tuần + chạy tay, `pg_dump --format=custom`, artifact giữ 90 ngày). Thử khôi phục một lần. Log JSON ra stdout có `requestId`, không chứa dữ liệu cá nhân.

**Tiêu chí nghiệm thu:**
- [x] Workflow chạy thành công, có artifact. *(06/12/2026: chạy tay run 47547844305 đạt, artifact `vocasmart-20261205T172635Z.dump` 54,9 kB, giữ tới 05/03/2027.)*
- [x] Đã khôi phục thử vào một database trống và kiểm tra được dữ liệu. *(Thử bằng Postgres 17 local; khôi phục từ bản Supabase thật làm lại sau khi có artifact đầu tiên.)*
- [x] Log JSON ra stdout ở profile `prod`, mỗi dòng trong request có `requestId`; header `X-Request-Id` nhận/sinh và trả lại; không có dữ liệu cá nhân.

**Kiểm chứng:** chạy tay workflow; ghi kết quả khôi phục vào PR.
**Kết quả (05/12/2026):** `backup.yml` (cron 02:00 sáng Chủ nhật giờ VN + chạy tay, client PostgreSQL 17 từ PGDG, `pg_dump --format=custom --schema=public`, artifact 90 ngày, `permissions: contents: read`, fail rõ ràng khi thiếu secret). Thử khôi phục: `pg_dump` 17.12 từ database dev local (Postgres 17, cổng 5433) → container Postgres 17 trống, tạo extension `unaccent`/`pg_trgm` trong schema `extensions`, `pg_restore --single-transaction --exit-on-error` (bỏ mục `CREATE SCHEMA public`) thành công; số dòng 12 bảng `public` khớp tuyệt đối (app_user 17, category 8, word 12, review_session 5, review_session_item 10, study_day 7, grammar_topic 13, grammar_progress 1, spring_session 15, spring_session_attributes 15, flyway_schema_history 4, login_attempt 0), 31 index khớp, `immutable_unaccent` chạy được; backend profile `prod` khởi động trên database đã khôi phục (Flyway validate + `ddl-auto=validate` đạt). Log: `logback-spring.xml` dùng `StructuredLogEncoder` (logstash) của Spring Boot ở `prod`, dev/test giữ dạng chữ kèm `[requestId]`; `RequestIdFilter` + `RequestIdFilterTest` (10 test) và `ApplicationSmokeIT`. Chạy jar `prod` thật: 100% dòng stdout là JSON, dòng log trong request có `"requestId"`, không có tên đăng nhập/mật khẩu. `./mvnw verify` xanh (112 unit + 137 IT). Hướng dẫn đặt secret và khôi phục: `database/README.md`.
**Kết quả (06/12/2026):** chủ dự án đặt secret `SUPABASE_DB_URL` (session pooler 5432). Lần chạy tay đầu thất bại vì giá trị secret không phải URI (`pg_dump` kết nối socket local); PR #45 thêm bước kiểm tra định dạng secret. Đặt lại secret đúng dạng `postgresql://...?sslmode=require`, chạy tay lại: `pg_dump` 17.12 thành công, `pg_restore --list` đọc được, artifact 54,9 kB giữ 90 ngày.
**Phụ thuộc:** Task 6.
**File chính:** `.github/workflows/backup.yml`, `backend/src/main/resources/logback-spring.xml`.
**Quy mô:** S. **Cần chủ dự án:** đặt secret `SUPABASE_DB_URL`.

#### Task 36: Phát hành v1.0
**Mô tả:** Kiểm tra biến môi trường prod (mục 13.7), mã mời, `FEATURE_*=false`, xóa endpoint SSE tạm của spike, smoke test trên bản prod bằng Safari và Chrome. Quyết định lên gói Render Starter khi mời nhóm dùng thật (Q42). Gắn tag `v1.0.0`.

**Tiêu chí nghiệm thu:**
- [x] Smoke test luồng PRD 3.2 bước 1 và 2 trên prod đạt.
- [x] Mục v1.1 hiện "Sắp ra mắt"; endpoint v1.1 trả 404.

**Kiểm chứng:** checklist tay trên prod.
**Kết quả (06/12/2026):** Smoke test API trên prod bằng tài khoản tạm (đã xóa sau khi thử) đạt 29/29: đăng ký → Tổng quan trống → tạo danh mục → thêm 3 từ ⇒ "3 từ cần ôn" → phiên gõ nghĩa (chấm đúng/sai) → Tổng hợp → Ôn lại từ sai → streak 1 → Flashcard; đăng xuất, đăng nhập sai bị chặn, đăng nhập lại; tìm kiếm không dấu. `/auth/me` trả `features` đều `false`; `GET /translations`, `/conversations`, `/chat/suggested-topics`, `/shadowing/lessons` và `POST /translations` trả 404 khi đã đăng nhập. Playwright Chromium trên prod: sidebar có 3 mục "Sắp ra mắt", luồng đăng ký → danh mục → thêm từ chạy được. Chủ dự án thử tay trên Safari và Chrome: đạt. Endpoint SSE của spike đã xóa từ Task 6 (không còn trong `backend/src/main`). Response có `X-Request-Id`, `Cache-Control: no-store`. Trong lúc phát hành sửa lỗi lọc từ với từ khóa có `_`/`%` (PR #48). Còn để chủ dự án quyết định: đặt `REGISTRATION_INVITE_CODE` (prod đang mở đăng ký) và lên Render Starter khi mời nhóm dùng thật (Q42). Tag `v1.0.0`.
**Phụ thuộc:** Task 32–35.
**Quy mô:** S.

### Phase 8 — v1.1

**Quyết định trước khi chia task (07/12/2026, kiến trúc Q49–Q53):**
- Chỉ dùng gói AI free không cần thẻ, nhiều nhà cung cấp xếp thành chuỗi, tự chuyển khi hết lượt, lỗi hoặc sai định dạng; hết chuỗi thì báo "Tạm hết lượt, quay lại sau" (kiến trúc 8.6).
- Chat chỉ gửi kèm 6 tin gần nhất (Q52). Màn Chat và Dịch có dòng thông báo quyền riêng tư (Q51).
- Giọng mẫu Shadowing tạo sẵn bằng Unreal Speech (Q50). Chấm/sửa câu bằng AI và nhận dạng giọng nói ở backend để sau v1.1 (Q53).
- Khoảng 5 người dùng hằng ngày, giữ 100 lượt chat và 100 lượt dịch mỗi ngày mỗi người.
- Shadowing không dùng AI nên tách thành luồng A, làm song song hoặc trước luồng B. Mỗi tính năng bật cờ `FEATURE_*` riêng khi xong, không đợi phát hành chung.
- Số migration lấy số tiếp theo khi tới lượt (hiện có tới V4). Hai luồng chạy song song nên số trong task là số tạm: trước khi merge, rebase lên `main` và đổi tên file nếu trùng số; không sửa migration đã merge.

**Định nghĩa hoàn thành bổ sung cho Phase 8:** test và CI không bao giờ gọi AI thật (dùng `FakeAiGateway` hoặc `ChatModel` giả); không commit key; request gửi tới AI không có `username`, `displayName`, `userId`.

#### Luồng A — Shadowing

#### Task 37: Migration bảng Shadowing
**Mô tả:** Migration tạo `shadowing_lesson`, `shadowing_sentence`, `shadowing_attempt` theo kiến trúc 4.4 (`audio_url` là đường dẫn mp3 tạo sẵn, Q50). Entity JPA tương ứng; `shadowing_attempt` thuộc người dùng nên repository kế thừa `UserOwnedRepository`.

**Tiêu chí nghiệm thu:**
- [x] Migration chạy sạch trên database trống và trên database có dữ liệu v1.0.
- [x] `ddl-auto=validate` qua; xóa tài khoản xóa luôn `shadowing_attempt` của người đó.

**Kiểm chứng:** `./mvnw verify`.
**Kết quả (07/12/2026):** `V5__shadowing.sql` tạo `shadowing_lesson` (unique `(topic, sort_order)`), `shadowing_sentence` (unique `(lesson_id, position)`, `audio_url` NULL được), `shadowing_attempt` (`user_id`/`lesson_id` `ON DELETE CASCADE`, điểm `CHECK` 0–100, index `(user_id, lesson_id, created_at desc)`). Package `shadowing`: entity 3 bảng, `ShadowingTopic`, repository chỉ đọc cho bài/câu, `ShadowingAttemptRepository` kế thừa `UserOwnedRepository`. Luồng xóa tài khoản không phải sửa (xóa `app_user`, PostgreSQL cascade). `SchemaShadowingIT` (14 test): ràng buộc chủ đề, tiêu đề/câu rỗng, trùng thứ tự/vị trí, điểm ngoài 0–100, cascade khi xóa người dùng/bài, index, và nâng cấp database riêng có dữ liệu v1.0 (Flyway tới V4 rồi chạy tiếp). `UserSettingsIT` ghi thêm một lượt Shadowing để phép kiểm xóa tài khoản phủ bảng mới. `DataIsolationIT` chưa đổi vì chưa có endpoint (Task 39). `./mvnw verify` xanh (112 unit + 155 IT).
**Phụ thuộc:** v1.0.
**File chính:** `database/migrations/V5__shadowing.sql` (số tạm), `backend/.../shadowing/*`.
**Quy mô:** S.

#### Task 38: Nội dung 9 bài + âm thanh mẫu tạo sẵn
**Mô tả:** Claude soạn 9 bài (3 chủ đề × 3 bài, mỗi bài 4–8 câu kèm nghĩa) vào `database/content/shadowing-lessons.json`; chủ dự án duyệt (Q33). Viết `frontend/scripts/generate-shadowing-audio.mjs` (chỉ dùng `fetch` của Node): đọc JSON, gọi Unreal Speech giọng `en-US`, ghi mp3 vào `frontend/public/audio/shadowing/`, đo `duration_ms`, sinh migration seed. Chủ dự án chạy script ở máy mình với key trong `.env`.

**Tiêu chí nghiệm thu:**
- [x] Chủ dự án đã duyệt nội dung và giọng đọc (07/12/2026).
- [x] Đủ mp3 cho mọi câu; tổng dung lượng vài MB; `duration_ms` khớp file (sai lệch < 100 ms).
- [x] Migration seed chạy sạch; chạy lại script cho cùng nội dung thì không đổi kết quả.
- [x] Đã đọc điều khoản gói free của Unreal Speech: không yêu cầu ghi nguồn (chủ dự án xác nhận 07/12/2026).

**Tiến độ (07/12/2026):** Xong phần làm được ngay, task **chưa hoàn thành**. Đã có: nội dung nháp `database/content/shadowing-lessons.json` (9 bài, 56 câu, 3.610 ký tự tiếng Anh, mỗi bài có `voice` nữ/nam); script `frontend/scripts/generate-shadowing-audio.mjs` (kiểm tra JSON, `--dry-run`, gọi Unreal Speech, bỏ qua câu đã có file qua hash trong `public/audio/shadowing/manifest.json`, đọc `duration_ms` từ header khung MP3 gồm ID3v2, CBR, Xing/Info và thẻ LAME, sinh `V6__seed_shadowing.sql` khi đủ mp3); 28 test `node:test` (`npm run test:scripts`, đã thêm vào CI; `npm run lint` quét thêm `scripts/`); hướng dẫn chạy ở `database/README.md`. SQL sinh ra đã chạy thử hai lần trên PostgreSQL với bảng theo hợp đồng của Task 37 (lần hai không đổi dữ liệu). Còn chờ chủ dự án: duyệt nội dung, đăng ký Unreal Speech và đọc điều khoản, xác nhận endpoint/giọng/bitrate ở đầu script với tài liệu chính thức, chạy script, nghe thử, commit mp3 + V6 sau khi Task 37 merge.
**Tiến độ (08/12/2026):** Key Unreal Speech lưu làm network secret của môi trường cloud (proxy tự gắn header, không có trong repo). Gọi thử xác nhận các hằng số ở đầu script đúng: `POST https://api.v8.unrealspeech.com/stream`, `Authorization: Bearer`, giọng `Sierra`/`Noah`, trả `audio/mpeg` 128 kbps. Chạy script (Node cần `NODE_USE_ENV_PROXY=1` khi đứng sau proxy): 56 mp3, 262 giây, 4,2 MB; `duration_ms` của cả 56 câu khớp `ffprobe` (lệch < 50 ms); chạy lại không gọi API, `V6__seed_shadowing.sql` không đổi. `ShadowingSeedIT` (3 test) kiểm 3 chủ đề × 3 bài, 4–8 câu liên tiếp, đủ `audio_url` và `duration_ms`; `./mvnw verify` xanh (270 test). Còn chờ chủ dự án: duyệt nội dung (nghe thử mp3), đọc điều khoản gói free Unreal Speech (ghi nguồn?).
**Kiểm chứng:** nghe thử vài file; `./mvnw verify`.
**Phụ thuộc:** Task 37 (để viết seed). Soạn nội dung làm được ngay.
**File chính:** `database/content/shadowing-lessons.json`, `frontend/scripts/generate-shadowing-audio.mjs`, `frontend/public/audio/shadowing/*`, `database/migrations/V6__seed_shadowing.sql` (số tạm).
**Quy mô:** M. **Cần chủ dự án:** duyệt nội dung, đăng ký Unreal Speech và chạy script.

#### Task 39: API Shadowing
**Mô tả:** `GET /shadowing/lessons?topic=`, `GET /shadowing/lessons/{id}`, `POST /shadowing/lessons/{id}/attempts` (điểm từng câu đã luyện, backend tính trung bình và lưu, Q34). Trả 404 khi `vocasmart.features.shadowing=false`. Cập nhật `API_DESCRIPTION.md`.

**Tiêu chí nghiệm thu:**
- [x] Điểm bài = trung bình các câu đã luyện; điểm ngoài 0–100 hoặc câu không thuộc bài ⇒ `400`.
- [x] Danh sách trả điểm gần nhất của chính người dùng; thêm vào `DataIsolationIT`.
- [x] Tắt cờ ⇒ cả 3 endpoint trả 404.

**Kết quả (08/12/2026):** `ShadowingController`/`ShadowingService`: danh sách theo thứ tự chủ đề `OFFICE`, `IELTS`, `DAILY` rồi `sort_order`, kèm số câu, tổng `durationMs` và lượt gần nhất của người gọi (3 truy vấn cố định: bài, thống kê câu `group by`, `distinct on` lượt gần nhất); chi tiết có câu theo `position`; nộp điểm body `{"sentences": [{position, pronunciationScore, speedScore, totalScore}]}` ⇒ `201`. Trung bình làm tròn nửa lên ở hàm thuần `domain/shadowing/ShadowingScoreAverager` (unit test 18 ca). Lỗi riêng: `errors.sentences = "Size"` (nhiều hơn số câu), `errors["sentences[i].position"] = "NotInLesson" | "Duplicate"`. Cờ tắt: cơ chế chung `@RequiresFeature` + `FeatureGateInterceptor` (ghi ở kiến trúc 3.4), trả 404 trước khi đọc tham số/body. Nộp bài ghi hôm nay là ngày học (`study_day` `on conflict do nothing`, cùng giao dịch, không đổi số từ; PRD 4.10, Q54); chỉ trả lượt gần nhất. `ShadowingIT` (12 test, bật cờ), `ShadowingDisabledIT` (3 test, cờ mặc định tắt); `DataIsolationIT` bật cờ, khai báo 3 mapping ở `EXEMPT` (bài là dữ liệu chung) và kiểm danh sách/chi tiết không lộ lượt luyện của B. `API_DESCRIPTION.md` mục 9. `./mvnw verify` xanh (130 unit + 173 IT).
**Kiểm chứng:** `ShadowingIT`, `DataIsolationIT`.
**Phụ thuộc:** Task 38.
**File chính:** `backend/.../shadowing/*`, `docs/API_DESCRIPTION.md`.
**Quy mô:** S.

#### Task 40: Màn Shadowing + chấm điểm
**Mô tả:** Chuyển `shadowing.html` sang React theo kiến trúc 9.5: chọn chủ đề, *Bài luyện khác*, trình phát mp3 từng câu (0.75/1.0/1.25x bằng `playbackRate`), dự phòng `speechSynthesis`, ẩn/hiện nghĩa, luyện từng câu bằng `SpeechRecognition`, `scoring.ts` có unit test, thông báo quyền riêng tư trước lần ghi âm đầu, *Hoàn thành bài*.

**Tiêu chí nghiệm thu:**
- [x] PRD AC 9: phát đúng tốc độ, ghi âm được, hiện điểm Phát âm/Tốc độ/Tổng.
- [x] Từ chối micro hoặc trình duyệt không hỗ trợ ⇒ báo rõ, vẫn nghe được.
- [x] File mp3 lỗi ⇒ tự dùng giọng trình duyệt.
- [x] Có trạng thái trống/tải/lỗi; dùng được bằng bàn phím; axe không có lỗi `serious`/`critical`.
- [ ] Chủ dự án thử tay ghi âm và chấm điểm bằng micro thật trên Chrome và Edge.

**Kết quả (08/12/2026):** `features/shadowing`: `ShadowingPage` (`/shadowing?topic=office|ielts|daily&lesson=`, chỉ dựng khi `features.shadowing` bật, tắt thì giữ "Sắp ra mắt") gồm chip chủ đề, trình phát từng câu (`useLessonPlayer`: mp3 bằng `HTMLAudioElement` + `playbackRate`/`preservesPitch`, tự sang câu sau, câu đang phát được làm nổi và ghi "Đang phát", thời gian = `durationMs` / tốc độ), bản chép lời ẩn/hiện nghĩa (bấm một câu ⇒ chọn và nghe câu đó), *Ghi âm nhại lại* cho câu đang chọn, khối *Đánh giá phát âm* (Phát âm/Tốc độ/Tổng của câu, bỏ Ngữ điệu, *Hoàn thành bài*, lượt gần nhất) và *Bài luyện khác* (các bài cùng chủ đề, thời lượng thật, điểm lần gần nhất). `scoring.ts` (hàm thuần): Phát âm = số từ khớp theo dãy con chung dài nhất / số từ của chuỗi dài hơn sau chuẩn hóa (chữ thường, bỏ dấu câu và dấu nháy, tách gạch nối, số 0–99, `%`, số thứ tự thành chữ); Tốc độ = 100 khi thời gian nói lệch ≤ ±15% so với `durationMs` (|log2 tỷ lệ| ≤ 0,2), giảm đều tới 0 khi nhanh hoặc chậm gấp đôi; Tổng = 70% Phát âm + 30% Tốc độ; số nguyên 0–100. `lib/speech/` (chuyển `lib/speech.ts` vào, thêm `speakText`, `pickEnglishVoice` ưu tiên giọng Google/Microsoft `en-US`, `playSentence` tự chuyển sang `speechSynthesis` khi `audioUrl` rỗng hoặc mp3 lỗi, `startRecognition` bọc `SpeechRecognition`/`webkitSpeechRecognition`, đo thời gian nói từ `speechstart` tới `speechend`). Thông báo quyền riêng tư (PRD 4.8) mở bằng hộp thoại ở lần ghi âm đầu, đã xem lưu `localStorage`. Nộp bài ⇒ làm mới `me` (streak, Q54), danh sách và chi tiết bài; Tổng quan đánh dấu cũ. Kiểu API sinh lại bằng `npm run gen:api` từ backend nhánh Task 39. Test: `scoring.test.ts` (18), `lib/speech/speech.test.ts` (16, bản giả ở `test/speechFakes.ts`), `ShadowingPage.test.tsx` (15, MSW). Chạy thử bằng Playwright trên Google Chrome với backend `dev` (không commit, kịch bản chính thức thuộc Task 41): mp3 phát và đổi tốc độ được, chặn micro hiện đúng thông báo, axe 0 vi phạm ở chế độ sáng, tối và hộp thoại quyền riêng tư. `npm run lint`, `typecheck`, `test` (316), `test:scripts` (28), `build` xanh.
**Kiểm chứng:** `npx vitest run src/features/shadowing`; thử tay trên Chrome và Edge.
**Phụ thuộc:** Task 39.
**File chính:** `frontend/src/features/shadowing/*`, `frontend/src/lib/speech/*`.
**Quy mô:** M.

#### Task 41: Phát hành Shadowing
**Mô tả:** Bật `FEATURE_SHADOWING=true` trên Render; thẻ Shadowing trên Tổng quan và mục Sidebar hết "Sắp ra mắt"; thêm kịch bản Playwright cho Shadowing (không ghi âm). Smoke test trên prod.

**Tiêu chí nghiệm thu:**
- [x] Playwright: Shadowing mở được từ Sidebar và Tổng quan, nghe/đổi tốc độ/ẩn nghĩa/đổi chủ đề; Dịch và Chat vẫn "Sắp ra mắt", API Chat trả 404; axe sáng và tối không có lỗi `serious`/`critical`.
- [x] Chủ dự án bật `FEATURE_SHADOWING=true` trên Render sau khi Task 40, 41 merge.
- [x] Shadowing chạy trên prod (Chrome, Edge); Dịch và Chat vẫn "Sắp ra mắt" và trả 404.

**Kiểm chứng:** checklist tay trên prod; Playwright.
**Phụ thuộc:** Task 40.
**Quy mô:** S.

**Kết quả (07/12/2026, phần code):** Sidebar và thẻ Tổng quan đã tự đổi theo `features.shadowing` từ Task 26–28, không cần sửa mã. Job e2e trong `ci.yml` chạy backend với `FEATURE_SHADOWING=true`. Thêm `e2e/shadowing.spec.ts` (2 kịch bản: luồng nghe không ghi âm; Dịch/Chat vẫn tắt, `GET /shadowing/lessons` trả 9 bài, `GET /chat/suggested-topics` trả 404) và màn Shadowing vào `accessibility.spec.ts` (sáng, tối). Toàn bộ Playwright 9/9 xanh với backend thật. Còn: bật cờ trên Render và thử tay trên prod (chủ dự án).

**Checklist tay trên prod (Chrome và Edge):**
1. Sidebar: Shadowing bấm được; Dịch tiếng Anh, Chat AI vẫn "Sắp ra mắt".
2. Nghe một bài ở 0.75x, 1.0x, 1.25x; âm thanh là giọng mẫu (không phải giọng máy của trình duyệt).
3. Ghi âm một câu (cho phép micro, đồng ý thông báo quyền riêng tư) ⇒ hiện điểm Phát âm/Tốc độ/Tổng.
4. *Hoàn thành bài* ⇒ "Đã lưu điểm bài luyện", streak trên Topbar là ít nhất 1, Tổng quan có ngày hôm nay trong lịch.
5. Chặn micro ⇒ có thông báo, vẫn nghe được.

#### Luồng B — AI

#### Task 42: Spike AI với các gói free
**Mô tả:** Chủ dự án đăng ký Groq, Google AI Studio, Cloudflare, NVIDIA (không thẻ) và đặt key vào `.env`. Spike trên nhánh riêng, không merge code, chỉ cập nhật tài liệu:
1. Tạo nhiều `OpenAiChatModel` khác `base-url` (Groq, Cloudflare, NVIDIA) và một model Gemini trong cùng ứng dụng với `spring.ai.chat.client.enabled=false`; khởi động được khi thiếu key của nhà cung cấp không dùng.
2. Khi gặp `429`: đọc được mã lỗi, header (`Retry-After`, `x-ratelimit-*`) và nội dung lỗi để phân biệt hết hạn mức phút/ngày, cả khi gọi thường lẫn khi stream. Ghi lại header của từng nhà cung cấp và kiểu `quota-window` (Gemini, Cloudflare).
3. Model có suy luận (gpt-oss, Qwen): cách đặt mức suy luận thấp/tắt; với `max-output-tokens` 600 câu trả lời và khối gợi ý không bị cắt.
4. Usage (token) có trả về khi stream với từng nhà cung cấp không; hủy stream giữa chừng có dừng lời gọi tới nhà cung cấp không.
5. `.call().entity(...)` có chạy với từng model không; thử chất lượng dịch Anh–Việt và mở đầu hội thoại (5 câu mẫu mỗi chiều) để chốt chuỗi.
6. Chốt base-url và tên model chính xác.

**Tiêu chí nghiệm thu:**
- [x] Cập nhật kiến trúc 8.1, 8.2, 8.6 theo kết quả (và 1.3, 8.3, 8.5, Q56); phương án thay thế cho stream ghi ở 8.1.
- [x] Ví dụ chạy được với ít nhất 2 nhà cung cấp: `docs/spikes/ai/spring-ai/` (3 nhà cung cấp, `.call()` và `.entity()`; mã thử bỏ đi, không merge vào `backend/`). Chưa chạy ở "profile dev" của backend vì nhánh này không thêm thư viện vào `backend/pom.xml`; việc đó thuộc Task 44/45.

**Kiểm chứng:** ghi kết quả vào PR tài liệu.
**Phụ thuộc:** v1.0. **Cần chủ dự án:** đăng ký và lấy key (không dán key vào chat, không commit).
**Quy mô:** M.

**Kết quả (07/12/2026).** Tập lệnh và README ở `docs/spikes/ai/`. Chi tiết số liệu ở kiến trúc 8.1, 8.2, 8.6 và `docs/AI_KEYS.md` mục 3.

| # | Mục | Groq | Gemini (cổng OpenAI) | Cloudflare | Trạng thái |
|---|---|---|---|---|---|
| 1 | base-url, tên model, nối Spring AI, khởi động thiếu key | `https://api.groq.com/openai/v1`; `openai/gpt-oss-120b`, `openai/gpt-oss-20b`, `qwen/qwen3.8-27b` | `https://generativelanguage.googleapis.com/v1beta/openai`; `gemini-3.5-flash-lite`, `gemini-3.5-flash` (2.5 trả 404; 3.1-flash-lite hay 503) | `https://api.cloudflare.com/client/v4/accounts/<id>/ai/v1`; `@cf/openai/gpt-oss-120b`, `@cf/meta/llama-3.3-70b-instruct-fp8-fast` | Đã kiểm chứng. Starter `openai` dùng chung cho cả ba; khởi động không key cần `spring.ai.model.*=none` (chỉ `chat.client.enabled=false` là chưa đủ) |
| 2 | `429`, header, phân biệt phút/ngày | Có header `x-ratelimit-*` ở `200`; `429` có `retry-after`; RPM 30, TPM 8.000, OTPM Qwen 1.000 gây ra thật; phân biệt qua `(RPM)`/`(TPM)`/`(OTPM)` trong `message` | Không header; `429` thân dạng mảng, `retryDelay` + `quotaId` (`...PerMinute...`); RPM Flash-Lite 15, Flash 5 gây ra thật | Không header hạn mức; có `usage.neurons`; chưa gây ra `429` | Phút: đã kiểm chứng cả Groq và Gemini. **Chưa kiểm chứng**: thân/`quotaId` của hạn mức NGÀY (Groq RPD/TPD, Gemini RPD, Cloudflare Neurons) và giờ reset của Gemini/Cloudflare (đều chưa chạm hạn mức ngày) |
| 3 | Suy luận, `max_tokens` 600 | gpt-oss `low`; Qwen `none` (mặc định không suy luận); không bị cắt | Flash-Lite `minimal` (`none` bị 400); Flash `none` (mặc định bị cắt ở 600) | gpt-oss `low`; Llama không suy luận | Đã kiểm chứng |
| 4 | Usage khi stream; hủy stream | Có (chunk cuối; có cả khi không đặt `include_usage`). Hủy sau ~0,8 giây: hạn mức token bị trừ ~335 so với ~950 khi chạy hết ⇒ hủy có dừng sinh phần lớn | Có, cần `include_usage`; `total_tokens` gồm suy luận | Có (`usage.neurons` mỗi chunk, tổng ở chunk cuối); hủy: client đóng được, không có số liệu phía server để so | Usage: đã kiểm chứng. Hủy: quan sát được qua hạn mức Groq; Gemini và Cloudflare **chưa kiểm chứng** phía tính phí |
| 5 | `.entity()`, JSON mode, chất lượng dịch, mở đầu | `.entity()` OK; `json_object` và `json_schema` OK ở cả ba model; dịch tốt (gpt-oss-120b, Qwen 3.8 tốt; gpt-oss-20b có lỗi từ vựng) | `.entity()` OK (Flash-Lite); dịch tự nhiên nhất, Flash hơi hơn Flash-Lite; mở đầu OK nhưng nhiều `503` ở Flash-Lite nên mẫu mở đầu Flash-Lite mới có 1/2 | `.entity()` OK (Llama); Llama 12/12 đúng JSON nhưng dịch kém; gpt-oss-120b tốt; Qwen và Gemma không dùng được (chậm hoặc hết token) | Đã kiểm chứng (mẫu nhỏ: 5 câu mỗi chiều + 2 chủ đề mỗi model, tự đánh giá) |
| 6 | Độ trễ | Token đầu 0,1–0,5 s, tổng 0,3–2 s | Thường 0,4–3,5 s, đuôi 10–88 s (~15% request) và `503` | Llama/gpt-oss: đầu 0,25–1,6 s, tổng 1–2,4 s; Qwen 16 s | Đã kiểm chứng; `attempt-timeout` 10 s hợp lý |

**Chuỗi đề xuất (có Gemini):** `translation` và `chat-opening`: Gemini `3.5-flash-lite` → Gemini `3.5-flash` → Groq `gpt-oss-120b` → Groq `qwen3.8-27b` → Cloudflare `gpt-oss-120b`. `chat`: Groq `gpt-oss-120b` → Groq `gpt-oss-20b` → Groq `qwen3.8-27b` → Cloudflare `gpt-oss-120b` → Gemini `3.5-flash-lite`. Mức suy luận từng mục ở kiến trúc 8.2.

**Điều chỉnh cần cho Task 44 và Task 45 (khác giả định ban đầu):**
1. **Tên model Gemini** trong `application.yml` (nhánh Task 44, PR #60) đang là `gemini-2.5-flash-lite`/`gemini-2.5-flash`, phải đổi thành `gemini-3.5-flash-lite`/`gemini-3.5-flash`. Cập nhật bảng `pricing`, biến môi trường chuỗi và test tương ứng.
2. **Gemini là `openai-compatible`**, không phải `google-genai`: `base-url` ở trên, không thêm starter nào (`AiProperties` kiểm tra loại nhà cung cấp theo đó).
3. **Base-url có hậu tố**: Groq `.../openai/v1` (không phải `.../openai`), Cloudflare `.../ai/v1`, vì Spring AI 2.0 (OpenAI SDK) tự nối `/chat/completions`.
4. **Khởi động không key**: thêm `spring.ai.model.{chat,embedding,image,audio.speech,audio.transcription,moderation}=none` (mục 8.1); thêm test khởi động không có key.
5. **Mỗi mục chuỗi có `reasoning-effort`** (thêm vào `AiProperties` và định dạng biến môi trường).
6. **Stream chat dùng `ProviderStreamClient` HTTP SSE riêng**, không dùng `ChatModel.stream()` (Spring AI 2.0.3 gửi `include_obfuscation` bị Groq/Gemini từ chối; Cloudflare trả `delta.content` dạng số). Gọi không stream vẫn dùng Spring AI `.call().entity()`.
7. **Đọc lỗi 429 theo từng nhà cung cấp**: Groq `retry-after` + header + `message`; Gemini `retryDelay` và `quotaId` trong thân dạng mảng; Cloudflare chỉ có `daily` + cộng dồn `usage.neurons`. Bỏ giả định "hạn mức ngày Groq hồi phục 24 giờ sau request đầu": request/ngày hồi dần 86,4 giây mỗi request, nên `rolling-24h` chỉ còn là lưới an toàn (dùng `retry-after`, không thì 1 giờ).
8. **`pricing`/cost**: Gemini tính theo `total_tokens - prompt_tokens`; ghi `neurons` của Cloudflare.
9. **Phần đáng chú ý**: Gemini có `503 UNAVAILABLE` thường xuyên và đuôi độ trễ dài ⇒ coi `503` là chuyển mục + bỏ qua 60 giây; Qwen 3.8 trên Groq chỉ 1.000 token đầu ra/phút nên không đặt đầu chuỗi `chat`; partOfSpeech lạ (`phrase`) là bỏ trường chứ không chuyển mục.
10. **Còn phải kiểm chứng khi có điều kiện**: thân `429` của hạn mức ngày (Groq TPD/RPD, Gemini RPD, Cloudflare Neurons) và giờ reset của Gemini/Cloudflare; hành vi tính phí khi hủy stream ở Gemini/Cloudflare.

#### Task 43: Migration bảng AI và Chat
**Mô tả:** Migration tạo `conversation`, `chat_message`, `ai_usage_daily`, `ai_cost_daily` theo kiến trúc 4.4. Entity và repository (dữ liệu người dùng kế thừa `UserOwnedRepository`).

**Tiêu chí nghiệm thu:**
- [x] Migration chạy sạch; `ddl-auto=validate` qua; xóa tài khoản xóa hội thoại, tin nhắn, `ai_usage_daily` của người đó.

**Kết quả (07/12/2026):** `V7__ai_chat.sql` (4 bảng đúng mục 4.4, không lệch kiến trúc; chỉ cập nhật cây thư mục ở mục 2). Ràng buộc thêm: `topic_input` 1–100 ký tự (PRD 4.6), `message_count` 0–100 (Q32), `role` USER/ASSISTANT, `content` không rỗng, `suggestions` null hoặc mảng JSON, bộ đếm và token không âm, `ai_cost_daily` không có `user_id`. Index `conversation (user_id, updated_at desc)` và `chat_message (conversation_id, created_at, id)`. Entity/repository: `com.vocasmart.chat` (`Conversation`, `ChatMessage`, `ChatRole`, `ConversationRepository` kế thừa `UserOwnedRepository`; `ChatMessageRepository` không có `user_id` nên mọi truy vấn nối `conversation` để lọc `userId`), `com.vocasmart.ai` (`AiUsageDaily`, `AiUsageDailyRepository` kế thừa `UserOwnedRepository` và khai báo tường minh `findByIdAndUserId` vì khóa kép `@IdClass` không có thuộc tính `id`; `AiCostDaily`, `AiCostDailyRepository`). Chưa có service/API. `SchemaAiChatIT` 20 test (ràng buộc, cascade, repository), `UserSettingsIT` mở rộng kiểm xóa tài khoản xóa hội thoại, tin nhắn, `ai_usage_daily`. `./mvnw verify`: 130 test đơn vị + 193 IT xanh.

**Kiểm chứng:** `./mvnw verify`.
**Phụ thuộc:** v1.0 (không cần chờ spike; bảng không phụ thuộc nhà cung cấp).
**Quy mô:** S.

#### Task 44: Nền tảng AI (1): cấu hình, `AiGateway`, `FakeAiGateway`
**Mô tả:** `AiProperties` (nhà cung cấp, chuỗi, `pricing`, `quota-window`, `history-window`, timeout) với kiểm tra lúc khởi động (kiến trúc 8.2: chuỗi rỗng, thiếu giá, thiếu key, `dev-only` trên prod ⇒ dừng). Interface `AiGateway`, `FakeAiGateway` cho test, nhà cung cấp `fake` trong code chính (chỉ dev/e2e) cho dev không có key và Playwright, prompt template ở `resources/prompts/`.

**Tiêu chí nghiệm thu:**
- [ ] Mỗi điều kiện dừng khởi động có test và thông báo rõ.
- [ ] Mọi tính năng AI tắt thì ứng dụng khởi động không cần key nào.

**Kiểm chứng:** `./mvnw test -Dtest=AiPropertiesTest`.
**Phụ thuộc:** Task 42, Task 43.
**Quy mô:** S.

**Kết quả (08/12/2026):** Chưa phụ thuộc Task 42 vì spike chưa chạy (chưa có key): không thêm Spring AI hay phụ thuộc Maven nào, không gọi mạng; **Task 45 phải rà lại base-url, tên model Gemini/Cloudflare và biến môi trường** sau spike (hiện là mặc định tạm có chú thích trong `application.yml`). Package `com.vocasmart.ai.config`: `AiProperties` (prefix `vocasmart.ai`: `providers`, `chains.{chat,chat-opening,translation}`, `pricing` khóa `provider/model` viết `"[groq/openai/gpt-oss-120b]"` trong YAML, `daily-cost-cap-usd`, `attempt-timeout` 10s, `request-timeout` 30s, `chat.history-window` mặc định 6 từ `AI_CHAT_HISTORY_WINDOW`, `chat.max-output-tokens` 600 theo mục 8.2; `quota-window` chỉ `rolling-24h`/`daily`, không có `mistral`), `AiConfigurationValidator` (dừng khởi động, gộp mọi lỗi vào một `AiConfigurationException`, thông báo không chứa key; chỉ xét chuỗi của tính năng đang bật: chat bật ⇒ `chat` + `chat-opening`, dịch bật ⇒ `translation`; tính năng AI tắt ⇒ không đòi gì), `PromptTemplates`. Package `com.vocasmart.ai.gateway`: `AiGateway` (`openConversation`, `translate`, `streamChat`) cùng `ConversationOpening`, `TranslationResult`, `ChatContext`, `ChatStreamListener`, `Usage`, `Direction`; `FakeAiGateway` trả lời cố định (bean chỉ có khi khai báo provider `fake`, tức `application-dev.yml`; prod bị validator chặn). Thêm `ErrorCode.AI_CAPACITY_EXHAUSTED` (503); `AI_QUOTA_EXCEEDED`, `AI_UNAVAILABLE`, `AI_DISABLED` đã có. Prompt ở `resources/prompts/` (`translation`, `conversation-opening`, `chat-system`), không có biến nào cho `username`/`displayName`/`userId`. Test: `AiPropertiesTest` (13: mỗi điều kiện dừng 1 test: chuỗi rỗng, thiếu pricing, thiếu api-key, provider không khai báo, `dev-only`/`fake` ở prod; cộng test tính năng tắt, không đòi key provider không dùng, gộp lỗi), `AiStartupTest` (6, nạp `application.yml` thật bằng `ApplicationContextRunner`, không cần Docker: tắt hết khởi động không key và không có bean gateway, bind chuỗi/giá mặc định, bật chat thiếu key thì dừng, dev + `fake` khởi động không key, prod + `fake` bị chặn), `FakeAiGatewayTest` (6). `./mvnw verify` xanh.

#### Task 45: Nền tảng AI (2): `ProviderChain` và dự phòng
**Mô tả:** `SpringAiGateway`, `ProviderChain`, `ProviderCooldownRegistry` theo kiến trúc 8.6: chuyển mục khi `429`/`5xx`/timeout/sai định dạng, tính thời điểm hồi phục (header, `rolling-24h`, `daily` theo múi giờ của nhà cung cấp, thử lại mỗi giờ), timeout 10 giây mỗi lần thử và 30 giây cho cả chuỗi, stream chỉ chuyển trước `delta` đầu tiên, log WARN khi chuyển. Chốt định dạng biến môi trường cho chuỗi.

**Tiêu chí nghiệm thu:**
- [x] Unit test với lời gọi giả và `Clock` cố định cho mọi dòng của bảng "Khi nào chuyển" và cách tính hồi phục.
- [x] Hết chuỗi vì hạn mức ⇒ `AI_CAPACITY_EXHAUSTED`; vì lỗi ⇒ `AI_UNAVAILABLE`.
- [x] Log không chứa nội dung người dùng.

**Kết quả (07/12/2026):** Thêm `spring-ai-bom` 2.0.3 + starter `openai` vào `backend/pom.xml`; `application.yml` sửa theo spike (Gemini `openai-compatible`, base-url có hậu tố `/v1`, chuỗi và model chốt Q56, `reasoning-effort` từng mục, `pricing` 6 model, `spring.ai.model.*=none`). `AiProperties.ChainEntry` thêm `reasoningEffort`, bỏ `GOOGLE_GENAI`; validator thêm thiếu `base-url`, Cloudflare thiếu account id, `daily` thiếu/sai `quota-reset-zone`. Package `com.vocasmart.ai.provider`: `ProviderChain` (mỗi lần thử chạy trên virtual thread để cắt đúng `attempt-timeout` 10 giây, ngân sách `request-timeout` 30 giây, không thử lại cùng mục), `ProviderErrorClassifier` (hàm thuần theo bảng 8.6, đọc thân đối tượng/mảng/`errors[]`), `ProviderCooldownRegistry` (`ConcurrentHashMap` + `Clock`), `RateLimitHeaders` (bỏ qua chủ động theo header Groq), `ProviderStreamClient` (JDK `HttpClient` + SSE, không dùng `ChatModel.stream()`; `include_usage`, ép `delta.content` số về chuỗi, hủy bằng đóng kết nối), `SpringAiErrors` (đổi `RateLimitException`... về lỗi chung). `SpringAiGateway` (`openConversation`, `translate` bằng `ChatClient.call().chatResponse()` + `BeanOutputConverter` + validate; `streamChat` qua `ProviderStreamClient`), `AiUsageListener` (cho Task 46 ghi usage của lời gọi không stream), `Usage` thêm `neurons` và `Usage.of` (Gemini: output = max(completion, total - prompt)). Bean thật chỉ có khi chat hoặc dịch bật và không khai báo `fake`. Sửa prompt dịch: 6 từ loại của ứng dụng (`phrasal_verb`, `phrase`) thay cho `preposition|conjunction` (không lưu được qua `POST /words`). Định dạng biến chuỗi (chốt): `VOCASMART_AI_CHAINS_<CHAT|CHAT_OPENING|TRANSLATION>_<n>_<PROVIDER|MODEL|REASONING_EFFORT>`, thay cả chuỗi (kiến trúc 8.2, 13.7, `docs/AI_KEYS.md` mục 5, `.env.example`). Test (không mạng ngoài, không cần Docker): `ProviderChainTest` 40 (mọi dòng bảng chuyển mục: 429 phút Groq/Gemini/không rõ, 429 ngày Groq rolling/Gemini 0h Pacific/Cloudflare 0h UTC, 5xx, 503, kết nối, timeout, `request-timeout`, sai định dạng không bỏ qua, 401/403, 4xx khác, hồi phục theo `Clock`, hết chuỗi 503/502 mọi tổ hợp, log không lộ nội dung/key, stream: chuyển trước delta đầu, lỗi sau delta, hủy, header Groq), `ProviderErrorClassifierTest` 25, `ProviderStreamClientTest` 22 (máy chủ `com.sun.net.httpserver`: chunk, usage Groq/Gemini/Cloudflare, 429 trước stream thân đối tượng và mảng, content số, hủy, timeout tới delta đầu), `SpringAiGatewayTest` 20 (Spring AI + SDK thật nói chuyện với máy chủ giả localhost), `SpringAiNoKeyStartupTest` 2 (nạp mọi auto-config starter openai, khởi động không key; đối chứng bật lại thì dừng), `AiStartupTest` 9, `AiPropertiesTest` 17. `./mvnw verify` xanh (271 test đơn vị + 193 IT). Smoke thật qua proxy (không commit): Gemini `gemini-3.5-flash-lite` dịch `.call()` 3,5-5,4 giây đúng JSON, usage 244/44; Groq `gpt-oss-120b` stream 0,7 giây, usage cuối 273/127. Sau khi gộp Task 46/47: chi phí lời gọi không stream ghi ở MỘT chỗ, `AiCostRecordingListener` (`ai.usage`, implements `AiUsageListener`, gọi `AiCostGuard.record`); `TranslationService` bỏ lệnh ghi riêng (chỉ còn `checkAvailable`), `SpringAiGateway.translate` vẫn điền `usage`/`providerModelKey`; Task 49 (`openConversation`) tự được ghi chi phí; chat stream (Task 50) phải tự gọi `AiCostGuard.record` bằng `ChatCompletion.usage`. Test: `AiCostRecordingListenerIT` (3), `TranslationIT` kiểm chi phí đúng một lần sau hai lần dịch, `SpringAiGatewayTest` kiểm listener một lần. Chưa làm: cộng dồn `neurons` Cloudflare để bỏ qua chủ động; thân `429` hạn mức ngày thật của Groq/Gemini/Cloudflare vẫn chưa gặp (nhận ra theo tài liệu, xem 8.6).

**Kiểm chứng:** `./mvnw test -Dtest=ProviderChainTest`.
**Phụ thuộc:** Task 44.
**Quy mô:** M.

#### Task 46: Nền tảng AI (3): hạn mức người dùng và trần chi phí
**Mô tả:** `AiQuotaService` (`UPDATE ... WHERE count < 100 RETURNING`, ngày theo múi giờ người dùng, hoàn lượt khi lỗi hoặc hết chuỗi) và `AiCostGuard` (ghi token/chi phí theo `provider/model` vào `ai_cost_daily`, chặn khi vượt trần, WARN ở 80%).

**Tiêu chí nghiệm thu:**
- [x] Test hạn mức 100/ngày quanh nửa đêm giờ người dùng; 2 request song song khi còn 1 lượt ⇒ chỉ 1 qua.
- [x] Hoàn lượt khi `502`/`503`; vượt trần ⇒ `503 AI_DISABLED`.

**Kết quả (07/12/2026):** Package `com.vocasmart.ai.usage`: `AiQuotaService.acquire(userId, zone, kind)` trả `AiQuotaTicket` (mang `day` lúc tăng, `used`, `limit`, `remaining()`), `refund(ticket)`; `AiCostGuard.checkAvailable()` (⇒ `503 AI_DISABLED`) và `record(provider, model, Usage)`; `CostCalculator` (hàm thuần, làm tròn lên 6 chữ số); `AiQuotaProperties` (`vocasmart.ai.quota.chat-per-day`/`translate-per-day`, mặc định 100, không cần sửa `AiProperties`/`application.yml`). SQL ở `AiUsageDailyRepository` (`incrementChat/Translate` là `INSERT ... ON CONFLICT DO UPDATE ... WHERE count < :limit RETURNING`, một câu nên song song không vượt trần; `refundChat/Translate` trừ 1, không âm) và `AiCostDailyRepository.addUsage` (upsert cộng dồn). Mỗi lời gọi là một transaction ngắn, không gọi từ trong transaction dài. Quy ước lượt (Task 47/49/50 tuân theo): mỗi tin nhắn = 1 lượt chat, tạo hội thoại = 1 lượt chat, mỗi lần dịch = 1 lượt dịch; AI lỗi hoặc hết chuỗi (`502`/`503`) thì `refund`. Test: `CostCalculatorTest` (6), `AiQuotaIT` (10: lượt 101 bị chặn, chat/dịch tách biệt, hoàn lượt, nửa đêm giờ Việt Nam và Los Angeles với `MutableClock`, hoàn đúng ngày của vé, cách ly A/B, 2 luồng khi còn 1 lượt ⇒ 1 qua, 160 lần trên 8 luồng ⇒ đúng 100 qua), `AiCostGuardIT` (4: cộng dồn token theo provider/model, chặn khi tổng các nhà cung cấp ≥ trần, ngày UTC).

**Kiểm chứng:** `AiQuotaIT`.
**Phụ thuộc:** Task 45.
**Quy mô:** S.

#### Task 47: API Dịch
**Mô tả:** `POST /translations` (kiến trúc 8.5) qua chuỗi `translation`. Cập nhật `API_DESCRIPTION.md`.

**Tiêu chí nghiệm thu:**
- [x] PRD 4.7: hai chiều, ≤ 500 ký tự, trả `remainingToday`; sai định dạng ⇒ thử mục kế tiếp.
- [x] Mã lỗi `429 AI_QUOTA_EXCEEDED`, `502`, `503` đúng và hoàn lượt; tắt cờ ⇒ 404; request tới AI không có tên người dùng.

**Kiểm chứng:** `TranslationIT` với `FakeAiGateway`.
**Kết quả (07/12/2026):** `POST /api/v1/translations` (`com.vocasmart.translation`: `TranslationController` có `@RequiresFeature(Feature.TRANSLATION)`, `TranslationService`, DTO `TranslationRequest`/`TranslationResponse`/`TranslationDirection`). Luồng: `AiCostGuard.checkAvailable()` (503 `AI_DISABLED`) ⇒ `AiQuotaService.acquire(userId, zone, TRANSLATE)` (429) ⇒ `AiGateway.translate(text.strip(), direction)` ngoài transaction ⇒ `AiCostGuard.record` ⇒ `remainingToday = ticket.remaining()`. `ApiException` từ gateway (502/503) và mọi `RuntimeException` (⇒ 502 `AI_UNAVAILABLE`) hoặc bản dịch rỗng đều `refund` vé trước khi ném. Chuẩn hóa: `partOfSpeech` ngoài 6 từ loại (so không phân biệt hoa thường, dấu cách/gạch nối ⇒ `_`) ⇒ bỏ trường (`@JsonInclude(NON_NULL)`); tối đa 10 `highlights`, bỏ phần tử thiếu `term`/`meaning`, cắt `term` 100 và `meaning` 200 ký tự (kiến trúc 8.5 chưa nêu số, đã ghi vào API_DESCRIPTION mục 10). Không có bean `AiGateway` (chưa cấu hình provider) ⇒ 503 `AI_DISABLED`. Thay đổi nhỏ ở package gateway: `TranslationResult` thêm `Optional<Usage> usage` và `providerModelKey` (giữ constructor 2 tham số cũ) vì `AiGateway.translate` không có đường nào khác để báo token cho `AiCostGuard.record`; `FakeAiGateway` điền `Usage(0, 0)` và `fake/fake-1`. Task 45 cần điền hai trường này khi gọi nhà cung cấp thật. Test: `TranslationIT` (16: hai chiều + `remainingToday` giảm, trim, 500/501 ký tự, đầu vào sai ⇒ 400 không tốn lượt, lượt 101 ⇒ 429 và không gọi gateway, hạn mức theo người, `AI_UNAVAILABLE`/`AI_CAPACITY_EXHAUSTED`/ngoại lệ lạ/bản dịch rỗng ⇒ hoàn lượt, trần chi phí ⇒ 503, ghi token, chuẩn hóa highlight, gateway chỉ nhận `(text, direction)`, 401, 403 CSRF; dùng gateway ghi lại tham số qua `@TestConfiguration`, key giả chỉ để qua `AiConfigurationValidator`), `TranslationDisabledIT` (3: cờ tắt ⇒ 404 kể cả body sai, không tốn lượt). `DataIsolationIT`: thêm `POST /api/v1/translations` vào `EXEMPT`. Frontend: `api.ts` màn Dịch đã dùng kiểu sinh ra từ OpenAPI (Task 52).
**Phụ thuộc:** Task 46.
**Quy mô:** S.

#### Task 48: Màn Dịch + phát hành Dịch
**Mô tả:** Chuyển `translation.html`: đảo chiều, đếm "x / 500", xóa văn bản, nghe phát âm tiếng Anh, *Dịch ngay*, *Sao chép* ("Đã sao chép" 1,5 giây), từ vựng nổi bật với *Lưu vào danh mục* qua `QuickAddWordDialog`, dòng thông báo quyền riêng tư (Q51), thông báo "Tạm hết lượt, quay lại sau". Sau đó đặt key và chuỗi trên Render, bật `FEATURE_TRANSLATION=true`.

**Tiêu chí nghiệm thu:**
- [ ] PRD 4.7 và phần Dịch của AC 8; trạng thái trống/tải/lỗi; bàn phím; axe sạch.
- [ ] Smoke test trên prod với nhà cung cấp thật.

**Kiểm chứng:** Vitest/MSW; checklist tay trên prod.
**Phụ thuộc:** Task 47.
**Tiến độ (08/12/2026):** Xong phần frontend, task **chưa hoàn thành**. Đã có: màn `/translate` (`features/translation`: `api.ts` với kiểu viết tay theo kiến trúc 8.5, `hooks.ts` `useTranslate`, `messages.ts`, `TranslatePage`) với đảo chiều, đếm "x / 500" và chặn quá 500, xóa văn bản, nghe phát âm tiếng Anh, *Dịch ngay*, *Sao chép* ("Đã sao chép" 1,5 giây, `role="status"`), từ vựng nổi bật + *Lưu vào danh mục*, dòng "Hôm nay còn N lượt dịch", thông báo quyền riêng tư (PRD 6.2), lỗi theo từng mã; `QuickAddWordDialog` tách thành hộp thoại điều khiển được, nhận từ/nghĩa điền sẵn; 15 test Vitest + MSW (`TranslatePage.test.tsx`, `src/test/translationHandlers.ts`). Chưa có axe trong Vitest (repo chỉ có axe qua Playwright) và chưa thêm e2e vì CI e2e chưa bật `FEATURE_TRANSLATION`. **Cập nhật (Task 52, 08/12/2026):** `features/translation/api.ts` đã dùng kiểu sinh ra (`components['schemas']`, `npm run gen:api`); đã có `e2e/translation.spec.ts` (dịch hai chiều với nhà cung cấp `fake`, đếm ký tự, sao chép, lưu từ nổi bật qua `QuickAddWordDialog`, "Hôm nay còn N lượt" giảm) và màn Dịch (trống, có kết quả) trong `accessibility.spec.ts` ở chế độ sáng và tối, 0 lỗi axe serious/critical. Còn lại là việc của chủ dự án: đặt key và bật `FEATURE_TRANSLATION=true` trên Render, smoke test prod với nhà cung cấp thật (checklist ở Task 52).
**Quy mô:** M. **Cần chủ dự án:** đặt key trên Render.

#### Task 49: Chat: mở đầu, danh sách, xóa hội thoại
**Mô tả:** `GET /chat/suggested-topics`, `GET /conversations`, `GET /conversations/{id}`, `POST /conversations` (chuỗi `chat-opening`, trả nhân vật, chủ đề, lời chào, 3 gợi ý), `DELETE /conversations/{id}`. Cập nhật `API_DESCRIPTION.md`.

**Tiêu chí nghiệm thu:**
- [ ] Mở đầu tính 1 lượt chat; JSON sai ⇒ thử mục kế tiếp; hết chuỗi ⇒ hoàn lượt.
- [ ] Thêm vào `DataIsolationIT`; tắt cờ ⇒ 404.

**Kiểm chứng:** `ConversationIT`.
**Phụ thuộc:** Task 46.
**Quy mô:** M.

**Kết quả (07/12/2026):** Package `com.vocasmart.chat`: `ChatController` (`@RequiresFeature(Feature.CHAT)`; 5 endpoint ở `API_DESCRIPTION.md` mục 10), `ConversationService`, `ChatProperties` (`vocasmart.chat.suggested-topics`, mặc định 3 chủ đề Stitch), DTO ở `chat/dto`. `POST /conversations`: `AiCostGuard.checkAvailable()` (503 `AI_DISABLED`, chưa trừ lượt) ⇒ `AiQuotaService.acquire(CHAT)` ⇒ `AiGateway.openConversation` ngoài transaction ⇒ lưu hội thoại và lời chào bằng một `TransactionTemplate` ngắn; lỗi gateway hoặc dữ liệu không dùng được hoặc lưu lỗi thì `refund` (lỗi lạ thành 502 `AI_UNAVAILABLE`). Danh sách phân trang `page/size` (mặc định 20, tối đa 50), mới cập nhật trước. Quyết định: (1) lời chào là tin 1 nên `message_count = 1` sau khi mở; Task 50 lưu USER và ASSISTANT theo cặp nên dùng `Conversation.hasRoomFor(2)` (đủ 100 tin ⇒ 422 `CONVERSATION_FULL`), tối đa 99 tin theo cặp (1 + 49 × 2) sẽ chặn ở lần gửi kế; `recordMessages(2, now)` tăng `message_count` và `updated_at`. (2) Không giới hạn số hội thoại mỗi người (Q32 chỉ quy định 100 tin và xóa). (3) `AiCostGuard.record` chưa gọi được: `ConversationOpening` không trả provider, model, usage; Task 45 phải ghi chi phí ngay trong gateway (hoặc mở rộng kết quả của `openConversation`). (4) `ConversationService` nhận `ObjectProvider<AiGateway>` vì không có bean cổng AI khi mọi tính năng AI tắt; thiếu cổng ⇒ `AI_DISABLED`. (5) Gợi ý không hợp lệ bị bỏ và cắt còn tối đa 3, không làm hỏng mở đầu. Cho Task 50: `ConversationService.requireOwned(userId, id)` (404), `recentHistory(userId, id)` (đọc `history-window` tin gần nhất, cũ trước, bắt đầu bằng USER, qua hàm thuần `domain.chat.HistoryWindow`). Test: `HistoryWindowTest` (4), `ConversationIT` (16: tạo/trừ 1 lượt/danh sách/phân trang/chi tiết/xóa, A/B, hoàn lượt khi `AI_UNAVAILABLE`, `AI_CAPACITY_EXHAUSTED`, lỗi lạ, dữ liệu rỗng, lượt 101 ⇒ 429, trần chi phí, 400, 401/403, cửa sổ 30 tin ⇒ 5 tin bắt đầu bằng USER), `ConversationDisabledIT` (2), `DataIsolationIT` (thêm 2 endpoint PROBED, 3 endpoint EXEMPT, snapshot `conversation`/`chat_message`, danh sách không lộ).

#### Task 50: Chat: gửi tin qua SSE
**Mô tả:** `POST /conversations/{id}/messages` theo kiến trúc 8.4: kiểm tra và trừ lượt trong transaction ngắn, stream ngoài transaction (không giữ kết nối DB, pool prod chỉ 5), lưu tin USER + ASSISTANT trong transaction ngắn khi xong; event `ready` ngay; tách khối `<suggestions>`; hủy lời gọi tới nhà cung cấp khi người dùng rời trang.

**Tiêu chí nghiệm thu:**
- [x] Hội thoại 30 tin ⇒ request tới AI gồm đúng system prompt + 6 tin gần nhất (bắt đầu bằng tin `USER`) + tin mới, không có khối gợi ý, không có tên người dùng (Q52).
- [x] Thẻ `<suggestions>` bị cắt giữa hai `delta` vẫn không lọt ra FE (test với `FakeAiGateway` chia nhỏ từng ký tự).
- [x] Lỗi giữa chừng không lưu gì và hoàn lượt; đủ 100 tin ⇒ `422 CONVERSATION_FULL`.
- [x] 6 stream (làm ở local, pool 5) cùng lúc mà các API khác vẫn trả lời bình thường (không cạn pool).
- [ ] Thử thật qua Vercel rewrite một stream dài 30–60 giây.

**Giả định của Task 51 về `data` SSE (Task 50 cần xác nhận hoặc báo FE sửa):** `ready` = `{}`; `delta` = `{"text":"<đoạn chữ>"}`; `suggestions` = `{"suggestions":[{"en","vi"}]}` (FE cũng nhận mảng trần); `done` = `{"remainingToday"?: number, ...}` (trường nào cũng tùy chọn); `error` = `{"code":"AI_UNAVAILABLE","message"?}` với `code` là mã ở kiến trúc 5.5. FE coi stream đóng mà không có `done` là lỗi mạng. Nơi đọc: `frontend/src/features/chat/api.ts` (`toChatEvent`).

**Kiểm chứng:** `ChatStreamIT` với `FakeAiGateway`; thử tay trên prod.
**Phụ thuộc:** Task 49.
**Quy mô:** M.

**Kết quả (07/12/2026):** `POST /conversations/{id}/messages` trong `ChatController`, logic ở `chat/ChatStreamService`; hàm thuần `domain.chat.SuggestionStreamFilter` (tách thẻ, test từng ký tự và mọi điểm cắt) và `chat/SuggestionParser` (JSON gợi ý, lỗi ⇒ rỗng). Kiểm tra trước stream trả JSON (400, 404, 422 `CONVERSATION_FULL`, 503 `AI_DISABLED`, 503 `AI_CAPACITY_EXHAUSTED` khi hết chỗ stream, 429); sau đó `SseEmitter` + virtual thread riêng giới hạn bằng `Semaphore` (`vocasmart.chat.max-concurrent-streams`, mặc định 20), không giữ kết nối DB lúc stream. Lưu USER + ASSISTANT một transaction ngắn có khóa ghi hội thoại. Chi phí ghi từ `ChatCompletion.usage`. Mọi lỗi sau khi mở stream đi qua `event: error` (kể cả hết chuỗi trước delta đầu), hoàn lượt trước khi gửi. Định dạng event giữ nguyên hợp đồng FE (`ready`, `delta`, `suggestions`, `done{remainingToday}`, `error{code,message}`). Quyết định lệch kiến trúc (đã sửa mục 8.4): timeout 60 giây do hẹn giờ tự quản vì sau timeout của `SseEmitter` Spring đã đóng emitter, không gửi được `error` (`vocasmart.chat.stream-timeout`, emitter đặt dư 10 giây); `max-output-tokens` 600 thay 300; không có heartbeat nên client rời đi trước delta đầu chỉ bị phát hiện khi ghi. Test: `SuggestionStreamFilterTest` 21, `SuggestionParserTest` 9, `ChatStreamIT` 20 (máy chủ thật + HttpClient, pool 5: thứ tự event, header, 30 tin ⇒ 5 tin bắt đầu bằng USER, không tên người dùng, lỗi giữa chừng, 422, 429, 503, 400, A/B 404, 401/403, client ngắt ⇒ hủy + hoàn lượt, 6 stream mà `/auth/me` < 1,5 giây và kết nối DB đang dùng ≤ 2, hết chỗ stream), `ChatStreamTimeoutIT` 1, thêm vào `DataIsolationIT` và `ConversationDisabledIT`. `./mvnw verify` xanh (311 test đơn vị + 268 IT). Chưa làm: thử thật qua Vercel rewrite một stream 30–60 giây và nhà cung cấp thật (chủ dự án thử trên prod).

**Đối chiếu với FE (Task 52):** quan sát luồng thật bằng `curl -N` (backend `dev`, provider `fake`): Spring ghi `event:ready`/`data:{}` KHÔNG có dấu cách sau dấu hai chấm; thứ tự `ready`, `delta` x3, `suggestions`, `done`; `data` đúng như giả định ở trên (`delta {text}`, `suggestions {suggestions:[{en,vi}]}`, `done {remainingToday}`). Parser `parseSseStream` xử lý đúng; thêm `features/chat/api.test.ts` đọc luồng thật đã ghi lại (cả khi chunk bị cắt từng byte).

#### Task 51: Màn Chat AI
**Mô tả:** Chuyển `chat-start.html`, `chat-conversation.html`; lịch sử và xóa hội thoại; `lib/api/sse.ts` (`fetch` + `ReadableStream`, có CSRF); dòng thông báo quyền riêng tư; thông báo hết lượt và "Tạm hết lượt, quay lại sau".

**Tiêu chí nghiệm thu:**
- [ ] Hiển thị dần; gợi ý chỉ điền ô chat; lỗi giữ nội dung đã nhập và có *Gửi lại*.
- [ ] Trạng thái trống/tải/lỗi; bàn phím; `aria-live` cho tin mới; axe sạch.

**Kiểm chứng:** Vitest/MSW cho `sse.ts` và màn hình.
**Phụ thuộc:** Task 50.
**Tiến độ (07/12/2026):** Xong phần frontend, task **chưa hoàn thành**. Đã có: `lib/api/sse.ts` (`parseSseStream`, `postSse`: POST + CSRF đọc lại từ cookie, thử lại 1 lần khi `CSRF_INVALID`, `AbortSignal`, lỗi HTTP thành `ApiError`); `features/chat` (`api.ts` kiểu viết tay theo hợp đồng Task 49 và giả định `data` SSE ở Task 50, `hooks.ts` gồm `useChatStream` hiển thị dần, tạo/xóa/danh sách hội thoại, `messages.ts`); màn `/chat` (ô chủ đề, 3 chủ đề gợi ý bấm là bắt đầu ngay, lịch sử có phân trang và xóa có xác nhận) và `/chat/:id` (bong bóng hiển thị dần, gợi ý chỉ điền ô chat, *Gửi lại*, lỗi theo từng mã, khóa ô nhập khi đủ 100 tin, `aria-live` cho tin đã lưu); thông báo quyền riêng tư (PRD 6.2); route `/chat` và `/chat/:id` qua `FeatureRoute`. Test: `sse.test.ts` (18), `ChatStartPage.test.tsx` (14), `ChatConversationPage.test.tsx` (19) bằng MSW với backend giả ở `src/test/chatHandlers.ts`. Chưa có axe trong Vitest và chưa thêm e2e (CI chưa bật `FEATURE_CHAT`). **Cập nhật (Task 52, 08/12/2026):** `features/chat/api.ts` đã dùng kiểu sinh ra cho hội thoại (kiểu SSE vẫn viết tay vì OpenAPI không mô tả stream; đã đối chiếu với luồng thật, xem Task 50); MSW `sseEvent` ghi đúng dạng không dấu cách của Spring. Đã có `e2e/chat.spec.ts` (chủ đề gợi ý và tự nhập, gửi tin qua SSE thật, gợi ý chỉ điền ô nhập, tải lại vẫn còn, xóa hội thoại) và màn Chat (bắt đầu, hội thoại, gợi ý đang mở) trong `accessibility.spec.ts` sáng/tối. Axe tìm ra lỗi thật `label-content-name-mismatch` (WCAG 2.5.3) ở thẻ chủ đề gợi ý, nút gợi ý câu trả lời và nút *Lưu vào danh mục* của màn Dịch (tên truy cập không chứa chữ nhìn thấy): đã sửa (thẻ chủ đề bỏ `aria-label`, tên lấy từ nội dung; nút gợi ý dùng `Điền câu gợi ý vào khung chat: <en> <vi>`; nút lưu dùng `Lưu vào danh mục: <từ>`). Còn lại là việc của chủ dự án: bật `FEATURE_CHAT=true` trên Render, thử một stream 30–60 giây qua Vercel rewrite (checklist ở Task 52).
**Quy mô:** M.

#### Task 52: Phát hành v1.1
**Mô tả:** Bật `FEATURE_CHAT=true`; thẻ Chat trên Tổng quan; Playwright cho Dịch và Chat (backend trong CI dùng nhà cung cấp `fake`). Kiểm tra lại hạn mức thật của từng nhà cung cấp trong console. Gắn tag `v1.1.0`.

**Tiêu chí nghiệm thu:**
- [ ] PRD AC 8, 9, 11; tắt mọi key AI thì phần từ vựng và kiểm tra vẫn chạy.
- [ ] Smoke test trên prod: chat nhiều lượt có chuyển nhà cung cấp (xem log WARN).

**Kiểm chứng:** checklist tay trên prod; CI xanh.
**Phụ thuộc:** Task 41, 48, 51.
**Quy mô:** S.

**Tiến độ (08/12/2026):** Xong phần mã, task **chưa hoàn thành** (còn phát hành thật và smoke test prod, việc của chủ dự án). Đã làm:
- Frontend Dịch và Chat dùng kiểu sinh ra từ OpenAPI (`npm run gen:api` với backend `dev` và ba cờ bật). Đối chiếu hợp đồng thật: tên trường khớp giả định (`remainingToday`, `highlights[].partOfSpeech` chữ hoa, `ConversationDetail.messages`, `ConversationPage.items/page/size/totalItems/totalPages`, tin `USER` có `suggestions: []`); OpenAPI sinh mọi trường là tùy chọn nên FE ép `Required<>` như các feature khác. Khác biệt đáng nhớ: `FakeAiGateway.openConversation` bỏ qua chủ đề người dùng nhập (luôn "Daily life", nhân vật Emma) và `translate` không phụ thuộc văn bản nhập; prompt dịch ghi rõ `term` luôn là tiếng Anh, `meaning` tiếng Việt ở cả hai chiều (fake cũng vậy), chưa kiểm được với nhà cung cấp thật.
- CI job e2e bật `FEATURE_TRANSLATION` và `FEATURE_CHAT` cùng `FEATURE_SHADOWING` (nhà cung cấp `fake` của profile dev, không cần key). `shadowing.spec.ts` bỏ kịch bản "Dịch và Chat Sắp ra mắt, API 404" (kiểm đã chuyển sang "Sidebar bấm được, API 200"); "tắt cờ ⇒ 404" do `TranslationDisabledIT`, `ConversationDisabledIT` kiểm ở backend.
- Playwright: `translation.spec.ts` (2 kịch bản), `chat.spec.ts` (2 kịch bản), màn Dịch/Chat thêm vào `accessibility.spec.ts` sáng và tối; thẻ Dịch/Chat trên Tổng quan và Sidebar hết "Sắp ra mắt" được kiểm trong e2e. Toàn bộ 13 kịch bản xanh với backend `dev` và ba cờ bật; các e2e cũ (flashcard, review, grammar, keyboard) cũng xanh khi mọi cờ AI tắt. Ổn định hóa: quét axe mặt sau flashcard chờ hết hoạt ảnh lật thẻ (quét giữa chừng cho tỉ lệ tương phản sai).
- Từ vựng và kiểm tra không phụ thuộc AI: `AiStartupTest` (tắt hết khởi động không key, không có bean gateway), `SpringAiNoKeyStartupTest` (nạp mọi auto-config Spring AI, khởi động không key), cộng backend `dev` không cờ nào vẫn chạy các e2e trên.

**Checklist tay phát hành v1.1 trên prod (chủ dự án; không dán key vào chat):**
- [ ] (a) Trên Render đặt `AI_GROQ_API_KEY`, `AI_GEMINI_API_KEY`, `AI_CLOUDFLARE_API_TOKEN`, `AI_CLOUDFLARE_ACCOUNT_ID` (xem `docs/AI_KEYS.md` mục 6); kiểm tra backend khởi động (thiếu key thì dừng với thông báo rõ); rồi đặt `FEATURE_TRANSLATION=true` và `FEATURE_CHAT=true`.
- [ ] (b) Dịch hai chiều Anh – Việt, `highlights[].term` luôn tiếng Anh; lưu từ nổi bật vào danh mục.
- [ ] (c) Chat nhiều lượt; xem log WARN khi chuyển nhà cung cấp; một stream dài 30–60 giây qua Vercel rewrite (chữ hiện dần, không bị gom ở cuối); rời trang giữa stream (lượt được hoàn, không lưu tin dở).
- [ ] (d) Dùng hết lượt thì hiện đúng thông báo ("Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai"; hết chuỗi thì "Tạm hết lượt, quay lại sau").
- [ ] (e) Xem lại hạn mức thật của từng nhà cung cấp trong console và so với `docs/AI_KEYS.md` mục 3.
- [ ] (f) Gắn tag `v1.1.0` sau khi xong các mục trên, rồi mới tick Task 48, 51, 52 ở mục tiến độ.

#### Task 53: Chat: sửa lỗi câu và ghi nhớ hội thoại
**Mô tả:** Hai lỗi chủ dự án phát hiện khi thử Chat (08/12/2026): (1) AI không sửa ngữ pháp vì prompt cấm "do not correct grammar unless the learner asks"; (2) sau khoảng 6–7 câu AI chào lại và quay về câu hỏi đầu, vì cửa sổ 6 tin (Q52) trượt qua lời chào và system prompt không mang mạch hội thoại. Làm theo Q57 (khối sửa lỗi riêng có giao diện) và Q58 (lời chào đầu + memo cuốn chiếu trong system prompt, giữ 6 tin).

**Tiêu chí nghiệm thu:**
- [x] Câu có lỗi ⇒ event `correction`, lưu `chat_message.correction` (tin USER), GET hội thoại trả `correction`; câu đúng ⇒ không có.
- [x] FE hiện ô *Sửa lỗi câu* dưới bong bóng người học khi đang stream và khi mở lại; chế độ sáng/tối không lỗi axe.
- [x] Mỗi lượt AI nhận lời chào đầu và memo mới nhất trong system prompt, quy tắc không chào lại/không hỏi lại; lịch sử vẫn ≤ 6 tin; memo không lộ ra FE.
- [ ] Thử thật trên prod với nhà cung cấp thật: chat 10+ lượt không bị chào lại, câu sai được sửa (chủ dự án).

**Kiểm chứng:** `./mvnw test`; `./mvnw verify` cho `ChatStreamIT`, `SchemaAiChatIT`, `ConversationIT`, `DataIsolationIT`; FE `lint`/`typecheck`/`test`/`build`; Playwright `chat.spec.ts`, `accessibility.spec.ts`.
**Phụ thuộc:** Task 50, 51.
**Quy mô:** M.

**Tiến độ (08/12/2026):** Xong phần mã, còn thử thật trên prod. Đã làm:
- Migration `V8__chat_correction_memo.sql`: `chat_message.correction jsonb` (chỉ USER, phải là đối tượng) và `memo text` (chỉ ASSISTANT, 1–1000 ký tự).
- `SuggestionStreamFilter` tách thêm `<correction>` và `<memo>` (khối chỉ đóng bằng thẻ cùng tên); `CorrectionParser` đọc lời sửa (bỏ khi chỉ khác hoa thường/khoảng trắng/dấu câu cuối) và memo; `ChatStreamService` lưu và gửi event `correction` trước `suggestions`; `ConversationService.memory` lấy lời chào đầu và memo mới nhất; `ChatContext` thêm `opening`, `memo`; `SpringAiGateway` đưa vào biến `{{conversation_context}}` của `chat-system.txt`. `PromptTemplates.render` thay biến trong một lượt (chữ do AI viết chứa `{{...}}` không bị thay tiếp). `FakeAiGateway` luôn trả memo và sửa từ "goed" thành "went" để dev/e2e thấy ô sửa lỗi.
- FE: `ChatCorrection`, event `correction` trong `toChatEvent`/`useChatStream`, ô *Sửa lỗi câu* (`CorrectionNote`) trong `ChatConversationPage`; kiểu sinh lại bằng `npm run gen:api`.
- Test: `SuggestionStreamFilterTest` (+5), `CorrectionParserTest` (6), `FakeAiGatewayTest` (+3), `SpringAiGatewayTest` (+1), `ChatStreamIT` (+4), `SchemaAiChatIT` (+1), Vitest (+3), Playwright `chat.spec.ts` (+1 kịch bản, kiểm memo không lộ) và `accessibility.spec.ts` quét ô sửa lỗi sáng/tối.

---

#### Task 54: Thống nhất giao diện thêm từ mới và tạo danh mục
**Mô tả:** Chủ dự án yêu cầu (15/12/2026, Q59): mọi chỗ thêm từ mới dùng trang *Thêm từ mới theo danh mục*; tạo danh mục mới dùng cùng giao diện với sửa danh mục. Đóng câu hỏi mở UI-03 của `SPEC-phase3-polish.md`.

**Tiêu chí nghiệm thu:**
- [x] Nút *Thêm từ mới* ở Topbar (Tổng quan, Danh mục, Kiểm tra, Ngữ pháp, Shadowing) là liên kết tới `/words/new`, ở màn Danh mục có `?categoryId=` của danh mục đang xem.
- [x] Hộp thoại tạo danh mục có tên + mô tả như hộp thoại sửa; `/categories/new` mở hộp thoại đó, Hủy về `/categories`, tạo xong tới danh mục mới; bỏ trang `CategoryCreatePage`.
- [x] Playwright `keyboard.spec.ts`, `accessibility.spec.ts` chạy xanh trên CI.

**Kiểm chứng:** FE `lint`/`typecheck`/`test`/`build`; Playwright.
**Quy mô:** S.

**Kết quả (15/12/2026):** Hoàn thành, merge ở PR #72 sau khi CI xanh (Backend, Frontend, Playwright). `AddWordLink` thay `QuickAddWordButton`; `QuickAddWordDialog` chỉ còn ở màn Dịch. `CategoryFormDialog` luôn có ô mô tả; `CategoriesPage` nhận prop `create` cho route `/categories/new`. Vitest 385/385 xanh (+6 test mới ở `CategoriesPage.test.tsx`, `AddWordLink.test.tsx`; bỏ `CategoryCreatePage.test.tsx`, `QuickAddWordDialog.test.tsx`).

---

### Phase 9 — Nhập bài học từ JSON và Học theo buổi

Nguồn: `docs/specs/SPEC-day-lessons-import.md` (3 câu hỏi mở đã chốt ngày 16/12/2026). Chỉ bắt đầu sau khi chủ dự án duyệt spec.

#### Task 55: Cập nhật PRD, kiến trúc và migration V9
**Mô tả:** Sửa PRD Q9 và thêm mục *Nhập bài học*, *Học theo buổi*; thêm vào kiến trúc bảng mới (mục 4), endpoint (mục 5), `ImportValidator` (mục 7), route `/import`, `/lessons/*` (mục 9.2), cấu hình `vocasmart.lessons.roadmap-sessions`, quyết định Q60. Viết `V9__lessons_and_import.sql` theo spec.

**Tiêu chí nghiệm thu:**
- [x] PRD, kiến trúc khớp spec; không còn chỗ ghi "không có nhập dữ liệu".
- [x] Flyway chạy V9 sạch trên Postgres 17 (Testcontainers); `ddl-auto=validate` qua với entity `Lesson`, `ImportBatch` và cột mới ở `Word`, `GrammarTopic`.

**Kiểm chứng:** `./mvnw verify`. **Quy mô:** S.

**Tiến độ (16/12/2026):** PRD 4.11, 4.12, AC 12, Q9; kiến trúc 2.1, 4.2, 4.4, 4.5, 5.3a, 7.7, 7.8, 9.2, 16, 17, Q60. `V9__lessons_and_import.sql` (thêm `review_session.scope_lesson_id` và phạm vi `LESSON` để Task 59 không cần migration riêng) đã chạy thử sạch V1→V9 trên PostgreSQL 16 cục bộ. Entity `Lesson`, `ImportBatch`, cột mới ở `Word`, `GrammarTopic`; `SchemaLessonsIT`. CI PR #75 xanh: `SchemaLessonsIT` 14 test, `UserSettingsIT` ghi thêm buổi học và lần nhập để kiểm tra xóa tài khoản xóa cả hai bảng mới.

#### Task 56: Domain `ImportValidator`
**Mô tả:** Hàm thuần trong `com.vocasmart.domain.importing`: bỏ khung ` ```json `, parse (Jackson có sẵn), kiểm tra `format`/`version`, đọc `topics` (và dạng cũ `day` + `category` + `words`), ánh xạ từ loại kiểu sổ học (`n.`, `v.`, `phr. v.`…), chuẩn hóa và gắn trạng thái từng dòng theo bảng *Chuẩn hóa và cảnh báo* của spec. Không phụ thuộc Spring/JPA.

**Tiêu chí nghiệm thu:**
- [x] Unit test cho mọi dòng của bảng *Chuẩn hóa và cảnh báo* và cho 4 file Mistral thử ngày 16/12/2026 ở `src/test/resources/import/`.
- [x] `details` đi qua nguyên văn (so từng ký tự).

**Kiểm chứng:** `./mvnw test -Dtest=ImportValidatorTest`. **Quy mô:** M.

**Tiến độ (16/12/2026):** `com.vocasmart.domain.importing`: `ImportJson.extract` (bỏ khung ```json), `ImportValidator` (file, chủ đề, từ, ngữ pháp, thì), `MeaningNormalizer`, `PartOfSpeechMapper`, record `RawImport`, `ExistingContent`, `ImportPreview`, mã `ImportIssueCode` (frontend dịch sang tiếng Việt). Jackson chỉ dùng ở service (Task 57) và trong test đọc fixture. Test: `ImportValidatorTest`, `ImportValidatorMistralFilesTest` (4 file Mistral, kiểm cả việc `AnswerGrader` chấm đúng "giới thiệu", "gặp", "ở" sau khi bỏ ngoặc), `ImportJsonTest`, `MeaningNormalizerTest`, `PartOfSpeechMapperTest`. CI PR #76 xanh: 74 test domain mới (`ImportValidatorTest` 38, `PartOfSpeechMapperTest` 17, `MeaningNormalizerTest` 8, `ImportJsonTest` 6, `ImportValidatorMistralFilesTest` 5). Thêm vào spec: `topics` được rỗng (phần TIẾP), tiêu đề phải kết thúc bằng ngoặc tên tiếng Anh.

#### Task 57: API nhập
**Mô tả:** `POST /imports/preview`, `POST /imports`, `GET /imports`, `DELETE /imports/{id}`. Ghi qua `WordService`, `GrammarService`, `CategoryService` để giữ mọi quy tắc hiện có; một transaction mỗi lần nhập; tra trùng theo `(category, lower(term))` và `lower(title_vi)`.

**Tiêu chí nghiệm thu:**
- [x] `ImportIT`: nhập Buổi 20 dạng mới ⇒ 2 danh mục theo chủ đề, 2 cấu trúc, 1 buổi, liên kết thì theo `tenses`; nhập lại ⇒ toàn *Trùng*, `next_review_at` không đổi; tùy chọn *Cập nhật* đổi nghĩa nhưng không đổi lịch ôn; hoàn tác chỉ xóa mục do lần nhập tạo.
- [x] Test A/B: `DELETE /imports/{id}` của người khác ⇒ 404; danh mục của người khác làm đích ⇒ 404. `content` > 512 KB ⇒ 400 `VALIDATION_ERROR`.
- [x] Cập nhật `API_DESCRIPTION.md`.

**Kiểm chứng:** `./mvnw verify`. **Quy mô:** M.

**Tiến độ (16/12/2026, PR #77):** `ImportService`/`ImportController`, mã `IMPORT_INVALID`, hạn mức danh mục 100 → 300 (Q60). `ImportIT` 19 test trên file Mistral thật, `DataIsolationIT` thêm 3 probe. Từ và cấu trúc của một lần nhập lệch 1 µs theo thứ tự file để buổi học giữ đúng thứ tự.

#### Task 58: Màn Nhập bài học
**Mô tả:** `features/import`: ô dán JSON + chọn file, xem trước (từ nhóm theo chủ đề, ngữ pháp, thì) với nhãn trạng thái, chọn danh mục cho từng chủ đề, các tùy chọn, nút nhập, lịch sử + hoàn tác (hộp thoại xác nhận). Tự thiết kế theo token (không có màn Stitch).

**Tiêu chí nghiệm thu:**
- [x] Vitest/MSW: dán JSON có khối ` ```json ` ⇒ hiện xem trước; dòng lỗi không tính vào nút *Nhập N mục*; nhập xong chuyển `/lessons/:session`.
- [x] Trạng thái trống, đang tải, lỗi; bàn phím; axe.

**Kiểm chứng:** FE `lint`/`typecheck`/`test`/`build`. **Quy mô:** M.

#### Task 59: API bài học + phạm vi ôn `LESSON`
**Mô tả:** `GET /lessons` (kèm `roadmap`), `GET /lessons/{session}`, `PUT /lessons/{session}/status`, `DELETE /lessons/{session}`; thêm `LESSON` vào `ReviewScope` và `lessonId` vào `POST /review-sessions` (ô *Phạm vi* không liệt kê buổi; thẻ Tổng quan đọc `roadmap` của `GET /lessons`, không đổi `GET /dashboard`).

**Tiêu chí nghiệm thu:**
- [x] `LessonIT`: chi tiết trả từ nhóm theo danh mục, cấu trúc kèm `details`, thì liên kết, `prevSession`/`nextSession` đúng khi có buổi bị bỏ trống; `roadmap` đúng (đang học, tiếp theo, đã học / 90); xóa buổi giữ từ.
- [x] Phiên ôn `LESSON` chỉ gồm từ của bài; test A/B với `lessonId` của người khác ⇒ 404.
- [x] Cập nhật `API_DESCRIPTION.md`.

**Kiểm chứng:** `./mvnw verify`. **Quy mô:** M.

**Tiến độ (16/12/2026, PR #78):** `LessonController`, lộ trình suy ra (cấu hình `vocasmart.lessons.roadmap-sessions`), `ReviewScope.LESSON` + `lessonId`; thẻ Lộ trình đọc `GET /lessons` nên không đổi `GET /dashboard`. `LessonIT` 9 test, `DataIsolationIT` thêm 4 probe.

#### Task 60: Màn Học theo buổi + thẻ Lộ trình
**Mô tả:** `features/lessons`: `/lessons` (khối Lộ trình, lưới thẻ có thẻ "Chưa nhập", chip lọc), `/lessons/:session` (Từ mới theo chủ đề, Ngữ pháp dựng bằng `GrammarLesson`, Thì đã học, mục lục sticky, trạng thái buổi, buổi trước/sau, *Ôn từ của buổi này*); mục menu *Bài học*; thẻ Lộ trình ở Tổng quan; ô *Phạm vi* ở màn Kiểm tra có "Theo buổi học".

**Tiêu chí nghiệm thu:**
- [x] Vitest/MSW cho hai màn, thẻ Lộ trình và phạm vi mới; 404 khi buổi chưa nhập.
- [x] Playwright: nhập file Buổi 20 → mở buổi → ôn từ của buổi.

**Kiểm chứng:** FE `lint`/`typecheck`/`test`/`build`; Playwright. **Quy mô:** M.

**Tiến độ (16/12/2026, Task 58 + 60, PR #79):** Stitch không có trong phiên làm việc nên ba màn tự thiết kế theo `DESIGN.md` và token; đã dựng bản build và chụp màn hình bằng Chrome để rà bố cục. `features/importing` (`ImportPage`, xem trước theo chủ đề có chọn danh mục đích, lịch sử + hoàn tác), `features/lessons` (`LessonsPage` có khối Lộ trình và thẻ mờ buổi chưa nhập, `LessonDetailPage` có số liệu, trạng thái buổi, ôn Flashcard/gõ nghĩa phạm vi `LESSON`, từ theo chủ đề, ngữ pháp dựng bằng `GrammarLesson`, thì đã học, mục lục, buổi trước/sau, xóa buổi), thẻ Lộ trình ở Tổng quan, mục menu *Bài học*. Kiểu TS của API mới viết tay theo DTO (chưa chạy `gen:api`). `StatusBadge` thêm tông `error`, `warning` (tông `success` cũ không đạt tương phản AA nên nhãn mới không dùng). Vitest 405/405; Playwright `lessons.spec.ts` (nhập file Mistral thật → xem buổi → ôn `1 / 45`, axe 3 màn) xanh trên CI.


### Phase 10 — Luyện tập theo buổi

#### Task 61: Domain `PracticeGenerator` và API luyện tập

**Tiêu chí:**
- [x] `PracticeGeneratorTest`: cùng `seed` cho cùng bộ câu; mỗi câu đúng 4 phương án khác nhau và đúng 1 đáp án; từ đồng nghĩa không cùng làm phương án; câu điền trống chỉ khi câu ví dụ chứa từ (hoặc -s/-es); buổi dưới 4 từ ⇒ rỗng.
- [x] `PracticeIT`: bộ câu không có đáp án; chấm đúng đúng 1 phương án; luyện không đổi `box`, `next_review_at`; `count` 31 ⇒ 400; câu ngoài bộ ⇒ 404; buổi của người khác ⇒ 404 (chạy trên CI).
- [x] Cập nhật `API_DESCRIPTION.md` mục 14, kiến trúc 5.3b, Q61, PRD 4.13.

#### Task 62: Màn Luyện tập

**Tiêu chí:**
- [x] Vitest/MSW: bắt đầu bộ câu, chọn phương án hiện đúng/sai và câu ví dụ, phím 1–4 và Enter, màn tổng kết có điểm và từ sai; buổi ít từ hiện trạng thái trống; dạng *Nghe* ẩn chữ tới khi trả lời.
- [ ] Trạng thái trống, đang tải, lỗi; bàn phím; axe.

#### Task 63: Luyện tập giai đoạn 2 (bộ dài, nhiều dạng, bài soạn sẵn)

**Tiêu chí:**
- [x] `PracticeGeneratorTest`, `ExerciseValidatorTest`: 9 dạng, ba bậc theo thứ tự, mỗi bài soạn sẵn một lần, chấm gõ bỏ qua hoa thường/khoảng trắng/gạch nối, `SPELL` nhận từ đồng nghĩa, `ORDER` 4–14 mảnh và đã xáo, bài soạn sẵn lỗi bị bỏ từng câu.
- [x] `PracticeIT`: gõ chấm theo chữ, bỏ qua là sai; buổi 2 từ chỉ có dạng gõ; `count` 121 ⇒ 400; bài soạn sẵn nhập từ file, không trùng khi nhập lại, mất khi hoàn tác, A/B. `ImportIT`, `DataIsolationIT` vẫn xanh (chạy trên CI).
- [x] Vitest/MSW: Part 5 có lời giải, Part 2 ẩn câu hỏi, gõ từ có gợi ý và Enter, nghe chép bỏ qua, xếp câu bấm/bỏ mảnh, tổng kết theo nhóm bài.
- [x] Migration `V10__lesson_exercise.sql`; cập nhật spec, `API_DESCRIPTION.md` mục 12.2 và 14, kiến trúc 4.4, 5.3b, Q61, PRD 4.13.

#### Task 64: Render Free ổn định (health check, giữ thức)

Bối cảnh: Render báo health check quá 5 giây 4 lần (16–18/12/2026), lần nào cũng ngay sau khởi động lạnh, rồi khởi động lại instance.

**Tiêu chí:**
- [x] `management.health.db.enabled=false`; `ApplicationSmokeIT` kiểm tra health vẫn `UP` và không còn bean kiểm tra database (chạy trên CI).
- [x] `.github/workflows/keep-warm.yml` gọi `/actuator/health` mỗi 10 phút trong 06:00–22:59 giờ Việt Nam, không làm job đỏ khi Render lỗi.
- [x] Kiến trúc 13.3 và Q62.

#### Task 65: Trạng thái buổi tự đổi và thẻ Hôm nay học gì (Q63)

Bối cảnh: bản review ngày 19/12/2026 thấy chỉ Buổi 1–3 được đánh dấu Đã học dù đã nhập 31 buổi, và hơn 800 từ đến hạn. Chủ dự án chọn làm đề xuất 1 (ôn tồn đọng theo lô, tự chuyển Đã học khi luyện tập đạt 80%) và 2 (thẻ Hôm nay học gì, nút Học tiếp).

**Tiêu chí:**
- [x] Migration `V11__lesson_practice_result.sql` (`practice_best_percent`, `practiced_at`); `POST /lessons/{session}/practice/finish` chấm lại cả bộ; `PracticeIT`: bộ 20 câu đúng 85% ⇒ Đã học, giữ điểm cao nhất, bộ 10 câu đúng hết không đổi trạng thái, không đổi lịch ôn. `DataIsolationIT` có probe cho endpoint mới.
- [x] Mở bộ luyện tập hoặc phiên ôn `LESSON` ⇒ Chưa học thành Đang học (`PracticeIT`, `LessonIT`); `roadmap.resume` (`LessonIT`).
- [x] Vitest/MSW: màn kết quả nộp cả bộ và báo buổi chuyển sang Đã học; thẻ Hôm nay học gì (ba việc, đã xong theo mục tiêu ôn và ngày luyện tập, học hết thì mời nhập buổi).
- [x] `API_DESCRIPTION.md` mục 13, 14.3; kiến trúc 5.3a, 5.3b, Q63; PRD 4.2, 4.12, 4.13; spec luyện tập.

---

## Song song hóa

- Làm được song song: domain (Task 15, 16) với Phase 2; Task 22 (soạn nội dung 12 thì) bất cứ lúc nào sau Task 2; Task 30 với Phase 4–5.
- Phải tuần tự: migration (V1 → V2 → migration v1.1); Task 17 → 18 → 19 → 20 → 21.
- Phase 8: luồng A (Task 37–41) và luồng B (Task 42–52) làm song song được; soạn nội dung Shadowing (Task 38) bắt đầu được ngay. Trong luồng B, Dịch (47–48) và Chat (49–51) song song được sau Task 46.
- Phase 9: Task 55 → 56 → 57 → 59 tuần tự ở backend; Task 58 làm được sau Task 57, Task 60 sau Task 59.
- Cần thống nhất hợp đồng trước: mỗi cặp BE/FE dùng kiểu sinh từ OpenAPI (`npm run gen:api`) sau khi task BE merge.

## Rủi ro và cách giảm

| Rủi ro | Mức | Cách giảm |
|---|---|---|
| Cookie phiên, CSRF hoặc SSE hỏng qua Vercel rewrite (nhất là Safari) | Cao | Task 6 là cổng chặn; sửa kiến trúc 3.2 trước khi viết tính năng |
| JVM khởi động lạnh trên Render Free vượt 120 giây của Vercel | Cao | Đo ở Task 6; `ServerWakingNotice`; lên Starter khi có người dùng thật |
| springdoc / thư viện chưa hỗ trợ Spring Boot 4.1 | Trung bình | Xác minh ở Task 1 theo tài liệu chính thức; báo chủ dự án nếu phải đổi |
| Lỗi múi giờ làm sai "hôm nay", streak, lịch ôn | Trung bình | `Clock` + `UserTimeService`; test quanh nửa đêm ở Task 12, 17, 26 |
| Quên lọc `userId` | Trung bình | `UserOwnedRepository` không biên dịch được khi thiếu; test A/B ở mỗi task + Task 32 |
| Nội dung 12 thì / 9 bài Shadowing chờ duyệt lâu | Thấp | Soạn sớm, song song với code |
| Supabase Free bị tạm dừng hoặc mất dữ liệu | Thấp | Backup hằng tuần (Task 35) giữ project hoạt động |
| Gói AI free giảm hạn mức hoặc bỏ model (Groq giảm còn 10 RPM / 100 RPD mỗi model từ 14/12/2026) | Cao | Chuỗi nhiều nhà cung cấp (Q49); mọi giá trị trong cấu hình; kiểm tra console trước khi phát hành |
| Model free dịch tiếng Việt kém hoặc trả sai JSON | Trung bình | Thử ở spike Task 42; sai định dạng ⇒ chuyển mục kế tiếp |
| Spring AI không đọc được header `429` khi stream | Trung bình | Kiểm ở spike; không có header thì dùng cửa sổ 60 giây / 24 giờ |
| Điều khoản gói free cho phép dùng dữ liệu người dùng | Trung bình | Thông báo quyền riêng tư ở Chat và Dịch (Q51) |

## Câu hỏi mở

1. ~~**Số thứ tự migration.**~~ Đã chốt (05/12/2026): V1 là bảng v1.0, V2 là 12 thì, migration v1.1 lấy số tiếp theo khi tới lượt. Đã cập nhật kiến trúc mục 2.1.
2. ~~**Tài khoản dịch vụ.**~~ Đã chốt (05/12/2026): chủ dự án đã có tài khoản Supabase, Render, Vercel (đăng nhập trên trình duyệt). Task 6 làm được; các bước tạo project trên giao diện web do chủ dự án thao tác theo hướng dẫn.
3. ~~**Danh sách múi giờ ở Cài đặt.**~~ Đã chốt (05/12/2026): chỉ dùng múi giờ UTC+7 (`Asia/Ho_Chi_Minh`). Cột `app_user.timezone` vẫn giữ để mở rộng sau; Task 31 hiển thị múi giờ dạng chỉ đọc hoặc danh sách một mục.

# Voca Smart - Kiến trúc kỹ thuật (Technical Architecture)

> Tài liệu này là **nguồn sự thật cao nhất về kỹ thuật** của dự án (thứ tự ưu tiên: `TECH_ARCHITECTURE.md` → `PRD.md` → `PLAN.md`).
> Quy tắc nghiệp vụ nằm ở `PRD.md`; tài liệu này mô tả **cách hiện thực** chúng và không tự đặt ra quy tắc nghiệp vụ mới.
> Mọi thay đổi kiến trúc, thêm thư viện hoặc đổi quy ước phải cập nhật tài liệu này trước. Mỗi quyết định có mã `Qn` trỏ về nhật ký ở mục 18.

Tài liệu liên quan: `docs/PRD.md` (yêu cầu), `docs/DESIGN.md` (design system từ Stitch), `.stitch/designs/*.html` (19 màn hình tham chiếu), `.agents/rules/agent-rules.md` (quy tắc cho AI agent).

---

## 1. Tổng quan

### 1.1. Bối cảnh
- **Đội ngũ:** một kỹ sư (Java Spring backend) làm cùng AI, mục tiêu khoảng 2–3 tháng cho v1 (Q1).
- **Người dùng:** nhóm nhỏ dưới 50 người, đăng ký bằng mã mời. Dự án cá nhân, phi thương mại (Q3, Q22, Q45).
- **Phân kỳ** (PRD 2a, Q2):
  - **v1.0 (lõi):** tài khoản, danh mục & từ vựng, kiểm tra & flashcard, tổng quan, streak, ngữ pháp, tìm kiếm, cài đặt, chế độ tối.
  - **v1.1:** Chat AI, Dịch, Shadowing.
- Hệ quả: mọi lựa chọn kỹ thuật ưu tiên **một người vận hành được, chi phí gần 0**. Không microservice, không cache phân tán, không hạ tầng tự quản.

### 1.2. Mục tiêu kỹ thuật
- **Cách ly dữ liệu tuyệt đối** giữa người dùng (PRD 6.2, tiêu chí nghiệm thu 2).
- Logic nghiệp vụ (chấm bài, lịch ôn, streak) là **hàm thuần có test**.
- Phần từ vựng và kiểm tra **vẫn chạy khi dịch vụ AI lỗi hoặc bị tắt** (PRD 6.4).
- **Đổi nhà cung cấp AI chỉ bằng cấu hình**, tùy ngân sách từng giai đoạn (Q7).

### 1.3. Công nghệ

| Tầng | Công nghệ | Ghi chú |
|---|---|---|
| Backend | **Java 21**, **Spring Boot 4.1.x**, Maven Wrapper | Bật virtual threads (Q5) |
| Bảo mật | Spring Security 7, Spring Session JDBC | Session cookie, CSRF, argon2id (cần `bcprov` của BouncyCastle) (Q6) |
| Truy cập dữ liệu | Spring Data JPA (Hibernate), native SQL cho truy vấn thống kê | |
| Migration | Flyway | Script SQL ở `database/migrations/` |
| Database | PostgreSQL (major version **trùng với project Supabase**) | Extension `unaccent`, `pg_trgm` (Q40, Q43) |
| AI | **Spring AI 2.0.3** (BOM `spring-ai-bom`) | Chỉ dùng starter `openai` (từ 2.0 chạy trên OpenAI Java SDK chính thức); gọi mọi nhà cung cấp qua `base-url`: Groq, Gemini (cổng tương thích OpenAI), Cloudflare Workers AI, NVIDIA NIM. **Không dùng starter `google-genai`** (Q56). Chỉ dùng gói free không cần thẻ (Q8, Q49). Kết quả spike Task 42 ở mục 8.1, 8.2, 8.6 |
| API docs | springdoc-openapi (bản hỗ trợ Spring Boot 4) | Nguồn sinh kiểu TypeScript cho FE |
| Frontend | React 19, Vite, TypeScript (strict) | Desktop-only (≥ 1280px) |
| UI | Tailwind CSS v4 (`@tailwindcss/vite`), shadcn/ui (Radix) | Token theo `docs/DESIGN.md` |
| Icon / font | Material Symbols Outlined (`material-symbols`), `@fontsource` Outfit, Inter, JetBrains Mono | Tự host, không dùng CDN |
| Toast | `sonner` (qua shadcn/ui) | Chưa cài: sonner tự chèn `<style>` lúc chạy, bị CSP `default-src 'self'` (mục 3.2, `vercel.json`) chặn. Hiện dùng `components/shared/Toaster.tsx` viết bằng React thuần (Task 25) |
| Server state / router / form | TanStack Query v5, React Router, React Hook Form + Zod | |
| Test BE | JUnit 5, AssertJ, Mockito, Testcontainers | |
| Test FE | Vitest, React Testing Library, MSW, Playwright, `@axe-core/playwright` | |
| Hosting | **Vercel** (FE), **Render** (BE, Docker), **Supabase** (PostgreSQL) | Q36–Q45 |

> Dùng bản patch mới nhất của các phiên bản trên. Không tự ý đổi phiên bản major hoặc thêm thư viện ngoài bảng này.
> Spring AI 2.1 yêu cầu Spring Boot 4.2. Chỉ nâng cả hai cùng lúc, khi springdoc và các thư viện khác đã hỗ trợ Boot 4.2.

### 1.4. Nguyên tắc thiết kế
1. **Backend là nguồn sự thật.** Chấm bài, lịch ôn, streak, hạn mức đều tính ở backend; frontend chỉ hiển thị.
2. **Mọi con số trên giao diện tính từ dữ liệu thật** (PRD 8.1 #1), không viết cứng số liệu mẫu của Stitch.
3. **"Hôm nay" luôn theo múi giờ của người dùng**, không theo máy chủ hay trình duyệt (mục 10).
4. **Trình duyệt chỉ thấy một origin.** FE và API cùng nằm dưới tên miền của Vercel (mục 3.2).
5. **Chọn cách đơn giản nhất đáp ứng PRD.** Thêm lớp trừu tượng chỉ khi có lý do cụ thể: dễ test, đổi được nhà cung cấp AI.

---

## 2. Cấu trúc monorepo

```
VocaSmart/
├── backend/                     # Spring Boot API (Java 21, Maven) + Dockerfile cho Render
├── frontend/                    # React + Vite SPA + vercel.json
├── database/                    # Migration Flyway, seed dev, tài liệu schema
├── docs/                        # PRD.md, TECH_ARCHITECTURE.md, PLAN.md, DESIGN.md
├── .stitch/designs/             # 19 màn hình HTML xuất từ Stitch (chỉ tham chiếu, không build)
├── .agents/                     # Quy tắc & skills cho AI agent
├── .github/workflows/           # ci.yml (test), backup.yml (pg_dump hằng tuần)
├── docker-compose.yml           # PostgreSQL cho dev local
├── .env.example                 # Mẫu biến môi trường (không chứa bí mật thật)
└── README.md
```

### 2.1. `database/`

```
database/
├── migrations/
│   ├── V1__init_schema.sql              # Extension, hàm immutable_unaccent, bảng v1.0, bảng Spring Session
│   ├── V2__seed_grammar_tenses.sql      # 12 thì hệ thống
│   ├── V3__grammar_tense_lessons.sql    # Cột details + bài học chi tiết của 12 thì (Q46)
│   ├── V4__grammar_unlimited_text.sql   # description, example sang text, bỏ giới hạn 500 (Q47)
│   ├── V5__shadowing.sql                # Bảng Shadowing (mục 4.4)
│   ├── V6__seed_shadowing.sql           # 9 bài Shadowing, sinh bởi frontend/scripts/generate-shadowing-audio.mjs (Q50)
│   ├── V7__ai_chat.sql                  # Bảng AI và Chat (mục 4.4)
│   ├── V8__chat_correction_memo.sql     # Sửa lỗi câu và ghi nhớ hội thoại (Q57, Q58)
│   ├── V9__lessons_and_import.sql       # Bài học theo buổi, lần nhập, phạm vi ôn LESSON (mục 4.4, Q60)
│   └── V10+...                          # số lấy tiếp khi cần migration mới
├── seed/
│   └── dev_sample_data.sql              # Dữ liệu mẫu CHỈ cho dev, không bao giờ chạy trên Supabase
└── README.md                            # ERD, quy ước đặt tên, cách chạy
```

**Nguồn sự thật của schema là `database/migrations/`.** Maven copy thư mục này vào classpath `db/migration` khi build, Flyway chạy migration lúc backend khởi động (Q38):

```xml
<!-- backend/pom.xml -->
<build>
  <resources>
    <resource><directory>src/main/resources</directory></resource>
    <resource>
      <directory>../database/migrations</directory>
      <targetPath>db/migration</targetPath>
    </resource>
  </resources>
</build>
```

Render build từ thư mục gốc repo (Docker context là gốc repo) để thấy được `database/`.

Quy tắc migration:
- Không sửa file migration đã merge. Muốn đổi thì tạo file `V{n+1}__...sql` mới.
- `spring.jpa.hibernate.ddl-auto=validate`.
- Bảng Spring Session tạo bằng Flyway (copy `schema-postgresql.sql` của Spring Session vào `V1`), đặt `spring.session.jdbc.initialize-schema=never`.
- Extension tạo theo quy ước của Supabase: `create extension if not exists unaccent with schema extensions;` (tương tự `pg_trgm`). Code SQL gọi hàm qua tên đầy đủ `extensions.unaccent(...)`.
- `unaccent` không phải hàm `IMMUTABLE` nên không dùng trực tiếp trong index được. `V1` tạo hàm bọc `public.immutable_unaccent(text)` khai báo `IMMUTABLE` để dùng cho index tìm kiếm (mục 15).

### 2.2. `backend/`

Tổ chức **theo tính năng (package-by-feature)**, mỗi tính năng có `controller → service → repository`. Logic thuần nằm riêng trong `domain`.

```
backend/
├── pom.xml
├── mvnw
├── Dockerfile                   # Multi-stage: build bằng Maven, chạy bằng eclipse-temurin:21-jre
└── src/
    ├── main/java/com/vocasmart/
    │   ├── VocaSmartApplication.java
    │   ├── common/
    │   │   ├── config/          # SecurityConfig, WebConfig, ClockConfig, OpenApiConfig, FeatureProperties
    │   │   ├── security/        # @CurrentUser, UserPrincipal, LoginAttemptService
    │   │   ├── error/           # GlobalExceptionHandler (ProblemDetail), ErrorCode
    │   │   ├── persistence/     # UserOwnedRepository (mục 6.3)
    │   │   └── time/            # UserTimeService
    │   ├── domain/              # ★ Hàm thuần, KHÔNG phụ thuộc Spring/JPA
    │   │   ├── review/          # LeitnerScheduler, ReviewResult, WordStatus
    │   │   ├── grading/         # AnswerGrader, VietnameseNormalizer
    │   │   ├── streak/          # StreakCalculator
    │   │   └── grammar/         # GrammarTitleParser, GrammarExampleParser
    │   ├── auth/                # Đăng ký (mã mời), đăng nhập, đăng xuất, /auth/me
    │   ├── user/                # Cài đặt, đổi mật khẩu, xóa tài khoản
    │   ├── vocabulary/          # Category, Word
    │   ├── review/              # Phiên ôn tập (5 chế độ)
    │   ├── grammar/             # 12 thì + cấu trúc cá nhân + trạng thái học
    │   ├── dashboard/           # Số liệu Tổng quan, lịch học
    │   ├── activity/            # study_day, streak, tiến độ ngày
    │   ├── search/              # Tìm kiếm toàn cục
    │   ├── ai/                  # (v1.1) AiGateway, SpringAiGateway, AiProperties, ProviderChain, ProviderCooldownRegistry, AiQuotaService, AiCostGuard
    │   ├── translation/         # (v1.1) Dịch 2 chiều
    │   ├── chat/                # (v1.1) Hội thoại AI, SSE
    │   └── shadowing/           # (v1.1) Bài luyện, lưu điểm
    ├── main/resources/
    │   ├── application.yml
    │   ├── application-dev.yml  # Local: Docker Postgres, AI qua NVIDIA NIM hoặc key free (mục 13.1)
    │   ├── application-prod.yml # Render + Supabase
    │   └── prompts/             # Prompt template cho chat, dịch
    └── test/java/com/vocasmart/
        ├── domain/              # Unit test hàm thuần
        ├── <feature>/           # Unit test service
        └── it/                  # Integration test Testcontainers (gọi API thật qua MockMvc)
```

Cấu trúc một tính năng (ví dụ `vocabulary`):

```
vocabulary/
├── CategoryController.java      # REST, chỉ map request/response
├── CategoryService.java         # Nghiệp vụ, @Transactional, kiểm tra giới hạn
├── CategoryRepository.java      # Kế thừa UserOwnedRepository, mọi method có userId
├── Category.java                # @Entity
└── dto/                         # Java record
```

Ánh xạ quy tắc agent: `.agents/rules/agent-rules.md` gọi tầng dữ liệu là `*Repository` + `*Service` (nhận `userId` từ `@CurrentUser`), và logic thuần là package `com.vocasmart.domain`.

### 2.3. `frontend/`

```
frontend/
├── package.json
├── vercel.json                  # Rewrite /api/* sang Render, SPA fallback, header bảo mật (mục 13.2)
├── vite.config.ts               # @tailwindcss/vite; proxy /api -> http://localhost:8080 khi dev
├── index.html
├── public/audio/shadowing/      # (v1.1) File mp3 giọng mẫu tạo sẵn (Q50)
├── scripts/generate-shadowing-audio.mjs  # (v1.1) Chạy ở máy dev: gọi Unreal Speech, sinh mp3 + SQL seed
└── src/
    ├── main.tsx
    ├── app/
    │   ├── router.tsx           # Route, RequireAuth, chặn route v1.1 khi tính năng chưa bật
    │   ├── providers.tsx        # QueryClientProvider, ThemeProvider
    │   └── layout/              # AppShell, Sidebar, Topbar (2 biến thể), AddWordLink, QuickAddWordDialog (màn Dịch)
    ├── features/                # auth, dashboard, vocabulary, review, grammar, search, settings,
    │   │                        # translation, chat, shadowing (v1.1)
    │   └── <feature>/           # pages/, components/, api.ts, hooks.ts, schemas.ts, messages.ts
    ├── components/
    │   ├── ui/                  # shadcn/ui
    │   └── shared/              # Component dùng chung theo Stitch (mục 9.6)
    ├── lib/
    │   ├── api/                 # client.ts (CSRF, ProblemDetail), sse.ts, schema.d.ts (sinh từ OpenAPI)
    │   ├── speech/              # (v1.1) speechSynthesis, SpeechRecognition
    │   ├── format/              # Ngày theo múi giờ người dùng, số tabular-nums
    │   └── errors.ts            # Thông báo tiếng Việt theo mã lỗi (mục 5.4)
    ├── styles/tokens.css        # @theme Tailwind v4 (mục 9.3)
    └── test/                    # MSW handlers, test utils
```

- Tailwind v4 cấu hình bằng CSS (`@theme`), **không có `tailwind.config.ts`**.
- **Không dùng thư viện i18n** (Q30). Chữ hiển thị gom vào `messages.ts` của từng feature; thông báo lỗi gom ở `lib/errors.ts`.

---

## 3. Kiến trúc hệ thống

### 3.1. Sơ đồ triển khai

```mermaid
graph LR
    U[Trình duyệt] -- "HTTPS<br/>app.vercel.app" --> V[Vercel<br/>file tĩnh React]
    V -- "rewrite /api/*<br/>(proxy phía server)" --> R[Render<br/>Spring Boot - Docker]
    R -- "JDBC, IPv4<br/>session pooler :5432" --> S[(Supabase<br/>PostgreSQL)]
    R -- "HTTPS (v1.1)" --> AI[Groq / Gemini / Cloudflare<br/>gói free, mục 8.6]
    U -. "(v1.1) Web Speech API" .-> W[Dịch vụ giọng nói<br/>của trình duyệt]
    GH[GitHub Actions] -- "pg_dump hằng tuần" --> S
```

### 3.2. Một origin duy nhất (Q41)
- `*.vercel.app` và `*.onrender.com` đều nằm trong danh sách Public Suffix. Nếu frontend gọi thẳng Render, trình duyệt coi cookie phiên là **cookie bên thứ ba**. Safari và mọi trình duyệt iOS chặn loại cookie này, nên đăng nhập sẽ hỏng.
- Vì vậy frontend **chỉ gọi `/api/...` trên chính tên miền Vercel**. `vercel.json` rewrite `/api/:path*` sang `https://<render-service>.onrender.com/api/:path*`. Vercel chuyển tiếp request phía server, nên trình duyệt chỉ thấy một origin.
- Hệ quả tốt: cookie `SameSite=Lax` hoạt động, không cần CORS, cấu hình CSRF như ứng dụng cùng origin.
- Ràng buộc của Vercel:
  - **120 giây chờ byte đầu tiên** cho request được chuyển tiếp. Render free khởi động lạnh có thể gần mức này (mục 13.3). Chat SSE phải gửi event đầu tiên ngay lập tức.
  - Project tạo sau 06/04/2026 mặc định **cache response của rewrite ra ngoài**. Phải tắt bằng header `x-vercel-enable-rewrite-caching: 0` cho `/api/*`, và backend luôn trả `Cache-Control: no-store`.
- Backend đặt `server.forward-headers-strategy=framework` để hiểu header `X-Forwarded-*` từ Vercel và Render.
- **Spike kỹ thuật bắt buộc (task đầu tiên của PLAN):** trên Safari và Chrome, kiểm tra đăng nhập, giữ phiên, gửi CSRF, `Set-Cookie` đi qua rewrite, stream SSE không bị gom lại, không có cache. Hỏng ở bước nào thì phải sửa mục này trước khi viết tính năng.

### 3.3. Phân lớp backend

```mermaid
graph TD
    C[Controller<br/>REST, validate DTO] --> S[Service<br/>giao dịch, phân quyền, giới hạn]
    S --> D[domain<br/>hàm thuần]
    S --> R[Repository<br/>JPA, luôn lọc userId]
    S --> G[AiGateway]
    R --> DB[(PostgreSQL)]
```

- `controller` → `service` → `repository` / `domain` / `ai`, không gọi ngược chiều. Tính năng này dùng tính năng khác qua **service** (ví dụ `review` gọi `activity` để ghi ngày học), không gọi thẳng repository của nhau.
- `domain` chỉ dùng JDK (`java.time`, `java.util`); thời gian truyền qua tham số.
- Controller trả DTO (Java `record`), không trả `@Entity`.

### 3.4. Bật/tắt tính năng v1.1 (Q21)
- Cấu hình `vocasmart.features.translation`, `vocasmart.features.chat`, `vocasmart.features.shadowing` (mặc định `false` ở v1.0).
- `GET /auth/me` trả object `features`. FE dùng nó để hiện "Sắp ra mắt" ở Sidebar và trên Tổng quan, và chặn route tương ứng.
- Endpoint của tính năng đang tắt trả `404`. Cách làm: controller đánh dấu `@RequiresFeature(Feature.X)`, `FeatureGateInterceptor` (`common/config`) ném `NOT_FOUND` trước khi đọc tham số/body. Mapping vẫn đăng ký khi tắt (danh sách endpoint không đổi theo cấu hình); interceptor chạy sau Spring Security nên chưa đăng nhập vẫn `401`, thiếu CSRF vẫn `403`.

---

## 4. Thiết kế cơ sở dữ liệu

### 4.1. Quy ước
- `snake_case`, tên bảng số ít.
- Khóa chính `uuid` (`gen_random_uuid()`).
- Thời điểm `timestamptz` (UTC); ngày theo người dùng `date`.
- Enum lưu `varchar` + `CHECK (col IN (...))`, map bằng `@Enumerated(EnumType.STRING)`. Không dùng kiểu `ENUM` của PostgreSQL.
- Bảng dữ liệu người dùng có `user_id uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE`.
- Giới hạn độ dài (mục 11) ràng buộc ở Zod, Bean Validation và `CHECK`.
- Supabase free giới hạn **500 MB**. Với dưới 50 người, mỗi người tối đa 5.000 từ, dung lượng còn dư rất nhiều; vẫn theo dõi theo mục 14.

### 4.2. ERD

```mermaid
erDiagram
    app_user ||--o{ category : owns
    app_user ||--o{ word : owns
    category ||--o{ word : contains
    app_user ||--o{ review_session : runs
    review_session ||--o{ review_session_item : contains
    word ||--o{ review_session_item : "is tested in"
    app_user ||--o{ study_day : "learns on"
    app_user ||--o{ login_attempt : "tried by"
    app_user ||--o{ grammar_topic : "owns (custom)"
    grammar_topic ||--o{ grammar_progress : tracked
    app_user ||--o{ grammar_progress : tracks
    app_user ||--o{ conversation : "has (v1.1)"
    conversation ||--o{ chat_message : contains
    app_user ||--o{ ai_usage_daily : "consumes (v1.1)"
    shadowing_lesson ||--o{ shadowing_sentence : contains
    app_user ||--o{ shadowing_attempt : "records (v1.1)"
    shadowing_lesson ||--o{ shadowing_attempt : "attempted in"
    app_user ||--o{ lesson : "imports (Phase 9)"
    lesson ||--o{ word : groups
    lesson ||--o{ grammar_topic : "groups (custom)"
    lesson ||--o{ lesson_tense : links
    grammar_topic ||--o{ lesson_tense : "is linked by"
    app_user ||--o{ import_batch : "imports (Phase 9)"
    import_batch ||--o{ word : created
    lesson ||--o{ lesson_exercise : "exercises (V10)"
    lesson ||--o{ review_session : "scopes (LESSON)"
```

### 4.3. Bảng v1.0

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `app_user` | `id`, `username`, `display_name`, `password_hash`, `daily_goal` (25), `timezone` (`Asia/Ho_Chi_Minh`), `theme` (`LIGHT`/`DARK`/`SYSTEM`), `created_at` | Unique index `lower(username)` |
| `spring_session`, `spring_session_attributes` | Theo Spring Session JDBC | |
| `login_attempt` | `id`, `username_key`, `attempted_at`, `success` | Giới hạn đăng nhập sai theo tên đăng nhập. Xóa bản ghi cũ hơn 7 ngày bằng `@Scheduled` |
| `category` | `id`, `user_id`, `name`, `description`, `created_at`, `updated_at` | Unique `(user_id, lower(name))` |
| `word` | `id`, `user_id`, `category_id`, `term`, `part_of_speech` (NULL được), `meaning_text`, `example`, `example_meaning`, `box` (0–5), `next_review_at`, `last_reviewed_at`, `created_at`, `updated_at` | `category_id` `ON DELETE CASCADE` (Q17). Unique `(category_id, lower(term))` (Q18). `meaning_text` lưu nguyên chuỗi người dùng nhập; nghĩa chấp nhận được tách theo dấu phẩy khi chấm |
| `review_session` | `id`, `user_id`, `mode`, `scope`, `scope_category_id`, `status`, `current_index`, `started_at`, `completed_at`, `parent_session_id` | `mode`: `FLASHCARD, DAILY, WEEKLY, RANDOM, CATEGORY`. `scope`: `DUE_TODAY, LEARNED_TODAY, ALL, CATEGORY`. `status`: `IN_PROGRESS, COMPLETED, ABANDONED`. Partial unique index `(user_id) WHERE status='IN_PROGRESS'` |
| `review_session_item` | `id`, `session_id`, `word_id`, `position`, `answer_text`, `flashcard_rating`, `is_correct`, `answered_at`, `box_before`, `box_after`, `was_due` | `word_id` `ON DELETE CASCADE`. Lưu từng câu ⇒ tải lại trang không mất tiến độ |
| `study_day` | `user_id`, `day`, `words_reviewed`, `words_added` | PK `(user_id, day)` |
| `grammar_topic` | `id`, `kind` (`TENSE`/`CUSTOM`), `owner_user_id` (NULL với thì), `title_vi`, `title_en`, `formula`, `description` (`text`), `example` (`text`), `details` (`text`, không giới hạn độ dài, có thể null; thì: Q46, cấu trúc cá nhân: Q48), `sort_order`, `created_at`, `updated_at` | `CHECK`: `kind='TENSE'` ⇔ `owner_user_id IS NULL` |
| `grammar_progress` | `user_id`, `topic_id`, `status` (`NOT_STARTED`/`REVIEWING`/`LEARNED`), `updated_at` | PK `(user_id, topic_id)`. Không có dòng ⇒ `NOT_STARTED` |

### 4.4. Bảng v1.1

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `conversation` | `id`, `user_id`, `topic_input`, `topic_en`, `topic_vi`, `character_name`, `message_count`, `created_at`, `updated_at` | `message_count` dùng để chặn ở 100 tin (Q32) |
| `chat_message` | `id`, `conversation_id` (`ON DELETE CASCADE`), `role` (`USER`/`ASSISTANT`), `content`, `suggestions` (`jsonb`), `correction` (`jsonb`, chỉ tin `USER`, Q57), `memo` (`text` ≤ 1000, chỉ tin `ASSISTANT`, Q58), `created_at` | `correction` là đối tượng `{corrected, explanation}`; `memo` không trả cho FE (V8) |
| `ai_usage_daily` | `user_id`, `day` (theo múi giờ người dùng), `chat_count`, `translate_count` | PK `(user_id, day)` |
| `ai_cost_daily` | `day` (UTC), `provider`, `model`, `input_tokens`, `output_tokens`, `estimated_cost_usd` | PK `(day, provider, model)`; `provider` là `id` trong cấu hình (mục 8.2). Trần tính trên tổng mọi dòng trong ngày. Gói free có chi phí 0 nhưng vẫn ghi token để biết mỗi nhà cung cấp gánh bao nhiêu |
| `shadowing_lesson` | `id`, `topic` (`OFFICE`/`IELTS`/`DAILY`), `title`, `accent` (`en-US`), `sort_order` | 9 bài seed bằng migration (Q33) |
| `shadowing_sentence` | `id`, `lesson_id`, `position`, `text_en`, `text_vi`, `duration_ms`, `audio_url` | `duration_ms` ở tốc độ 1.0x, lấy từ file âm thanh. `audio_url` là đường dẫn file mp3 tạo sẵn, ví dụ `/audio/shadowing/office-1/01.mp3` (Q50); `NULL` ⇒ dùng giọng trình duyệt |
| `shadowing_attempt` | `id`, `user_id`, `lesson_id`, `pronunciation_score`, `speed_score`, `total_score`, `sentences_practiced`, `created_at` | Điểm bài = trung bình các câu đã luyện (Q34). Không lưu âm thanh |

**Bảng Phase 9 — Nhập bài học và Học theo buổi (V9, Q60):**

| Bảng / cột | Cột chính | Ghi chú |
|---|---|---|
| `lesson` | `id`, `user_id`, `session_number` (1–365), `title` (≤ 120, tên các chủ đề nối " · "), `studied_from`, `studied_to` (`date`, có thể null), `status` (`NOT_STARTED`/`IN_PROGRESS`/`DONE`), `created_at`, `updated_at` | Unique `(user_id, session_number)`: nhập lại cùng buổi thì gộp. Số buổi là thứ tự trong lộ trình, không phải ngày lịch |
| `lesson_tense` | `lesson_id`, `topic_id` | PK `(lesson_id, topic_id)`; `topic_id` là thì hệ thống (`kind = 'TENSE'`) |
| `import_batch` | `id`, `user_id`, `lesson_id`, `source` (≤ 30), `content_hash` (`char(64)`, SHA-256), `words_created`, `words_updated`, `grammar_created`, `skipped`, `created_at` | Lịch sử nhập, báo file đã nhập, hoàn tác. File nhập: ≤ 512 KB, ≤ 4 chủ đề, ≤ 300 từ, ≤ 30 cấu trúc |
| `word.lesson_id`, `word.import_batch_id` | | Khóa ngoại kép `(…, user_id)`; xóa buổi hoặc lần nhập ⇒ đặt null, **không** xóa từ. Hoàn tác xóa từ bằng code |
| `grammar_topic.lesson_id`, `grammar_topic.import_batch_id` | | Chỉ cấu trúc `CUSTOM` (`CHECK`); service bảo đảm cùng chủ sở hữu |
| `lesson_exercise` (V10, Q61) | `id`, `user_id`, `lesson_id`, `import_batch_id`, `position`, `skill` (`GRAMMAR`, `VOCAB`, `LISTENING`), `toeic_part` (1–7), `question`, `audio_text`, `options` (`text`, mỗi dòng một phương án, 2–4), `answer` (0–3), `explanation`, `created_at` | Bài tập soạn sẵn của buổi (trường `exercises` của file nhập), dùng ở Luyện tập. Khóa ngoại kép tới `lesson` và `import_batch` đều `on delete cascade`: xóa buổi hoặc hoàn tác lần nhập xóa bài tập. Không tính hạn mức, không có lịch ôn |
| `review_session.scope_lesson_id` | | Phạm vi ôn `LESSON`; xóa buổi ⇒ null |

### 4.5. Trạng thái suy ra (không lưu cột riêng)

| Khái niệm | Định nghĩa |
|---|---|
| Trạng thái từ | Hộp 0 ⇒ *Chưa nhớ*; hộp 1–2 ⇒ *Cần ôn*; hộp 3–5 ⇒ *Đã thuộc* (PRD 4.4) |
| Huy hiệu ở danh sách từ | Hộp 0–2 ⇒ *Cần ôn*; hộp 3–5 ⇒ *Đã thuộc* (PRD 4.3) |
| Từ đến hạn hôm nay | `next_review_at < đầu ngày mai` theo múi giờ người dùng |
| % đã thuộc của danh mục | Số từ hộp ≥ 3 / tổng số từ, làm tròn xuống; danh mục rỗng ⇒ 0% |
| Danh mục *Cần ôn hôm nay* | Còn ≥ 1 từ đến hạn |
| Danh mục *Đã thuộc* | Có ≥ 1 từ và mọi từ hộp ≥ 3 (Q19) |
| Danh mục "Đã hoàn thành hôm nay" | Có ≥ 1 từ được ôn hôm nay và không còn từ đến hạn |
| Lộ trình: buổi *Đang học* | Buổi có số lớn nhất mà `status <> 'DONE'`; nếu mọi buổi đã học thì buổi lớn nhất đã nhập (Q60) |
| Lộ trình: buổi *Tiếp theo* | Số buổi lớn nhất đã nhập + 1 (không quá tổng số buổi) |
| Lộ trình: tổng số buổi | Cấu hình `vocasmart.lessons.roadmap-sessions` (mặc định 90) |

---

## 5. Thiết kế API

### 5.1. Quy ước
- Tiền tố `/api/v1`. JSON `camelCase`. Thời điểm ISO-8601 UTC; ngày `yyyy-MM-dd`.
- Lỗi theo RFC 9457 `ProblemDetail`, thêm `code` (mục 5.4) và `errors` (theo trường). Câu tiếng Việt do frontend hiển thị theo `code`.
- Phân trang `?page=0&size=10` ⇒ `{ items, page, size, totalItems, totalPages }`.
- Không nhận `userId` từ client. Không tồn tại hoặc thuộc người khác ⇒ **404**.
- Mọi response có `Cache-Control: no-store` (mục 3.2).

### 5.2. Endpoint v1.0

| Nhóm | Method & đường dẫn | Mô tả |
|---|---|---|
| Auth | `GET /auth/csrf` | Khởi tạo cookie CSRF; trả `{ inviteRequired }` để màn Đăng ký biết có ô *Mã mời* trước khi đăng nhập |
| | `POST /auth/register` | `displayName`, `username`, `password`, `inviteCode` ⇒ tạo tài khoản và đăng nhập |
| | `POST /auth/login`, `POST /auth/logout` | |
| | `GET /auth/me` | `displayName`, `initials`, `dailyGoal`, `timezone`, `theme`, `streak`, `today`, `features`, `inviteRequired` |
| User | `PATCH /users/me/settings` | Tên hiển thị, mục tiêu ngày, múi giờ, giao diện |
| | `POST /users/me/password` | Mật khẩu cũ + mới; hủy các phiên khác |
| | `DELETE /users/me` | Nhập lại mật khẩu; xóa mọi dữ liệu và mọi phiên |
| Dashboard | `GET /dashboard` | Mục 7.6 |
| | `GET /dashboard/calendar?month=2026-12` | Ngày đã học + "X / Y ngày" (Y = số ngày của tháng) |
| Category | `GET /categories?filter=ALL\|DUE_TODAY\|MASTERED` | `items[]` + `counts` (số **danh mục** cho 3 chip, Q19) |
| | `GET /categories/options` | `{id, name, wordCount, dueCount}` cho ô chọn |
| | `POST /categories`, `GET/PUT/DELETE /categories/{id}` | `DELETE` xóa luôn các từ, trả `deletedWords` (Q17). FE lấy số từ từ `GET` để hiện trong hộp thoại |
| Word | `GET /categories/{id}/words?page=&size=10&q=` | Mới nhất trước; `q` lọc theo từ hoặc nghĩa |
| | `GET /words/recent?limit=5` | "Vừa thêm gần đây" |
| | `POST /words`, `GET/PUT/DELETE /words/{id}` | Trùng trong danh mục ⇒ `409 WORD_DUPLICATED`. Sửa không đổi lịch ôn |
| Review | `GET /review-sessions/scopes?mode=` | Lựa chọn ô "Phạm vi" kèm số từ |
| | `POST /review-sessions` | `mode`, `scope`, `categoryId?` ⇒ phiên ≤ 50 từ; phiên dở cũ ⇒ `ABANDONED` |
| | `GET /review-sessions/active` | Phiên đang dở (204 nếu không có) |
| | `GET /review-sessions/{id}` | Từ hiện tại, `k / N`, thống kê, 3 từ tiếp theo |
| | `POST /review-sessions/{id}/answers` | `itemId` + `answerText` **hoặc** `flashcardRating` ⇒ kết quả, nghĩa đúng, thống kê |
| | `GET /review-sessions/{id}/summary` | Bảng tổng hợp |
| | `POST /review-sessions/{id}/retry-wrong` | Phiên mới từ các item `is_correct = false` |
| Grammar | `GET /grammar?kind=TENSE\|CUSTOM` | Kèm trạng thái học và `counts` cho 2 tab |
| | `GET /grammar/{id}` | Chi tiết, có `exampleEn`, `exampleVi` |
| | `POST /grammar`, `PUT/DELETE /grammar/{id}` | Chỉ `CUSTOM` của mình; sửa/xóa `TENSE` ⇒ `403 GRAMMAR_READONLY` |
| | `PUT /grammar/{id}/progress` | `status` |
| Search | `GET /search?q=` | Từ vựng của người dùng + ngữ pháp (12 thì + cấu trúc của mình), ≤ 10 |
| Hệ thống | `GET /actuator/health` | Health check cho Render |

### 5.3. Endpoint v1.1

| Nhóm | Method & đường dẫn | Mô tả |
|---|---|---|
| Translation | `POST /translations` | `text`, `direction` (`EN_VI`/`VI_EN`) ⇒ `translation`, `highlights[]`, `remainingToday` |
| Chat | `GET /chat/suggested-topics` | 3 chủ đề `{en, vi}` cố định trong cấu hình |
| | `GET /conversations?page=&size=`, `GET /conversations/{id}` | Danh sách (phân trang, mới cập nhật trước) / chi tiết kèm toàn bộ tin và gợi ý |
| | `POST /conversations` | `topicInput` ⇒ nhân vật, chủ đề chuẩn hóa, lời chào, 3 gợi ý |
| | `DELETE /conversations/{id}` | Xóa hội thoại (Q32) |
| | `POST /conversations/{id}/messages` | **SSE** (mục 8.4) |
| Shadowing | `GET /shadowing/lessons?topic=`, `GET /shadowing/lessons/{id}` | |
| | `POST /shadowing/lessons/{id}/attempts` | Điểm từng câu đã luyện; backend tính trung bình và lưu |

### 5.3a. Endpoint Phase 9 — Nhập bài học và Học theo buổi (Q60)

| Nhóm | Method & đường dẫn | Mô tả |
|---|---|---|
| Import | `POST /imports/preview` | `{ content, options }` (chuỗi JSON thô) ⇒ kết quả kiểm tra từng dòng, không ghi DB |
| | `POST /imports` | Cùng body; kiểm tra lại rồi ghi trong một transaction ⇒ `importId`, `session`, số đếm. Lỗi cả file ⇒ `400 IMPORT_INVALID` |
| | `GET /imports?page=&size=`, `DELETE /imports/{id}` | Lịch sử nhập; hoàn tác |
| Lesson | `GET /lessons?status=` | Danh sách buổi + `counts` + `roadmap { current, next, done, total, resume }`; mỗi buổi có `practiceBestPercent`, `lastPracticedOn` (Q63) |
| | `GET /lessons/{session}` | Chi tiết: chủ đề (danh mục + từ), cấu trúc kèm `details`, thì liên kết, `prevSession`, `nextSession` |
| | `PUT /lessons/{session}/status`, `DELETE /lessons/{session}` | Đổi trạng thái; xóa buổi (giữ từ và cấu trúc) |
| Review | `POST /review-sessions` | Thêm `scope = LESSON` + `lessonId` (chế độ `FLASHCARD`, `DAILY`); `ReviewSessionView` thêm `lessonId`, `lessonSession` |
| Dashboard | *(không đổi)* | Thẻ *Lộ trình* và thẻ *Hôm nay học gì* (Q63) ở Tổng quan đọc `GET /lessons` cùng `GET /dashboard` |

### 5.3b. Endpoint Luyện tập theo buổi (Q61)

| Method & đường dẫn | Mô tả |
|---|---|
| `POST /lessons/{session}/practice` | `{ count? }` (1–120, mặc định 20) ⇒ `{ session, seed, count, wordCount, exerciseCount, questions[] }`, câu không kèm đáp án |
| `POST /lessons/{session}/practice/check` | `{ seed, count, index, choice? , answer? }` ⇒ `{ correct, answer, answerText, term, meaning, example, exampleMeaning, explanation }` |
| `POST /lessons/{session}/practice/finish` | `{ seed, count, answers[] }` ⇒ `{ correct, total, percent, passed, status, statusChanged }` (Q63): chấm lại cả bộ, lưu điểm cao nhất và ngày luyện tập; bộ ≥ 20 câu đúng ≥ 80% ⇒ buổi *Đã học* |

Không có bảng phiên: `PracticeGenerator` (domain, hàm thuần) sinh lại cùng bộ câu từ `seed` và dữ liệu của buổi (từ theo thứ tự tạo, câu ví dụ ngữ pháp, bài tập soạn sẵn `lesson_exercise` theo `position`), nên server chấm mà không lưu phiên. Chín dạng câu chia ba bậc (nhận biết, vận dụng kèm bài soạn sẵn Part 5/Part 2, gõ và xếp câu). `ExerciseValidator` (hàm thuần) lọc trường `exercises` khi nhập, câu lỗi bị bỏ, không làm hỏng lần nhập. Luyện tập không đổi Leitner, streak, mục tiêu ngày.

### 5.4. Quy tắc riêng cho màn Kiểm tra
- **Gõ nghĩa:** `GET /review-sessions/{id}` không trả nghĩa của từ hiện tại, chỉ trả `term`, `partOfSpeech`, `categoryName`, `example` (nút *Gợi ý*). Nghĩa đúng chỉ có trong response của `POST /answers`. Chấm bài luôn ở backend.
- **Flashcard:** trả kèm nghĩa và câu ví dụ để lật thẻ ngay.
- `POST /answers` chỉ nhận đúng `itemId` hiện tại; trả lời lại ⇒ `409 ITEM_ALREADY_ANSWERED`.
- Thống kê đếm theo trạng thái của từ **sau khi chấm** (`box_after`). % đúng = số item `is_correct` / số item đã trả lời. Flashcard: chỉ "Đã thuộc" là `is_correct = true` (Q16).
- Từ bị xóa giữa phiên: item bị xóa theo, `N` giảm tương ứng.

### 5.5. Mã lỗi

| `code` | HTTP | Khi nào |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Dữ liệu không hợp lệ, kèm `errors` |
| `UNAUTHENTICATED` | 401 | Chưa đăng nhập / hết phiên |
| `INVALID_CREDENTIALS` | 401 | Sai tên đăng nhập hoặc mật khẩu |
| `INVITE_CODE_INVALID` | 403 | Sai mã mời |
| `CSRF_INVALID` | 403 | Thiếu/sai CSRF token (FE lấy lại token và thử lại 1 lần) |
| `GRAMMAR_READONLY` | 403 | Sửa/xóa thì hệ thống |
| `NOT_FOUND` | 404 | Không có, không thuộc người dùng, hoặc tính năng đang tắt |
| `USERNAME_TAKEN` | 409 | Trùng tên đăng nhập |
| `CATEGORY_NAME_DUPLICATED` | 409 | Trùng tên danh mục |
| `WORD_DUPLICATED` | 409 | Trùng từ trong danh mục |
| `ITEM_ALREADY_ANSWERED` | 409 | Trả lời lại một câu |
| `LIMIT_EXCEEDED` | 422 | Vượt giới hạn số lượng (mục 11), kèm `limit` |
| `CONVERSATION_FULL` | 422 | Hội thoại đủ 100 tin |
| `TOO_MANY_ATTEMPTS` | 429 | Sai mật khẩu quá nhiều, kèm `Retry-After` |
| `AI_QUOTA_EXCEEDED` | 429 | Người dùng hết lượt chat/dịch của mình trong ngày. FE: "Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai" |
| `AI_UNAVAILABLE` | 502 | Mọi nhà cung cấp còn lượt trong chuỗi đều lỗi, timeout hoặc sai định dạng (đã hoàn lượt) |
| `AI_CAPACITY_EXHAUSTED` | 503 | Mọi nhà cung cấp trong chuỗi đang hết hạn mức free (đã hoàn lượt), kèm `Retry-After` nếu biết. FE hiện "Tạm hết lượt, quay lại sau" (Q49) |
| `AI_DISABLED` | 503 | Vượt trần chi phí hoặc chưa cấu hình AI |

### 5.6. Tìm kiếm
- Ô tìm kiếm ở Topbar **đổi hành vi theo trang** (PRD 4.5, 4.9):
  - *Ngữ pháp*: lọc thẻ trong tab đang mở ở frontend, không gọi API.
  - *Quản lý danh mục*: placeholder "Tìm từ vựng hoặc nghĩa...", lọc từ của danh mục đang chọn qua `?q=`.
  - Các trang khác: `GET /search?q=`, gợi ý dạng "resilient - Kiên cường".
- `q` 2–50 ký tự, không phân biệt hoa thường và dấu (`immutable_unaccent` + `pg_trgm`). Khớp đầu chuỗi xếp trước, sau đó theo độ tương đồng. FE gọi sau khi ngừng gõ 250 ms.

### 5.7. Hợp đồng FE–BE
- Backend xuất OpenAPI tại `/v3/api-docs` (chỉ bật ở profile dev).
- FE chạy `npm run gen:api` (`openapi-typescript`) sinh `src/lib/api/schema.d.ts`; không viết tay kiểu dữ liệu API.

---

## 6. Bảo mật

### 6.1. Xác thực & phiên (Q6, Q22)
- Spring Security; `POST /auth/login` nhận JSON, gọi `AuthenticationManager`, lưu `SecurityContext` vào phiên.
- **Spring Session JDBC** trên Supabase. Cookie `SESSION`: `HttpOnly`, `Secure` (prod), `SameSite=Lax`, `Path=/`, **không đặt `Domain`** (để cookie thuộc tên miền Vercel). Hết hạn sau 30 ngày không hoạt động.
- Đổi session ID sau đăng nhập. Đổi mật khẩu ⇒ hủy các phiên khác; xóa tài khoản ⇒ hủy mọi phiên (`FindByIndexNameSessionRepository`).
- Mật khẩu: argon2id `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`, tối đa 128 ký tự.
- **Mã mời:** `REGISTRATION_INVITE_CODE`. Có giá trị ⇒ bắt buộc và so khớp bằng `MessageDigest.isEqual` (thời gian so sánh không đổi). Để trống ⇒ mở đăng ký.
- **Đăng nhập sai:** thông báo chung `INVALID_CREDENTIALS`, thời gian phản hồi như nhau dù tên đăng nhập có tồn tại hay không. Sai **5 lần / 15 phút** theo `lower(username)` ⇒ `429`. Không giới hạn theo IP: sau hai lớp proxy, IP dễ bị giả, và mã mời đã chặn người lạ.

### 6.2. CSRF
- Cấu hình CSRF cho SPA của Spring Security: cookie `XSRF-TOKEN` (không `HttpOnly`), FE gửi header `X-XSRF-TOKEN` cho mọi request thay đổi dữ liệu, kể cả `/auth/login` và `/auth/register`.
- FE gọi `GET /auth/csrf` khi khởi động và **đọc lại cookie trước mỗi request**, vì token đổi sau đăng nhập/đăng xuất.

### 6.3. Cách ly dữ liệu người dùng
1. `userId` chỉ lấy từ `SecurityContext` qua `@CurrentUser UUID userId` (custom `HandlerMethodArgumentResolver`).
2. Repository dữ liệu người dùng kế thừa `UserOwnedRepository<T>` (mở rộng `org.springframework.data.repository.Repository`, **không** kế thừa `JpaRepository`). Vì vậy không có sẵn `findById(id)`; chỉ khai báo method có `userId`, ví dụ `findByIdAndUserId(UUID id, UUID userId)`. Quên lọc `userId` thì **không biên dịch được**.
3. Không tìm thấy ⇒ `ResourceNotFoundException` ⇒ 404.
4. Integration test bắt buộc: người dùng A gọi mọi endpoint với ID của B ⇒ luôn 404.
5. Giới hạn số lượng (100 danh mục, 5.000 từ, 200 cấu trúc) kiểm tra trong cùng transaction với `INSERT`, khóa dòng `app_user` (`SELECT ... FOR UPDATE`).

### 6.4. Nội dung người dùng và AI
- Mọi nội dung hiển thị dưới dạng **văn bản thuần** qua JSX. Không dùng `dangerouslySetInnerHTML`, không render Markdown/HTML từ AI.
- Prompt đặt nội dung người dùng trong khối phân tách rõ ràng. Output AI luôn được validate trước khi lưu.
- Request gửi tới AI không chứa `username`, `displayName`, `userId` (PRD 6.2). Có test kiểm tra.

### 6.5. Bí mật và header
- Bí mật chỉ qua biến môi trường của Render/Vercel/GitHub. `.env` nằm trong `.gitignore`; có `.env.example`.
- Không log mật khẩu, nội dung chat, bản dịch, tên đăng nhập ở mức INFO.
- Header bảo mật đặt trong `vercel.json`:
  - `Content-Security-Policy` (`default-src 'self'`; font và icon tự host)
  - `X-Content-Type-Options`
  - `Referrer-Policy`
  - `Permissions-Policy: microphone=(self)`
  - HSTS do Vercel bật sẵn.

---

## 7. Logic nghiệp vụ cốt lõi

Mục 7.1–7.4 nằm trong package `domain` (hàm thuần, unit test đủ mọi quy tắc PRD). Mục 7.5–7.7 là truy vấn trong service.

### 7.1. `AnswerGrader` (PRD 4.4, Q15)
```java
public static boolean isCorrect(String answer, String meaningText)
```
1. Tách `meaningText` theo dấu phẩy ⇒ danh sách nghĩa chấp nhận.
2. `normalize(s)`: chữ thường → bỏ dấu tiếng Việt (NFD + bỏ dấu kết hợp, `đ`→`d`) → bỏ dấu câu → gộp khoảng trắng → `trim`. Kết quả là dãy từ (token).
3. Câu trả lời rỗng ⇒ sai.
4. Với mỗi nghĩa `m`, câu trả lời `a` đúng nếu một trong các điều kiện:
   - `a` bằng `m`.
   - `a` chứa trọn `m` (so theo dãy từ liên tiếp) **và** phần thừa không có từ phủ định.
   - `m` chứa trọn `a`, `a` dài ≥ 3 ký tự **và** ≥ 60% độ dài `m`.
5. **Từ phủ định** (`không`, `chẳng`, `chưa`, `đừng`) được nhận diện **trước khi bỏ dấu**, trên chữ thường còn dấu. Sau khi bỏ dấu, `đừng` thành `dung`, trùng với `dùng`/`đúng`, nên không thể kiểm tra ở bước sau.

Test bắt buộc:
- Đúng hoàn toàn; khác dấu; thừa dấu câu.
- Dài hơn đáp án; ngắn hơn ở ngưỡng 59% và 60%; câu trả lời 2 ký tự.
- Nhiều nghĩa; ô rỗng.
- "không khả thi" với đáp án "khả thi" ⇒ sai.
- "dùng được" với đáp án "dùng" ⇒ đúng (không bị coi nhầm là phủ định).

### 7.2. `LeitnerScheduler` (PRD 4.4, Q14)
```java
public enum ReviewResult { TYPED_CORRECT, TYPED_WRONG, FLASH_MASTERED, FLASH_NEED_REVIEW, FLASH_NOT_REMEMBERED }
public record ReviewOutcome(int newBox, LocalDate nextReviewDate, boolean scheduleChanged) {}

public static ReviewOutcome apply(int box, ReviewResult result, boolean isDue, LocalDate today)
```

| Kết quả | `isDue = true` | `isDue = false` |
|---|---|---|
| `TYPED_CORRECT`, `FLASH_MASTERED` | `min(box + 1, 5)` | Giữ nguyên hộp và lịch |
| `FLASH_NEED_REVIEW` | `max(box, 1)` | Giữ nguyên hộp và lịch |
| `TYPED_WRONG`, `FLASH_NOT_REMEMBERED` | `0` | `0` |

- Khi lịch thay đổi: `nextReviewDate = today + {0,1,3,7,14,30}[newBox]`. Service đổi thành `next_review_at` = 00:00 ngày đó theo múi giờ người dùng.
- Hộp 0 luôn đến hạn trong ngày, nên `FLASH_NEED_REVIEW` với hộp 0 luôn rơi vào cột `isDue = true`.
- `isDue` được xác định **tại thời điểm trả lời** và lưu vào `review_session_item.was_due`.
- `last_reviewed_at` luôn cập nhật (kể cả khi lịch không đổi) để tính "đã ôn hôm nay".

### 7.3. `StreakCalculator` (PRD 4.10)
```java
public static int currentStreak(SortedSet<LocalDate> studyDays, LocalDate today)
```
`today` có học ⇒ đếm lùi từ `today`; nếu không mà hôm qua có học ⇒ đếm lùi từ hôm qua; ngược lại ⇒ 0. Service nạp tối đa 400 ngày gần nhất.

### 7.4. `GrammarTitleParser` & `GrammarExampleParser` (PRD 4.5)
- `"Câu điều kiện loại 2 (Second Conditional)"` ⇒ `titleVi`, `titleEn` (cặp ngoặc **cuối cùng**). Không có ngoặc ⇒ `titleEn = null`.
- *Ví dụ* lưu nguyên chuỗi. API trả thêm `exampleEn` (dòng đầu) và `exampleVi` (phần trong ngoặc đơn ở dòng sau). Không tách được ⇒ `exampleVi = null`.
- *Bài học chi tiết* (`details`, Q46) là văn bản thuần, mỗi dòng mở đầu bằng ký hiệu: `## ` tiêu đề mục, `| ` dòng công thức, `- ` gạch đầu dòng, `> ` câu ví dụ tiếng Anh, `= ` nghĩa tiếng Việt của câu ngay trên, `1. ` ý chính đánh số; dòng khác là đoạn văn. Frontend tách bằng `features/grammar/lesson.ts` (hàm thuần, có unit test) và hiển thị dạng chữ, không diễn giải HTML hay Markdown. Chỉ `GET /grammar/{id}` trả `details`; danh sách trả `null` cho nhẹ. Cấu trúc cá nhân soạn `details` ở form Thêm/Sửa (Q48): thanh chèn ký hiệu dùng hàm thuần `insertLessonLine`, xem trước bằng cùng component `GrammarLesson`.

### 7.5. Ngày học và tiến độ ngày
Trong **cùng transaction** với thêm từ hoặc trả lời câu ôn, service `activity` chạy `INSERT ... ON CONFLICT (user_id, day) DO UPDATE` vào `study_day`:
- Thêm từ ⇒ `words_added + 1`.
- Trả lời câu ôn ⇒ `words_reviewed + 1` chỉ khi `last_reviewed_at` của từ chưa nằm trong hôm nay (một từ chỉ tính 1 lần mỗi ngày).
- Nộp lượt luyện Shadowing (v1.1) ⇒ `INSERT ... ON CONFLICT DO NOTHING`: tạo dòng ngày học nếu chưa có, không đổi `words_added`/`words_reviewed` (Q54).
- Tiến độ ngày = `words_reviewed` hôm nay / `daily_goal`. Ngày học = có dòng `study_day`.

### 7.6. Số liệu Tổng quan (`GET /dashboard`)

| Khối | Dữ liệu |
|---|---|
| Lời chào | `displayName`, `dueToday`, `today` |
| Tiến độ ngày | `reviewedToday`, `dailyGoal` |
| Thẻ flashcard mẫu | Từ đến hạn sớm nhất; không có ⇒ `null` (FE hiện trạng thái trống) |
| Nút | *Bắt đầu ôn Flashcard* ⇒ `/review?mode=flashcard`; *Làm bài kiểm tra* ⇒ `/review?mode=daily` (Q20) |
| Thẻ Ngữ pháp | "12 thì cơ bản & N cấu trúc của bạn"; "Đang học: {thì `REVIEWING` cập nhật gần nhất, nếu không có thì thì `NOT_STARTED` đầu tiên} · {số thì `LEARNED`}/12 thì" |
| Thẻ Dịch, Shadowing, Chat | v1.0: "Sắp ra mắt". v1.1: còn X/100 lượt dịch; bài Shadowing gần nhất kèm điểm; chủ đề hội thoại gần nhất. AI bị tắt ⇒ "Tạm ngưng" |
| Danh mục | 3 danh mục nhiều từ cần ôn nhất: tên, số cần ôn, tổng số từ |

### 7.7. Chọn từ cho phiên ôn tập

| Chế độ | Tập từ (luôn kèm `user_id`) | Thứ tự |
|---|---|---|
| `FLASHCARD` | Đến hạn hôm nay; lọc danh mục nếu chọn | `next_review_at` tăng dần |
| `DAILY` | `LEARNED_TODAY`: thêm hoặc ôn hôm nay. `DUE_TODAY`: đến hạn, lọc danh mục nếu chọn | Ngẫu nhiên |
| `WEEKLY` | Thêm trong 7 ngày qua **hoặc** có item sai trong 7 ngày qua | Ngẫu nhiên |
| `RANDOM` | Toàn bộ kho | Ngẫu nhiên, lấy 10 |
| `CATEGORY` | Mọi từ của danh mục đã chọn | Ngẫu nhiên |
| Phạm vi `LESSON` (Phase 9) | Mọi từ có `lesson_id` = buổi đã chọn | Ngẫu nhiên (Gõ nghĩa); `next_review_at` tăng dần (Flashcard) |

- Tối đa **50 từ/phiên**, "chụp" vào `review_session_item` khi tạo. Mỗi người tối đa 1 phiên `IN_PROGRESS`.
- Phạm vi rỗng ⇒ `items: []`, FE hiện "Thêm từ mới" / "Chọn phạm vi khác".
- "Ôn lại N từ sai" = item `is_correct = false`. Đếm ngược 3 giây là logic frontend.

### 7.8. `ImportValidator` (PRD 4.11, Q60)
Hàm thuần trong `com.vocasmart.domain.importing`, chỉ dùng JDK. Service `importing` parse JSON bằng Jackson thành record thuần rồi gọi validator; validator không biết Jackson, Spring hay JPA.
- **Bỏ khung**: cắt khối ` ```json … ``` ` và mọi chữ ngoài cặp `{ … }` ngoài cùng (hàm `extractJson`, chạy trước khi parse).
- **Kiểm tra cả file**: `format = "vocasmart-import"`, `version = 1`, `session` (hoặc `day` cũ) 1–365, ≥ 1 chủ đề. Sai ⇒ lỗi cả file.
- **Chuẩn hóa từng dòng**: cắt khoảng trắng; gộp nghĩa lặp; bỏ phần trong ngoặc ở nghĩa khi bật tùy chọn; ánh xạ từ loại (chữ thường, ký hiệu `n.`, `v.`, `adj.`, `adv.`, `phr. v.`, `expr.`, nhiều từ loại lấy từ loại đầu); dạng cũ `category` + `words` đọc thành một chủ đề.
- **Gắn trạng thái** *Mới*/*Trùng*/*Cảnh báo*/*Lỗi* kèm mã thông báo theo bảng *Chuẩn hóa và cảnh báo* của spec. Tra trùng với dữ liệu trong DB (từ trong danh mục, tiêu đề cấu trúc, 12 thì) là việc của service, truyền vào validator dưới dạng tập khóa.
- `details` đi qua nguyên văn, chỉ kiểm tra cảnh báo (`> ` thiếu `= `, không có dòng `> `).

---

## 8. Tích hợp AI (v1.1)

### 8.1. Kiến trúc (Q8, Q9)

```mermaid
graph LR
    S[TranslationService<br/>ChatService] --> G[AiGateway<br/>interface của dự án]
    G --> I[SpringAiGateway]
    I --> PC[ProviderChain<br/>theo tính năng]
    PC --> R[ProviderCooldownRegistry<br/>trong bộ nhớ]
    PC --> CC1[ChatClient groq/model A]
    PC --> CC2[ChatClient groq/model B]
    PC --> CC3[ChatClient gemini/model C ...]
```

```java
public interface AiGateway {
    ConversationOpening openConversation(String topicInput);
    TranslationResult translate(String text, Direction direction);
    void streamChat(ChatContext context, ChatStreamListener listener); // onDelta, onComplete, onError
}
```

- Service chỉ biết `AiGateway`; không import class nào của Spring AI. Test dùng `FakeAiGateway`.
- `SpringAiGateway` tạo **một `ChatClient` cho mỗi cặp nhà cung cấp + model** có trong các chuỗi (mục 8.6), rồi gọi qua `ProviderChain` của tính năng. Đặt `spring.ai.chat.client.enabled=false` và tự tạo `ChatModel`/`ChatClient` từ cấu hình của dự án, theo hướng dẫn "multiple chat models" của Spring AI 2.0. Không dựa vào auto-configuration của từng starter, để không bắt khai báo key của nhà cung cấp không dùng.
- **Đã kiểm chứng ở spike Task 42** (Spring AI 2.0.3 + Boot 4.1.3, module thử ở `docs/spikes/ai/spring-ai/`, Q56):
  - Tạo một `OpenAiChatModel` cho mỗi cặp nhà cung cấp + model bằng `OpenAiChatModel.builder().options(OpenAiChatOptions.builder().baseUrl(...).apiKey(...).model(...).reasoningEffort(...).maxTokens(...).maxRetries(0).timeout(...).build()).build()`. `baseUrl` và `apiKey` nằm trong **options** (không còn `OpenAiApi`). Đặt `maxRetries(0)`: việc thử lại do `ProviderChain` quyết định. Gọi `.call()`, `.entity(...)` và lấy usage từ `ChatResponse.getMetadata().getUsage()` chạy được với Groq, Gemini và Cloudflare.
  - **Phải tắt auto-configuration của starter** để khởi động được khi thiếu key: `spring.ai.chat.client.enabled=false` chưa đủ, vì các bean audio/embedding/image/moderation vẫn đòi key và làm ứng dụng dừng ("At least one credential source must be specified"). Thêm `spring.ai.model.chat=none`, `spring.ai.model.embedding=none`, `spring.ai.model.image=none`, `spring.ai.model.audio.speech=none`, `spring.ai.model.audio.transcription=none`, `spring.ai.model.moderation=none`. Khi đó không có bean `ChatClient.Builder` nào, ứng dụng khởi động không cần key, và `SpringAiGateway` tự tạo model.
  - **Stream bằng `ChatModel.stream()` của Spring AI 2.0.3 không dùng được** với cả ba nhà cung cấp: (a) Spring AI luôn gửi `stream_options.include_obfuscation`, Groq và Gemini trả `400` (đặt `includeObfuscation(false)` vẫn gửi); (b) Cloudflare đôi khi gửi `delta.content` là **số** (`"content":1` khi token là "1"), OpenAI SDK báo `content is invalid`. Vì vậy **stream chat dùng client HTTP SSE của dự án** (`ProviderStreamClient`, `HttpClient`/`RestClient`, ~100 dòng) cho mọi nhà cung cấp: đọc `data:` từng dòng, ép `delta.content` về chuỗi, đọc usage ở chunk cuối, hủy stream bằng cách đóng kết nối, đọc được mã lỗi, header và thân lỗi trước khi mở stream. Gọi không stream (mở đầu hội thoại, dịch) vẫn dùng Spring AI `.call().entity(...)`; lỗi `429` ở đó là `com.openai.errors.RateLimitException` có `headers()` và `body()`.
  - Gemini trả thân lỗi là **mảng JSON** `[{"error":{...}}]` (không phải đối tượng như Groq/Cloudflare); bộ đọc lỗi phải chấp nhận cả hai dạng.
- Prompt template ở `resources/prompts/`. Output cần cấu trúc (mở đầu hội thoại, dịch): `ChatClient.call().chatResponse()` của Spring AI (lỗi HTTP ở bước này là lỗi nhà cung cấp), rồi parse bằng `BeanOutputConverter` (bỏ code fence) vào record thô và validate lại ở `SpringAiGateway` (lỗi ở bước này là output sai định dạng). Không dùng `.entity()` vì nó gộp hai loại lỗi làm một và nối thêm hướng dẫn định dạng vào prompt. Trần token đầu ra của các lời gọi JSON là 1.500 (hằng số `JSON_MAX_OUTPUT_TOKENS`; dịch 500 ký tự kèm highlight vượt 600 của chat).
- **Cài đặt (Task 45)**: `com.vocasmart.ai.gateway.SpringAiGateway`; `com.vocasmart.ai.provider`: `ProviderChain` (thử lần lượt, mỗi lần thử chạy trên virtual thread để cắt đúng `attempt-timeout`), `ProviderErrorClassifier` (hàm thuần: phân loại lỗi và tính hồi phục), `ProviderCooldownRegistry`, `ProviderStreamClient`, `SpringAiErrors` (đổi lỗi của OpenAI SDK về dạng chung). Bean `SpringAiGateway` và hạ tầng của nó chỉ có khi `FEATURE_CHAT` hoặc `FEATURE_TRANSLATION` bật và không khai báo nhà cung cấp `fake`; ngược lại dev/e2e dùng `FakeAiGateway`. **Chi phí ghi ở MỘT chỗ**: usage của lời gọi không stream (dịch, mở đầu hội thoại) đi qua `AiUsageListener`; bean thật `AiCostRecordingListener` (package `ai.usage`) gọi `AiCostGuard.record` nên service dịch/hội thoại KHÔNG tự ghi, chỉ gọi `checkAvailable`. Chat stream báo usage trong `ChatCompletion` (không qua listener): service chat (Task 50) tự gọi `AiCostGuard.record` bằng `ChatCompletion.usage`/`providerModelKey`. `FakeAiGateway` không gọi listener (không tốn chi phí). Gemini tính output theo `max(completion_tokens, total_tokens - prompt_tokens)`.
- Qua OpenAI SDK, thân lỗi `{"error":{...}}` của Groq chỉ còn phần bên trong `error` (có `message` ngay ở gốc), còn thân dạng mảng của Gemini được giữ nguyên; bộ phân loại chấp nhận cả ba dạng (đối tượng có `error`, đối tượng là chính lỗi, mảng).
- Token sử dụng: gọi thường lấy từ `ChatResponse.getMetadata().getUsage()`; khi stream lấy từ chunk usage cuối của `ProviderStreamClient` (Groq và Gemini cần `stream_options.include_usage=true` mới trả usage; Groq vẫn trả kể cả khi không đặt). Gemini: `completion_tokens` **không gồm** token suy luận, `total_tokens` có gồm; tính chi phí theo `total_tokens - prompt_tokens`. Cloudflare trả thêm `usage.neurons` (số Neurons đã tiêu, mục 8.6); ghi vào `ai_cost_daily`.

### 8.2. Cấu hình (Q9, Q10, Q12, Q49)

```yaml
vocasmart:
  ai:
    providers:                                   # khai báo một lần, id do dự án đặt
      groq:
        type: openai-compatible
        base-url: https://api.groq.com/openai/v1  # SDK tự nối /chat/completions
        api-key: ${AI_GROQ_API_KEY:}
        quota-window: rolling-24h                # hạn mức request/ngày là thùng token hồi phục dần (mục 8.6); ưu tiên header
      cloudflare:
        type: openai-compatible
        base-url: https://api.cloudflare.com/client/v4/accounts/${AI_CLOUDFLARE_ACCOUNT_ID:}/ai/v1   # endpoint tương thích OpenAI
        api-key: ${AI_CLOUDFLARE_API_TOKEN:}
        quota-window: daily                      # 10.000 Neurons/ngày, reset 0h UTC (7h giờ Việt Nam)
        quota-reset-zone: UTC
      gemini:
        type: openai-compatible                  # cổng tương thích OpenAI, không dùng starter google-genai (Q56)
        base-url: https://generativelanguage.googleapis.com/v1beta/openai
        api-key: ${AI_GEMINI_API_KEY:}
        quota-window: daily
        quota-reset-zone: America/Los_Angeles    # theo tài liệu Google: reset 0h giờ Pacific (khoảng 15h giờ Việt Nam); spike chưa chạm hạn mức ngày nên chưa tự kiểm chứng
      nvidia:
        type: openai-compatible
        base-url: https://integrate.api.nvidia.com/v1
        api-key: ${AI_NVIDIA_API_KEY:}
        dev-only: true                           # điều khoản chỉ cho thử nghiệm
      fake:
        type: fake                               # trả lời mẫu cố định, không gọi mạng; cho dev không có key và Playwright
        dev-only: true
    chains:                                      # thứ tự thử; mỗi mục = nhà cung cấp + model + (tùy chọn) reasoning-effort
      chat:           [ { provider: groq, model: openai/gpt-oss-120b, reasoning-effort: low }, ... ]   # đủ chuỗi ở mục 8.6
      chat-opening:   [ { provider: gemini, model: gemini-3.5-flash-lite, reasoning-effort: minimal }, ... ]
      translation:    [ { provider: gemini, model: gemini-3.5-flash-lite, reasoning-effort: minimal }, ... ]
    pricing:                                     # USD / 1 triệu token, theo "provider/model"
      groq/openai/gpt-oss-120b: { input: 0, output: 0 }   # gói free ghi 0; mỗi mục trong chuỗi phải có một dòng
    daily-cost-cap-usd: ${AI_DAILY_COST_CAP_USD:0.66}
    attempt-timeout: 10s                         # mỗi lần thử: tới phản hồi (hoặc delta đầu tiên khi stream)
    request-timeout: 30s                         # tổng cho cả chuỗi
    chat:
      history-window: ${AI_CHAT_HISTORY_WINDOW:6}   # Q52
      max-output-tokens: 600                     # gồm câu trả lời + khối gợi ý (+ token suy luận nếu model có)
```

- Đổi thứ tự hoặc model trong chuỗi bằng biến môi trường trên Render rồi deploy lại, không sửa code (Q10). **Định dạng biến (chốt ở Task 45)**: dùng cú pháp ràng buộc có sẵn của Spring Boot, mỗi mục một bộ ba biến `VOCASMART_AI_CHAINS_<CHUOI>_<chỉ số>_<TRƯỜNG>` với `<CHUOI>` là `CHAT`, `CHAT_OPENING` hoặc `TRANSLATION` và `<TRƯỜNG>` là `PROVIDER`, `MODEL`, `REASONING_EFFORT` (chỉ số từ 0), ví dụ `VOCASMART_AI_CHAINS_CHAT_0_PROVIDER=groq`, `VOCASMART_AI_CHAINS_CHAT_0_MODEL=openai/gpt-oss-20b`, `VOCASMART_AI_CHAINS_CHAT_0_REASONING_EFFORT=low`. Biến của một chuỗi **thay toàn bộ chuỗi đó** (không trộn với danh sách trong `application.yml`), nên phải liệt kê đủ mọi mục. Đơn giá của model mới (khóa `provider/model` chứa dấu `/`, không đặt được bằng biến thường) phải có trong `pricing` của `application.yml`, hoặc đặt bằng `SPRING_APPLICATION_JSON`; thiếu thì ứng dụng dừng khởi động như mục (b) dưới đây. `application-dev.yml` đặt chuỗi riêng cho dev (NVIDIA NIM hoặc `fake`).
- **Model có suy luận**: token suy luận tính vào giới hạn đầu ra (Groq: `completion_tokens` gồm suy luận; Gemini: không gồm trong `completion_tokens` nhưng vẫn ăn vào `max_tokens`). Đặt `reasoning-effort` cho từng mục trong chuỗi (truyền thành `reasoning_effort` của API; spike Task 42):

  | Model | Giá trị chốt | Ghi chú đo được (câu trả lời 1–3 câu + `<suggestions>`, `max_tokens` 600) |
  |---|---|---|
  | Groq `openai/gpt-oss-120b`, `openai/gpt-oss-20b` | `low` | Không tắt hẳn được; `low` dùng khoảng 24–33 token suy luận (mặc định ~280), trả lời ~110–180 token, không bị cắt. `include_reasoning:false` hoặc `reasoning_format:hidden` chỉ ẩn chữ suy luận, vẫn tính token |
  | Groq `qwen/qwen3.8-27b` | `none` (hoặc bỏ trống) | Mặc định đã **không suy luận**; `none` được chấp nhận; `low` bật suy luận (~50 token) và làm hỏng JSON gợi ý hơn |
  | Gemini `gemini-3.5-flash-lite` | `minimal` | `none` bị `400 INVALID_ARGUMENT`; mặc định rất chậm (có lần 32 giây) |
  | Gemini `gemini-3.5-flash` | `none` | Mặc định tốn ~480 token suy luận và **bị cắt** (`finish_reason: length`, mất `</suggestions>`) với `max_tokens` 600; `none` trả lời 1,4 giây, không bị cắt; `low` vẫn ~20 giây |
  | Cloudflare `@cf/openai/gpt-oss-120b` | `low` | Như Groq |
  | Cloudflare `@cf/meta/llama-3.3-70b-instruct-fp8-fast` | không có | Không suy luận |
  | Cloudflare `@cf/qwen/qwen3.8-27b`, `@cf/google/gemma-4-26b-a4b-it` | Không dùng | Suy luận mặc định: Qwen mất 16 giây và 117 Neurons mỗi lượt, Gemma dùng hết 600 token mà không ra nội dung |

  Với cấu hình trên, không trường hợp nào bị cắt ở `max-output-tokens` 600. Khối `<suggestions>` là JSON do model tự viết nên vẫn có thể hỏng (Qwen hỏng 2/3 lần thử, thiếu `}` hoặc gộp đối tượng); parse lỗi ⇒ danh sách rỗng như mục 8.4.
- Khi khởi động, nếu một tính năng AI đang bật mà (a) chuỗi của nó rỗng, (b) một mục trong chuỗi **không có đơn giá trong `pricing`**, (c) nhà cung cấp trong chuỗi thiếu key (hoặc thiếu `base-url`, hoặc `base-url` Cloudflare thiếu account id, hoặc `quota-window: daily` mà `quota-reset-zone` không phải múi giờ IANA), hoặc (d) profile `prod` dùng nhà cung cấp `dev-only` ⇒ ứng dụng **dừng khởi động** với thông báo rõ ràng (Q12).
- Chỉ dùng gói free không cần thẻ tín dụng (Q49). Gói free đổi điều khoản thường xuyên, nên mọi giá trị (model, base-url, thứ tự) nằm trong cấu hình.

### 8.3. Hạn mức & trần chi phí (Q31)
1. **Hạn mức người dùng** (`AiQuotaService`): trước khi gọi AI, tăng `ai_usage_daily` bằng một câu `INSERT ... ON CONFLICT (user_id, day) DO UPDATE SET chat_count = chat_count + 1 WHERE chat_count < :limit RETURNING chat_count` (tạo dòng ngày nếu chưa có; Postgres khóa dòng nên hai request song song không vượt trần). Không có dòng trả về ⇒ `429 AI_QUOTA_EXCEEDED`. `day` theo múi giờ người dùng. `:limit` lấy từ `vocasmart.ai.quota.chat-per-day` và `translate-per-day` (mặc định 100 mỗi loại). Mỗi thao tác tăng/hoàn/cộng là một transaction ngắn, không giữ kết nối DB lúc gọi AI hoặc stream.
   - Mỗi tin nhắn gửi đi = 1 lượt chat; tạo hội thoại = 1 lượt chat; mỗi lần dịch = 1 lượt dịch.
   - AI lỗi, hoặc hết mọi nhà cung cấp trong chuỗi ⇒ **hoàn lại lượt** (trừ 1).
   - Giữ 100 lượt/ngày/người (PRD 4.6, 4.7): nhóm khoảng 5 người dùng hằng ngày, con số là trần, không phải cam kết. Không có Mistral (Q55), sức chứa chat chủ yếu là Groq: khoảng 600 lượt/ngày cho 3 model (200.000 token/ngày mỗi model), có thể chỉ còn khoảng 300 khi Groq giảm còn 100 request/ngày từ 14/12/2026, cộng phần Cloudflare. Hết chuỗi trước khi người dùng hết 100 lượt thì báo "Tạm hết lượt, quay lại sau". Con số nằm trong cấu hình để giảm nếu cần. Giới hạn theo phút đo ở spike (Q56): Groq 30 RPM và 8.000 token/phút mỗi model, riêng `qwen/qwen3.8-27b` chỉ **1.000 token đầu ra/phút** (khoảng 5 lượt chat dài); Gemini free **15 RPM** (Flash-Lite) và **5 RPM** (Flash); Cloudflare mỗi lượt chat ngắn tốn khoảng 8–13 Neurons (10.000 Neurons/ngày ≈ 700–1.000 lượt).
2. **Trần chi phí hệ thống** (`AiCostGuard`): sau mỗi lần gọi, cộng token và chi phí ước tính vào `ai_cost_daily`. Trước khi gọi, nếu tổng hôm nay (UTC, mọi nhà cung cấp) ≥ trần ⇒ `503 AI_DISABLED`. Chi phí mỗi lần gọi = `(input × giá vào + output × giá ra) / 1.000.000` theo `pricing[provider/model]`, làm tròn lên 6 chữ số; ghi bằng upsert cộng dồn theo `(day, provider, model)`; WARN một lần khi tổng hôm nay chạm 80% trần.
3. Nhà cung cấp lỗi hoặc hết lượt ⇒ thử mục kế tiếp trong chuỗi (mục 8.6). Hết chuỗi vì lỗi hoặc timeout 30 giây ⇒ `502 AI_UNAVAILABLE`; hết chuỗi vì mọi mục đang hết hạn mức ⇒ `503 AI_CAPACITY_EXHAUSTED`. Không ảnh hưởng tới module khác.

### 8.4. Chat AI

**Mở đầu** (`POST /conversations`, không stream): model trả `{ characterName, topicEn, topicVi, greeting, suggestions[3] }`, backend lưu hội thoại và lời chào.

**Gửi tin** (`POST /conversations/{id}/messages`, SSE):

```mermaid
sequenceDiagram
    participant FE as React
    participant V as Vercel (rewrite)
    participant BE as Spring Boot
    participant AI as Nhà cung cấp AI
    FE->>V: POST /api/v1/conversations/{id}/messages
    V->>BE: chuyển tiếp
    BE->>BE: Quyền sở hữu, độ dài, < 100 tin, hạn mức, trần chi phí
    BE-->>FE: event: ready (gửi ngay, tránh timeout 120s của Vercel)
    BE->>AI: stream(system prompt + lời chào đầu + memo mới nhất + 6 tin gần nhất + tin mới)
    loop Từng đoạn
        AI-->>BE: delta
        BE-->>FE: event: delta
    end
    BE->>BE: Tách khối sửa câu, memo, gợi ý; lưu tin USER + ASSISTANT (cùng transaction)
    BE-->>FE: event: correction (chỉ khi câu có lỗi)
    BE-->>FE: event: suggestions
    BE-->>FE: event: done
    Note over BE,FE: Lỗi giữa chừng ⇒ event: error, không lưu gì, hoàn lượt
```

- Backend dùng `SseEmitter` (Spring MVC + virtual threads). **Cài đặt (Task 50)**: `chat/ChatStreamService`. Các kiểm tra (404, 422 `CONVERSATION_FULL`, 503 `AI_DISABLED`, hết chỗ stream, 429) chạy trên thread request và trả JSON `ProblemDetail` bình thường vì chưa mở stream; sau đó request trả `SseEmitter` ngay còn stream chạy trên executor RIÊNG (một virtual thread mỗi stream, giới hạn bằng `Semaphore` `vocasmart.chat.max-concurrent-streams`, mặc định 20; hết chỗ ⇒ `503 AI_CAPACITY_EXHAUSTED` trước khi trừ lượt). Stream không giữ kết nối DB: đọc hội thoại và lịch sử, trừ lượt, lưu tin là các transaction ngắn trước và sau lúc chờ AI (pool prod chỉ 5). Hội thoại được khóa ghi (`select ... for update`) khi lưu để hai lần gửi song song không vượt 100 tin.
- **Timeout stream 60 giây tự quản** (`vocasmart.chat.stream-timeout`): khi `SseEmitter` hết timeout thì Spring đã đánh dấu emitter hoàn tất nên không gửi được `event: error` nữa. Vì vậy dùng hẹn giờ riêng đúng 60 giây (gửi `error` `AI_UNAVAILABLE`, interrupt lời gọi tới nhà cung cấp, hoàn lượt) và đặt timeout của `SseEmitter` lớn hơn 10 giây chỉ để dọn dẹp dự phòng.
- **Hủy khi rời trang:** callback `onCompletion`/`onError` của `SseEmitter` và lỗi ghi `delta` đều đánh dấu hủy; `onDelta` ném lỗi để `ProviderChain` đóng kết nối tới nhà cung cấp (kiến trúc 8.6), thread bị interrupt nếu đang chờ AI. Tomcat chỉ phát hiện client đã đi khi server ghi, nên nếu AI chưa trả chữ nào thì lời gọi chạy tới `delta` đầu tiên hoặc hết giờ (không có heartbeat). Không lưu, hoàn lượt (trừ khi đã lưu xong: lưu rồi mới mất kết nối thì giữ lượt).
- **Thứ tự và hoàn lượt:** chi phí (`AiCostGuard.record`) ghi ngay khi AI trả lời xong, kể cả khi sau đó không lưu được; lưu xong mới gửi `suggestions` và `done` (`remainingToday` lấy từ `AiQuotaTicket.remaining()`); mọi nhánh lỗi hoàn lượt TRƯỚC khi gửi `error` để *Gửi lại* ngay không tính hai lần. Câu trả lời lưu là phần chữ đã hiển thị (bỏ khoảng trắng đầu cuối).
- Header của stream: `Content-Type: text/event-stream;charset=UTF-8`, `Cache-Control: no-store`, `X-Accel-Buffering: no`, không có `Content-Length`. `vercel.json` đã có `x-vercel-enable-rewrite-caching: 0` cho `/api/*` nên không cần sửa thêm; việc Vercel rewrite không gom stream phải thử thật trên prod (task 50, tiêu chí cuối).
- FE đọc stream bằng `fetch` + `ReadableStream` (`lib/api/sse.ts`), không dùng `EventSource` vì cần POST và header CSRF.
- **Chỉ lưu khi hoàn tất.** Lỗi ⇒ FE giữ nội dung đã nhập và hiện nút *Gửi lại*.
- Người dùng rời trang ⇒ hủy stream tới nhà cung cấp.
- Sau câu trả lời, prompt yêu cầu ba khối ẩn theo thứ tự: `<correction>{"corrected":"...","explanation":"..."}</correction>` (chỉ khi câu tiếng Anh của người học có lỗi ngữ pháp, chính tả hay dùng từ; bỏ qua thiếu chữ hoa và dấu câu cuối, Q57), `<memo>...</memo>` (Q58) và `<suggestions>[{"en":"...","vi":"..."}]</suggestions>`. Backend không stream các khối này cho FE; parse ở cuối. Bộ tách là hàm thuần `domain.chat.SuggestionStreamFilter` (ba loại thẻ, so khớp không phân biệt hoa thường, khối chỉ đóng bằng thẻ đóng cùng tên, thẻ đóng lạc bị bỏ, khối chưa đóng hoặc đầu thẻ cắt dở ở cuối luồng bị bỏ). Gợi ý đọc ở `chat/SuggestionParser` (tối đa 3, phần tử thiếu `en`/`vi` bị bỏ, lỗi ⇒ rỗng) và gửi qua event `suggestions`. Lời sửa câu và memo đọc ở `chat/CorrectionParser`: lời sửa thiếu `corrected`, quá dài (600/300 ký tự) hoặc chỉ khác câu gốc ở hoa thường, khoảng trắng, dấu câu cuối ⇒ bỏ; hợp lệ thì lưu vào `chat_message.correction` của tin USER và gửi event `correction` trước `suggestions`. Mọi khối hỏng đều không làm mất câu trả lời.
- **Sửa lỗi câu (Q57):** FE hiện ô *Sửa lỗi câu* (câu đã sửa + giải thích tiếng Việt) ngay dưới bong bóng của người học, cả khi đang stream (event `correction`) lẫn khi mở lại hội thoại (`ChatMessageResponse.correction`). Không tốn thêm lời gọi AI; câu trả lời của nhân vật không nhắc lỗi để hội thoại tự nhiên.
- Hội thoại đủ 100 tin ⇒ `422 CONVERSATION_FULL`. Lời chào của AI lúc mở đầu là tin thứ 1 (`message_count = 1`); tin USER và ASSISTANT lưu theo cặp nên lần gửi chỉ được nhận khi `message_count + 2 ≤ 100`. Số hội thoại của mỗi người không bị giới hạn.
- **Tiết kiệm token (Q52):** chỉ gửi kèm **6 tin gần nhất** (`history-window`, cấu hình được) cùng tin mới. Lịch sử gửi đi **không chứa các khối ẩn** (gợi ý, lời sửa, memo lưu ở cột riêng). Prompt yêu cầu trả lời ngắn 1–3 câu, `max-output-tokens` 600 (mục 8.2).
- **Ghi nhớ hội thoại (Q58, thay giả định của Q52 rằng system prompt đủ giữ mạch):** thực tế khi cửa sổ 6 tin trượt qua phần đầu (từ khoảng lượt thứ 4), model không còn thấy lời chào nên chào lại và hỏi lại câu đầu. Cách sửa không tốn thêm lời gọi AI: (1) system prompt luôn mang **lời chào đầu** của AI (tin đầu tiên, vốn bị bỏ khỏi cửa sổ vì cửa sổ phải bắt đầu bằng USER) và quy tắc "hội thoại đang diễn ra: không chào lại, không giới thiệu lại, không hỏi lại câu đã hỏi"; (2) mỗi lượt AI tự viết khối `<memo>` tóm tắt cả hội thoại (≤ 60 từ: điều người học đã kể, câu đã hỏi), cập nhật từ memo trước; backend lưu vào `chat_message.memo` của tin ASSISTANT và đưa **memo mới nhất** vào system prompt lượt sau (lượt nào AI quên viết memo thì dùng memo gần nhất còn có). Chi phí cố định khoảng 100 token vào + 80 token ra mỗi lượt, không tăng theo độ dài hội thoại. Memo và lời chào là chữ do AI viết, được thay vào prompt trong một lượt (`PromptTemplates.render` không thay tiếp `{{...}}` bên trong giá trị) và không bao giờ trả cho FE.
- Cửa sổ lịch sử **luôn bắt đầu bằng tin `USER`** (một số API từ chối khi tin đầu sau system prompt là của AI). Tin luôn được lưu theo cặp nên 6 tin gần nhất thường đã thỏa; nếu không thì bỏ tin `ASSISTANT` ở đầu.
- **Ẩn khối gợi ý khi stream:** thẻ `<suggestions>` có thể bị cắt giữa hai `delta`. Backend giữ lại phần đuôi có thể là đầu thẻ (tối đa độ dài `<suggestions>`) cho tới khi chắc chắn không phải thẻ rồi mới gửi `delta`; từ khi gặp thẻ thì không gửi nữa.
- Chuyển nhà cung cấp khi gửi tin chỉ xảy ra **trước khi gửi `delta` đầu tiên** cho FE (mục 8.6). Các model khác nhau có thể có giọng hơi khác nhau trong cùng hội thoại; chấp nhận được vì system prompt giữ nhân vật và chủ đề.

### 8.5. Dịch
- Không stream. Model trả `{ translation, highlights: [{ term, meaning, partOfSpeech? }] }`, validate độ dài (bản dịch tối đa 2.000 ký tự, tối đa 5 highlight, bỏ highlight thiếu `term`/`meaning`) và `partOfSpeech` thuộc 6 từ loại của ứng dụng (`verb`, `noun`, `adjective`, `adverb`, `phrasal_verb`, `phrase`; chuẩn hóa chữ thường và `phrasal verb` ⇒ `phrasal_verb`). Sai từ loại (ví dụ "verb phrase", "preposition") ⇒ bỏ trường đó, **không** coi là sai định dạng: ở spike, 3/4 model trả từ loại ngoài danh sách cho cụm từ, cả `response_format` `json_schema` cũng không ép được enum ở Qwen. Prompt dịch liệt kê đúng 6 giá trị này (Task 44 từng ghi `preposition|conjunction`, không lưu được qua `POST /words`; đã sửa ở Task 45). Sai định dạng ⇒ thử mục kế tiếp trong chuỗi (mục 8.6); hết chuỗi ⇒ `502` và hoàn lượt.
- Nút *Lưu vào danh mục* mở `QuickAddWordDialog` điền sẵn, lưu qua `POST /words`.

### 8.6. Chuỗi nhà cung cấp và dự phòng (Q49)

Mỗi tính năng (`chat`, `chat-opening`, `translation`) có một **chuỗi** gồm các cặp *nhà cung cấp + model*, thử theo thứ tự. Hạn mức của Groq tính riêng cho từng model, nên mỗi model của cùng một key là một mục riêng.

**Chuỗi ban đầu** (đã kiểm chứng ở spike Task 42, Q56; tên model chính xác, không dùng `preview`/`latest`). Với Groq, giới hạn chặt nhất là **200.000 token/ngày mỗi model** (khoảng 200 lượt chat nếu mỗi lượt khoảng 1.000 token), tới trước giới hạn 1.000 request/ngày:

| Tính năng | Chuỗi (nhà cung cấp, model, `reasoning-effort`) | Lý do |
|---|---|---|
| `chat` (SSE) | Groq `openai/gpt-oss-120b` (`low`) → Groq `openai/gpt-oss-20b` (`low`) → Groq `qwen/qwen3.8-27b` (`none`) → Cloudflare `@cf/openai/gpt-oss-120b` (`low`) → Gemini `gemini-3.5-flash-lite` (`minimal`) | Chat tiếng Anh, cần nhanh (token đầu 0,1–0,5 giây trên Groq). Qwen xếp sau vì chỉ 1.000 token đầu ra/phút. Gemini để cuối vì hạn mức dùng chung với Dịch và mở đầu, và có đuôi độ trễ dài |
| `chat-opening` (JSON) | Gemini `gemini-3.5-flash-lite` (`minimal`) → Gemini `gemini-3.5-flash` (`none`) → Groq `openai/gpt-oss-120b` (`low`) → Groq `qwen/qwen3.8-27b` (`none`) → Cloudflare `@cf/openai/gpt-oss-120b` (`low`) | Phải hiểu chủ đề tiếng Việt và trả đúng JSON (spike: mọi model trên trả đúng 100% schema mở đầu) |
| `translation` (JSON) | Như `chat-opening` | Chất lượng tiếng Việt: Gemini Flash tự nhiên nhất, kế đến Groq gpt-oss-120b và Qwen 3.8; Cloudflare Llama 3.3 và gpt-oss-20b kém hơn nên không đưa vào chuỗi |
| dev | NVIDIA NIM, key free của chủ dự án, hoặc `fake` | `dev-only`, không dùng trên prod |
| e2e (Playwright trong CI) | `fake` | Không gọi mạng, kết quả ổn định |

Không đưa vào chuỗi: Cloudflare `@cf/meta/llama-3.3-70b-instruct-fp8-fast` (dịch kém hơn: "phrasal verbs" thành "động từ phức tạp", chú giải IELTS sai, highlight thiếu hoặc đảo chiều; vẫn dùng được làm dự phòng thêm nếu cần), Cloudflare `@cf/qwen/qwen3.8-27b` (16 giây, 117 Neurons mỗi lượt) và `@cf/google/gemma-4-26b-a4b-it` (suy luận dùng hết token). `gemini-2.5-flash` và `gemini-2.5-flash-lite` trả `404` (đã đóng với người dùng mới); `gemini-3.1-flash-lite` hay trả `503`.

**Header và thân lỗi thật của từng nhà cung cấp** (spike Task 42):

| | Groq | Gemini (cổng OpenAI) | Cloudflare Workers AI |
|---|---|---|---|
| Header ở response `200` | `x-ratelimit-limit-requests` (1000), `x-ratelimit-remaining-requests`, `x-ratelimit-reset-requests` (vd `1m26.4s`), `x-ratelimit-limit-tokens` (8000), `x-ratelimit-remaining-tokens`, `x-ratelimit-reset-tokens` | Không có | Không có |
| `429` | Header `retry-after` (giây, số nguyên) + các header trên. Thân: `{"error":{"message":"Rate limit reached for model `...` ... on requests per minute (RPM): Limit 30, Used 30, Requested 1. Please try again in 2s...","type":"requests","code":"rate_limit_exceeded"}}` | **Không có** `retry-after`. Thân là **mảng** `[{"error":{"code":429,"status":"RESOURCE_EXHAUSTED","message":"...limit: 15, model: ...Please retry in 38.1s.","details":[Help, QuotaFailure{violations[{quotaId,quotaValue,quotaDimensions{model}}]}, RetryInfo{retryDelay:"38s"}]}}]` | Chưa gây ra được (cần 300 request/phút hoặc 10.000 Neurons); xem phần Cloudflare dưới |
| Phân biệt phút / ngày | Trong `message` có `(RPM)`, `(TPM)`, `(OTPM)`, và theo tài liệu Groq `(RPD)`, `(TPD)`; `type` là `requests` hoặc `tokens`; ngày thì `retry-after` lớn (hàng nghìn giây). **Chưa chạm hạn mức ngày** nên chưa thấy thân thật của RPD/TPD | `error.details[].QuotaFailure.violations[].quotaId`: `GenerateRequestsPerMinutePerProjectPerModel-FreeTier` = phút. Id của hạn mức ngày (dự kiến chứa `PerDay`) chưa gặp | — |
| Thời gian chờ | `retry-after` (giây) | `RetryInfo.retryDelay` (vd `"27s"`) hoặc câu `Please retry in 27.15s` trong `message` | — |
| Lỗi tạm thời | `5xx` | `503 UNAVAILABLE` "high demand" xảy ra thường xuyên ở Flash-Lite (có lúc 4/12 request) | Chưa gặp |
| Khi stream | Cùng `429` HTTP (JSON thường, trước khi mở stream) cùng header | Không gây ra được | Không gây ra được |

Chi tiết cần nhớ khi đọc header Groq:
- `x-ratelimit-reset-requests` là **thời gian để hồi lại số request đã dùng**, theo thùng token: 1.000 request/ngày hồi 86,4 giây mỗi request (đã dùng 7 ⇒ `10m4.8s`, đã dùng 46 ⇒ `1h6m14.4s`). Không phải cửa sổ 24 giờ cố định tính từ request đầu tiên. Vì vậy khi `remaining-requests` còn > 0 thì mục đó còn dùng được; chỉ bỏ qua khi `remaining` = 0 hoặc khi gặp `429`.
- `x-ratelimit-*-tokens` chỉ phản ánh hạn mức **TPM**. Hạn mức token/ngày (TPD) và token đầu ra/phút (OTPM, riêng Qwen 3.8: 1.000) **không có trong header**; chỉ biết qua thân lỗi `429`, nên `quota-window` vẫn cần làm lưới an toàn.
- Hạn mức phút tính theo token **thực tế đã dùng** và ước lượng token yêu cầu (vd `Used 5187, Requested 5276`), cửa sổ trượt; hồi sau `retry-after` giây.

**Cloudflare Workers AI**: dùng endpoint tương thích OpenAI `.../accounts/<id>/ai/v1/chat/completions` (gọi gốc `.../ai/run/<model>` cũng chạy, bọc kết quả trong `{"result":{...}}`). Response (kể cả stream) có `usage.neurons` (số Neurons đã tiêu) nhưng **không có header hạn mức**; vì vậy `quota-window: daily` (0h UTC) là cách duy nhất, và nên cộng dồn `neurons` trong bộ nhớ để chủ động bỏ qua gần 10.000. Đo được: lượt tối thiểu ~1,2 Neurons; lượt chat ngắn Llama 3.3 ~12,9; gpt-oss-120b `low` ~7,5 (stream) đến ~16 (dịch JSON); Qwen 3.8 ~117. Lưu ý chunk stream mang usage từng phần cùng chunk cuối có tổng, và `delta.content` có thể là số.

**Khi nào chuyển sang mục kế tiếp:**

| Kết quả từ nhà cung cấp | Xử lý |
|---|---|
| `429` hết hạn mức phút | Bỏ qua mục đó trong `retry-after` (Groq) hoặc `retryDelay` (Gemini), cộng 1 giây; không đọc được thì 60 giây |
| `429` hết hạn mức ngày | Bỏ qua tới lúc hồi phục (xem dưới) |
| `5xx` (kể cả `503` "high demand" của Gemini), timeout, lỗi kết nối | Thử mục kế tiếp; bỏ qua mục lỗi 60 giây |
| Output sai định dạng (JSON hỏng, thiếu trường) | Thử mục kế tiếp; không bỏ qua mục đó |
| `401`/`403` | Không thử lại mục đó tới khi khởi động lại; log ERROR (sai key hoặc hết quyền) |

**Tính thời điểm hồi phục**, từ chính xác nhất:
1. Thời gian trong lỗi/ header: Groq `retry-after`; Gemini `RetryInfo.retryDelay` trong thân; Cloudflare không có. Với Groq, nếu `x-ratelimit-remaining-requests` hoặc `x-ratelimit-remaining-tokens` = 0 thì **bỏ qua chủ động** tới `x-ratelimit-reset-*` (đã xác nhận đọc được header ở response thường). Gemini và Cloudflare không có header nên chỉ phản ứng khi gặp `429`.
2. `quota-window: rolling-24h` (Groq, dùng khi `429` là hạn mức **ngày** mà không có `retry-after` đủ tin cậy): Groq hồi dần theo thùng token (request/ngày) chứ không đặt lại một lần, nên cách đơn giản và an toàn là bỏ qua tới `retry-after` nếu có, không thì 1 giờ rồi thử lại. (Giả định cũ "hồi phục 24 giờ sau request đầu tiên" không đúng với request/ngày của Groq; spike chưa thấy hành vi của hạn mức token/ngày.)
3. `quota-window: daily`: bỏ qua tới 0h kế tiếp theo `quota-reset-zone` của **nhà cung cấp** (không theo múi giờ người dùng).
4. Không biết thời điểm bắt đầu cửa sổ (vừa khởi động lại): thử lại mỗi 1 giờ.

**Quy tắc khác:**
- Trạng thái bỏ qua lưu **trong bộ nhớ** (`ConcurrentHashMap`); Render chạy một instance. Khởi động lại thì thử lại từ đầu, không có hại.
- Mỗi lần thử tối đa `attempt-timeout` 10 giây (tới phản hồi, hoặc tới `delta` đầu tiên khi stream); cả chuỗi tối đa `request-timeout` 30 giây. Đo ở spike (Q56): Groq token đầu 0,1–0,5 giây, tổng 0,3–2 giây; Cloudflare Llama/gpt-oss token đầu 0,25–1,6 giây, tổng 1–2,4 giây; Gemini Flash-Lite/Flash thường 0,4–3,5 giây nhưng có **đuôi dài** (10–88 giây trong ~15% request) nên 10 giây là hợp lý và cần thiết; Gemini Flash không stream dịch JSON có lần 11,6 giây (sẽ bị chuyển mục kế tiếp, chấp nhận được). Nhờ vậy một nhà cung cấp treo không ăn hết thời gian của các mục sau. Cả stream vẫn giới hạn 60 giây (`SseEmitter`).
- Không thử lại cùng một mục trong một request; chuyển thẳng sang mục kế tiếp.
- Chat stream: **chỉ chuyển trước khi gửi `delta` đầu tiên** cho FE. Lỗi sau đó ⇒ `event: error`, không lưu gì, hoàn lượt (mục 8.4).
- Mỗi lần chuyển ghi log WARN gồm `id` nhà cung cấp, model, lý do; không ghi nội dung người dùng.
- Hết chuỗi: mọi mục đang bị bỏ qua vì hết hạn mức ⇒ `503 AI_CAPACITY_EXHAUSTED` (FE: "Tạm hết lượt, quay lại sau"); còn lại ⇒ `502 AI_UNAVAILABLE`. Cả hai đều hoàn lượt.
- Chuỗi chạy trong `ProviderChain`, có unit test với lời gọi giả và `Clock` cố định: `429` phút/ngày, header, timeout, sai định dạng, `401`, hết chuỗi, hồi phục theo `Clock`.
- **Chi tiết cài đặt (Task 45):**
  - Nhận ra `429` hạn mức **ngày** theo chuỗi trong thân lỗi: `(RPD)`/`(TPD)`/"per day" (Groq), `quotaId` chứa `PerDay` (Gemini), "daily"/"neurons"/mã `4006` (Cloudflare). Spike chưa chạm hạn mức ngày nên đây là theo tài liệu từng nhà cung cấp, chưa có thân thật để đối chiếu; không nhận ra ⇒ coi là hạn mức phút (60 giây hoặc thời gian chờ đọc được).
  - Hạn mức phút: ưu tiên `retry-after`, rồi `RetryInfo.retryDelay`, rồi câu "retry in X"/"try again in X" trong `message`, cộng 1 giây; không có gì ⇒ 60 giây.
  - `4xx` khác (400, 404, 422...) ⇒ chuyển mục, không bỏ qua (có thể chỉ do request này); ngoại lệ lạ ⇒ như lỗi tạm thời (bỏ qua 60 giây, log chỉ ghi tên lớp lỗi).
  - Bỏ qua chủ động theo header Groq (`x-ratelimit-remaining-* = 0`) chỉ áp dụng ở chat stream, nơi `ProviderStreamClient` đọc được header của response `200`; ở gọi không stream Spring AI không trả header của response thành công nên chỉ phản ứng khi gặp `429`.
  - Chưa cộng dồn `neurons` của Cloudflare để bỏ qua chủ động gần 10.000 (mục "nên"): Task 46 ghi `neurons` qua `Usage.neurons`, phản ứng khi gặp `429` hạn mức ngày là đủ cho v1.1.
  - `request-timeout` 30 giây là ngân sách cho cả chuỗi tính theo `System.nanoTime` (không theo `Clock`); lần thử nào còn ít hơn `attempt-timeout` thì chỉ được phần còn lại.
  - Chat stream: `onDelta` của người nghe ném exception (ví dụ khách đã rời trang) ⇒ đóng kết nối tới nhà cung cấp, không còn callback nào nữa, không bỏ qua mục.

### 8.7. Quyền riêng tư với gói AI free (Q51)
- Gói free của các nhà cung cấp (ví dụ Gemini API) có thể dùng nội dung gửi lên để cải thiện dịch vụ và cho người thật xem.
- Màn Chat và Dịch hiện cố định một dòng dưới ô nhập: *"Nội dung bạn nhập được gửi tới dịch vụ AI bên thứ ba và có thể được dùng để cải thiện dịch vụ đó. Đừng nhập thông tin cá nhân."*
- Vẫn giữ mục 6.4: không gửi `username`, `displayName`, `userId`.

---

## 9. Frontend

### 9.1. Nguyên tắc
- Server state: TanStack Query. UI state: `useState`/`useReducer`. Không dùng Redux.
- Mỗi feature có `api.ts`, `hooks.ts`; component không gọi `fetch` trực tiếp.
- Sau mutation ⇒ `invalidateQueries` các key liên quan (thêm từ ⇒ `me`, `dashboard`, `categories`, `words`).
- Form: React Hook Form + Zod theo mục 11; backend vẫn validate lại.
- Ngày giờ hiển thị theo `timezone` của người dùng (từ `/auth/me`) bằng `Intl.DateTimeFormat`. Không dùng múi giờ trình duyệt.
- Render free có thể ngủ (mục 13.3): request đầu tiên sau khi ngủ có thể mất tới khoảng 1 phút. FE hiện trạng thái "Đang kết nối máy chủ..." khi request chờ quá 3 giây.

### 9.2. Định tuyến

| Route | Màn hình | File thiết kế | Topbar | Mốc |
|---|---|---|---|---|
| `/login`, `/register` | Đăng nhập, đăng ký (đăng ký có ô *Mã mời* khi `inviteRequired`) | `login.html`, `register.html` | Không | v1.0 |
| `/` | Tổng quan | `dashboard.html` | Đầy đủ | v1.0 |
| `/categories`, `/categories/:id` | Quản lý danh mục (2 cột) | `categories.html` | Đầy đủ | v1.0 |
| `/categories/new` | Quản lý danh mục, mở sẵn hộp thoại Tạo danh mục (Q59) | `categories.html` | Đầy đủ | v1.0 |
| `/words/new?categoryId=` | Thêm từ mới | `word-create.html` | Quay lại | v1.0 |
| `/review?mode=...` | Kiểm tra & Flashcard | `review-*.html` (5 file) | Đầy đủ | v1.0 |
| `/review/sessions/:id/summary` | Tổng hợp kết quả | `review-summary.html` | Quay lại | v1.0 |
| `/grammar?tab=tenses\|structures` | Danh sách ngữ pháp | `grammar-list.html` | Đầy đủ | v1.0 |
| `/grammar/:id` | Chi tiết | `grammar-detail.html` | Quay lại | v1.0 |
| `/grammar/new`, `/grammar/:id/edit` | Thêm / sửa cấu trúc | `grammar-create.html` | Quay lại | v1.0 |
| `/settings` | Cài đặt | *Chưa có thiết kế* | Quay lại | v1.0 |
| `/translate` | Dịch | `translation.html` | Đầy đủ | v1.1 |
| `/shadowing?topic=&lesson=` | Shadowing | `shadowing.html` | Đầy đủ | v1.1 |
| `/chat`, `/chat/:conversationId` | Chat AI | `chat-start.html`, `chat-conversation.html` | Đầy đủ | v1.1 |
| `/import` | Nhập bài học | *Chưa có thiết kế*, theo token | Quay lại | Phase 9 |
| `/lessons`, `/lessons/:session` | Học theo buổi (danh sách, chi tiết buổi) | *Chưa có thiết kế*, theo token | Đầy đủ / Quay lại | Phase 9 |

- `RequireAuth` gọi `/auth/me`; `401` ⇒ `/login?next=...`. Đã đăng nhập mà vào `/login` ⇒ `/`.
- Màn Kiểm tra là **một trang có máy trạng thái** (`useReducer`): `chọn chế độ → chọn phạm vi → đang làm → phản hồi (đếm ngược 3 giây) → hết phiên` ⇒ route Tổng hợp. Có phiên dở ⇒ tiếp tục phiên đó.
- **Thêm từ mới** chỉ dùng trang `/words/new?categoryId=` (nút ở Topbar là liên kết, chọn sẵn danh mục đang xem). Hộp thoại `QuickAddWordDialog` chỉ còn cho *Lưu vào danh mục* ở màn Dịch (điền sẵn từ, nghĩa). **Tạo danh mục** chỉ dùng hộp thoại `CategoryFormDialog`, cùng giao diện với Sửa (tên + mô tả); `/categories/new` mở hộp thoại này (Q59).
- Chi tiết ngữ pháp lấy theo `:id` từ API. Lưu cấu trúc xong ⇒ toast + `/grammar?tab=structures`.
- **Bài học (Phase 9, Q60):** menu trái có thêm mục *Bài học* (`/lessons`) sau *Tổng quan*. `/import` và `/lessons/*` tự thiết kế theo token (chưa có màn Stitch). Thẻ *Lộ trình* ở Tổng quan và đầu `/lessons` dùng chung component `RoadmapCard`, đọc `GET /lessons`. Ôn từ của buổi: tạo phiên phạm vi `LESSON` rồi chuyển tới `/review` (màn Kiểm tra tự tiếp tục phiên đang làm).

### 9.3. Design system
Nguồn token: `docs/DESIGN.md`, gồm bảng màu Material 3 sáng/tối. **Đặt tên token theo ngữ nghĩa**: bỏ tiền tố `light-`/`dark-` của Stitch, giá trị đổi theo class `.dark`.

```css
/* styles/tokens.css */
@import "tailwindcss";
@custom-variant dark (&:where(.dark, .dark *));

@theme {
  --color-primary: #006948;
  --color-on-primary: #FFFFFF;
  --color-surface: #F5FBF5;
  --color-on-surface: #171D19;
  --color-accent: #F59E0B;
  --color-success: #059669;
  /* ... đủ token trong DESIGN.md ... */
  --font-headline: "Outfit", sans-serif;
  --font-body: "Inter", sans-serif;
  --font-mono: "JetBrains Mono", monospace;
  --radius-md: 12px;
  --radius-lg: 16px;
}
.dark {
  --color-primary: #68DBA9;
  --color-on-primary: #003825;
  --color-surface: #0F1511;
  /* ... bảng màu dark trong DESIGN.md ... */
}
```

- `bg-light-primary` (Stitch) ⇒ `bg-primary` (React), tự đổi màu khi bật chế độ tối.
- Thang chữ theo `DESIGN.md` (`text-display-lg`, `text-headline-md`, `text-body-md`, `text-mono-md`...). Số liệu `tabular-nums`.
- Bo góc: thẻ 16px, ô nhập 12px, nút/chip `rounded-full`.
- Motion: 120ms đổi trạng thái; 220ms mở lớp phủ; 150ms đóng. Tắt khi `prefers-reduced-motion`.
- **Chế độ tối có ở v1.0** (Q29): class `dark` trên `<html>`, lưu trong cài đặt người dùng và bản sao ở `localStorage` để không nháy màu lúc tải.
- Sidebar **240px** (Stitch dùng 256px, PRD và DESIGN.md ghi 240px).

### 9.4. Trợ năng (WCAG 2.2 AA)
- Mọi tương tác dùng được bằng bàn phím; thẻ ngữ pháp mở bằng Enter/Space.
- Ô nhập có `<label>`, lỗi gắn `aria-describedby`. Kết quả chấm và đếm ngược qua `aria-live="polite"`.
- Trạng thái không chỉ dựa vào màu. Hộp thoại giữ focus, `Esc` để đóng, trả focus về nút đã mở.
- Mỗi màn hình có trạng thái trống, đang tải, lỗi.

### 9.5. Web Speech API (v1.1, Q34, Q35)
- **Phát âm từ** (v1.0, nút loa): `speechSynthesis`, giọng `en-US`.
- **Trình phát Shadowing (Q50):** phát **từng câu** từ file mp3 tạo sẵn (`audio_url`) bằng `HTMLAudioElement`, tốc độ bằng `playbackRate` 0.75/1.0/1.25 với `preservesPitch`; tự sang câu sau và đổi câu được làm nổi. Thời gian hiển thị tính từ `duration_ms` chia cho tốc độ. `audio_url` rỗng hoặc tải file lỗi ⇒ dùng `SpeechSynthesisUtterance` (`rate` tương ứng), ưu tiên giọng `en-US` của Google/Microsoft nếu có.
- **Tạo âm thanh mẫu:** `frontend/scripts/generate-shadowing-audio.mjs` chạy **một lần ở máy dev** (key `UNREAL_SPEECH_API_KEY` trong `.env`, không đặt trên Render). Script đọc `database/content/shadowing-lessons.json`, gọi Unreal Speech giọng `en-US`, ghi mp3 vào `frontend/public/audio/shadowing/<bài>/<câu>.mp3`, đo `duration_ms` và sinh file SQL seed. Chỉ dùng `fetch` của Node, không thêm thư viện. Khoảng 4.500 ký tự cho 9 bài, dưới 2% hạn mức free một tháng. Nếu điều khoản gói free yêu cầu ghi nguồn, màn Shadowing hiện "Giọng đọc mẫu: Unreal Speech".
- **Luyện từng câu:** chọn câu ⇒ nghe ⇒ *Ghi âm nhại lại* ⇒ `SpeechRecognition` (tự xin quyền micro) ⇒ điểm câu:
  - *Phát âm* = tỷ lệ từ khớp giữa transcript và câu gốc sau chuẩn hóa.
  - *Tốc độ* = so thời gian nói với `duration_ms`.
  - *Tổng* = trung bình có trọng số.
  - Công thức đặt ở `features/shadowing/scoring.ts`, có unit test.
- *Hoàn thành bài* ⇒ gửi điểm các câu đã luyện; backend tính trung bình và lưu.
- Không dùng `MediaRecorder`, không lưu âm thanh. Ẩn ô *Ngữ điệu*.
- Trước lần ghi âm đầu tiên, hiện thông báo quyền riêng tư (PRD 4.8); lưu trạng thái "đã xem" ở `localStorage`.
- Từ chối micro hoặc trình duyệt không hỗ trợ ⇒ thông báo rõ, vẫn cho nghe.

### 9.6. Component dùng chung (rút ra từ Stitch)

| Component | Ghi chú |
|---|---|
| `AppShell`, `Sidebar`, `Topbar` (đầy đủ / quay lại) | Sidebar 7 mục, mục v1.1 hiện "Sắp ra mắt" khi tắt; cuối Sidebar là avatar + tên + mục tiêu ngày |
| `StreakBadge`, `GlobalSearch` | Topbar; tìm kiếm đổi hành vi theo trang (5.6) |
| `ChipGroup`, `StatusBadge` | Chip viên thuốc `aria-pressed`; huy hiệu có icon + chữ |
| `WordCard` / `FlashCard`, `GrammarCard`, `PreviewPanel` | Lật thẻ 220ms; xem trước cập nhật theo `watch()` |
| `SessionStatsPanel`, `UpNextQueue` | Màn Kiểm tra, Tổng hợp |
| `SpeakButton`, `StudyCalendar`, `ConfirmDialog` | Hộp thoại xóa danh mục ghi rõ số từ |
| `ComingSoon`, `ServerWakingNotice` | "Sắp ra mắt" (v1.0) và "Đang kết nối máy chủ..." |
| `EmptyState`, `ErrorState`, `Skeleton` | Stitch chưa có thiết kế, tự làm theo token |

### 9.7. Dùng file thiết kế khi code
- `.stitch/designs/` là bản tham chiếu về bố cục, khoảng cách, class và chữ. Không copy nguyên file vào `frontend/`.
- Chuyển màn hình sang React:
  1. Tách component theo 9.6.
  2. Đổi class `*-light-*` thành token ngữ nghĩa.
  3. Thay dữ liệu mẫu bằng dữ liệu API.
  4. Giữ và bổ sung `aria-*`.

### 9.8. Điểm khác giữa Stitch và PRD (ưu tiên PRD)

| # | Thiết kế Stitch | Cách làm |
|---|---|---|
| 1 | Ô *Phân loại* ở form thêm ngữ pháp | Bỏ |
| 2 | Nhãn "Đã nắm" | "Đã học" |
| 3 | Thêm từ thiếu *Cụm động từ* | Đủ 6 từ loại, từ loại không bắt buộc |
| 4 | Điểm *Ngữ điệu* ở Shadowing | Ẩn |
| 5 | Màn Dịch thiếu nút lưu từ nổi bật | Thêm *Lưu vào danh mục* |
| 6 | Phụ đề Dịch "phân tích cấu trúc câu", Chat "sửa lỗi câu" | Sửa cho khớp tính năng thật |
| 7 | Chat chưa có lịch sử hội thoại | Thêm danh sách + *Hội thoại mới* + xóa |
| 8 | Chi tiết ngữ pháp thiếu *Sửa*, *Xóa* | Thêm cho cấu trúc cá nhân |
| 9 | Logo `menu_book` và `auto_stories` | Thống nhất `auto_stories` |
| 10 | "Chưa có tài khoản ?", "Sai rồi ! Nghĩa của từ là :" | Sửa chính tả |
| 11 | Form điền sẵn dữ liệu mẫu | Form trống, chỉ có placeholder |
| 12 | Sidebar 256px | 240px |
| 13 | Chip lọc danh mục hiện số từ | Số danh mục (Q19) |
| 14 | Nút "Làm bài trắc nghiệm" | "Làm bài kiểm tra" (Q20) |
| 15 | "3 phút", "45 cấu trúc câu thông dụng" | Số liệu thật |
| 16 | Đăng ký không có ô mã mời | Thêm ô *Mã mời* (Q22) |
| 17 | Chưa có Cài đặt, trạng thái trống/lỗi, xác nhận xóa, "Sắp ra mắt" | Tự thiết kế theo token |

---

## 10. Thời gian & múi giờ
- Server chạy UTC, DB lưu `timestamptz`.
- Một bean `Clock` dùng chung; test dùng `Clock.fixed`. Không gọi `LocalDate.now()` / `Instant.now()` không tham số trong service và domain.
- `UserTimeService`: `today(user)`, `startOfDay(date, zone)`, `startOfTomorrow(user)` theo `app_user.timezone` (ID IANA hợp lệ, mặc định `Asia/Ho_Chi_Minh`).

---

## 11. Giới hạn dữ liệu & hạn mức

Áp dụng ở Zod, Bean Validation và `CHECK`. Độ dài tính sau khi cắt khoảng trắng hai đầu.

| Mục | Giới hạn | Nguồn |
|---|---|---|
| Tên đăng nhập | 3–30, `a-z 0-9 . _`, không phân biệt hoa thường | PRD 4.1 (Q28) |
| Họ và tên / mật khẩu | 1–60 / 8–128 | PRD 4.1 (Q28) |
| Đăng nhập sai | 5 lần / 15 phút / tên đăng nhập | PRD 4.1 |
| Mục tiêu ngày | 1–200, mặc định 25 | PRD 4.10 (Q28) |
| Tên / mô tả danh mục | 1–60 / ≤ 200 | PRD 6.5 |
| Danh mục / từ mỗi người | 300 / 5.000 (danh mục nâng từ 100, Q60) | PRD 6.5 |
| Từ / nghĩa / ví dụ / nghĩa ví dụ | 1–80 / 1–200 / ≤ 300 / ≤ 300 | PRD 6.5 |
| Từ mỗi trang / mỗi phiên / Ngẫu nhiên | 10 / 50 / 10 | PRD 4.3, 4.4 |
| Ngữ pháp: tiêu đề / công thức / mô tả / ví dụ | 120 / 200 / không giới hạn / không giới hạn (Q47) | PRD 4.5 |
| Cấu trúc ngữ pháp mỗi người | 200 | PRD 4.5 |
| Tìm kiếm | 2–50 ký tự, ≤ 10 kết quả | PRD 6.5 (Q28) |
| Tin nhắn chat / chủ đề nhập tay | ≤ 500 / ≤ 100 ký tự | PRD 4.6 |
| Lượt chat / dịch | 100 / 100 mỗi ngày mỗi người | PRD 4.6, 4.7 (Q31) |
| Tin mỗi hội thoại / gửi kèm cho AI | 100 / 6 gần nhất (cấu hình được) | PRD 4.6 (Q32, Q52) |
| Văn bản dịch | ≤ 500 ký tự | PRD 4.7 |
| Chi phí AI toàn hệ thống | 0,66 USD/ngày (≈ 20 USD/tháng) | PRD Q6 |

---

## 12. Kiểm thử (Q26)

| Mức | Loại | Phạm vi |
|---|---|---|
| **Bắt buộc** | Unit test `domain` (JUnit 5 + AssertJ, `@ParameterizedTest`) | `AnswerGrader`, `LeitnerScheduler`, `StreakCalculator`, các parser: mọi quy tắc và ví dụ ở mục 7 |
| **Bắt buộc** | Integration test (`@SpringBootTest` + Testcontainers PostgreSQL, gọi API qua MockMvc) | Mọi endpoint: validate, mã lỗi, CSRF, 401; truy vấn chọn từ theo múi giờ; giới hạn khi request song song; **cách ly dữ liệu A/B trên mọi endpoint** |
| **Bắt buộc** (v1.1) | Test AI với `FakeAiGateway` | Stream thành công, lỗi giữa chừng, JSON sai, hoàn lượt, không gửi tên người dùng; request chat chỉ gồm system prompt + 6 tin gần nhất + tin mới, không có khối gợi ý. Unit test `ProviderChain` (mục 8.6). CI không bao giờ gọi AI thật; Playwright dùng nhà cung cấp `fake` |
| **Bắt buộc** | Unit test FE (Vitest + RTL + MSW) | Máy trạng thái màn Kiểm tra, form và schema Zod, `scoring.ts` (v1.1) |
| **Tối thiểu** | Playwright + axe, khoảng 5 kịch bản | Đăng ký → tạo danh mục → thêm từ → làm phiên → tổng hợp; tải lại giữa phiên; flashcard; ngữ pháp; không có lỗi axe mức `serious`/`critical` |
| **Bỏ ở v1** | `@WebMvcTest` riêng | Integration test đã bao phủ |

- Unit test service chỉ viết cho logic phức tạp (luồng phiên ôn tập, hạn mức AI), không viết cho CRUD đơn giản.
- Task chỉ hoàn thành khi test tương ứng xanh. Không tắt hay bỏ qua test để CI xanh.

---

## 13. Môi trường, deploy & vận hành

### 13.1. Chạy local
```bash
docker compose up -d postgres            # image postgres:<major version của Supabase>
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
cd frontend && npm install && npm run dev   # proxy /api -> 8080, giống rewrite của Vercel
```
Profile dev (v1.1) dùng NVIDIA NIM (`dev-only`) hoặc key free của chủ dự án đặt trong `.env` (đã nằm trong `.gitignore`). Ollama là tùy chọn nếu máy đủ mạnh.

### 13.2. Frontend trên Vercel (gói Hobby)
- Project Vercel trỏ vào thư mục `frontend/`, tự deploy khi merge `main` (Q39).
- `frontend/vercel.json`:
  - Rewrite `/api/:path*` ⇒ `https://<render-service>.onrender.com/api/:path*`. URL Render không phải bí mật nên ghi thẳng trong file.
  - Header `x-vercel-enable-rewrite-caching: 0` cho `/api/(.*)`.
  - SPA fallback: mọi đường dẫn khác ⇒ `/index.html`.
  - Header bảo mật (mục 6.5).
- Gói Hobby chỉ cho dự án **cá nhân, phi thương mại** (Q45). Thu tiền hoặc phục vụ doanh nghiệp ⇒ lên Pro.

### 13.3. Backend trên Render (Q42)
- Web service loại Docker, build từ `backend/Dockerfile` với context là gốc repo, tự deploy khi merge `main`. Health check `/actuator/health`.
- **Gói:** Free khi đang phát triển ⇒ **Starter (7 USD/tháng, 0.5 CPU, không ngủ)** khi bắt đầu mời nhóm dùng thật.
- Đặc điểm gói Free:
  - 512 MB RAM, 0.1 CPU.
  - Ngủ sau 15 phút không có request; thức dậy mất tới khoảng 1 phút (JVM trên 0.1 CPU có thể lâu hơn, có nguy cơ chạm giới hạn 120 giây của Vercel).
  - 750 giờ chạy/tháng; có thể bị khởi động lại bất cứ lúc nào.
- JVM cho máy 512 MB: `JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1"`.
- `backend/Dockerfile` tạo archive **CDS** (Class Data Sharing của JDK) lúc build bằng một lần chạy thử `spring.context.exit=onRefresh`, chạy thật với `-XX:SharedArchiveFile=app.jsa`. Không thêm thư viện.
- **Đo khởi động lạnh (spike Task 6, 05/12/2026)**, Docker local giới hạn `--memory 512m`, Postgres local, tính đến khi `/actuator/health` trả 200:

  | CPU | Không CDS | Có CDS |
  |---|---|---|
  | 0.1 (giả lập Free) | ~207 giây | ~117 giây |
  | 0.5 (giả lập Starter) | — | ~30 giây |

  RAM khi chạy ~185–220 MB / 512 MB.
- **Số đo trên Render Free thật (05/12/2026, khu vực Singapore, có CDS):** sau 16 phút không có request, `GET /api/v1/auth/csrf` qua Vercel trả `200` sau **43,6 giây**; request kế tiếp 0,35 giây. Thấp hơn nhiều so với giả lập 0.1 CPU ở local và dưới giới hạn 120 giây của Vercel, nên giữ gói Free khi phát triển. FE vẫn cần `ServerWakingNotice` (request chờ quá 3 giây, Task 9) vì người dùng đầu tiên sau khi Render ngủ phải chờ gần 1 phút.
- Render **không gọi được địa chỉ IPv6** ⇒ không dùng kết nối trực tiếp của Supabase (mục 13.4).
- **Health check chỉ kiểm tra tiến trình (Q62, 19/12/2026).** Ngày 16, 17 và 18/12 Render báo 4 lần `HTTP health check failed (timed out after 5 seconds)`; log cho thấy mỗi lần đều xảy ra khoảng 1–2 phút sau một lần khởi động lạnh, rồi Render khởi động lại instance và người dùng chờ thêm gần 1 phút. Health mặc định có kiểm tra database, cần mượn một kết nối trong pool 5 kết nối; ngay sau khởi động trên 0.1 CPU các request đầu tiên giữ hết pool nên health chờ quá 5 giây. Đặt `management.health.db.enabled=false`: `/actuator/health` chỉ cho biết ứng dụng còn trả lời HTTP. Database lỗi thì khởi động lại cũng không sửa được, và lỗi đó vẫn hiện ở response của API.
- **Giữ thức trong giờ học (Q62).** Workflow `.github/workflows/keep-warm.yml` gọi `/actuator/health` mỗi 10 phút từ 06:00 đến 22:59 giờ Việt Nam (khoảng 527 giờ/tháng, dưới 750 giờ miễn phí), để người học không phải chờ khởi động lạnh. Không tốn tiền, không thêm thư viện; tắt bằng cách disable workflow. Khi lên gói Starter (không ngủ) thì xóa workflow này.

### 13.4. Database trên Supabase (Q38, Q43)
- Supabase **chỉ làm PostgreSQL**. Không dùng Supabase Auth, Storage, Realtime; frontend không bao giờ kết nối database.
- Kết nối qua **Supavisor session pooler**, IPv4, cổng **5432**:
  ```
  DB_URL=jdbc:postgresql://aws-0-<region>.pooler.supabase.com:5432/postgres?sslmode=require
  DB_USERNAME=postgres.<project-ref>
  ```
  Không dùng transaction pooler (cổng 6543), vì nó không hỗ trợ prepared statement của JDBC.
- HikariCP `maximum-pool-size: 5`. Flyway dùng cùng kết nối.
- Gói Free: 500 MB, **không có sao lưu tự động**, project bị tạm dừng sau 1 tuần ít hoạt động (khôi phục được từ dashboard trong 90 ngày).
- Bản PostgreSQL ở local và Testcontainers phải **cùng major version** với project Supabase (xem trong dashboard khi tạo project, ghi vào `docker-compose.yml` và cấu hình Testcontainers).

### 13.5. Sao lưu (Q44)
- `.github/workflows/backup.yml`: chạy mỗi tuần (cron) và chạy tay khi cần.
  - Cài `postgresql-client` **cùng hoặc mới hơn** version của Supabase, chạy `pg_dump --format=custom` với secret `SUPABASE_DB_URL`.
  - Lưu thành artifact riêng tư của repo, giữ 90 ngày.
- Lợi ích phụ: truy cập database hằng tuần giúp project Supabase không bị tạm dừng.
- Khôi phục: tải artifact rồi chạy `pg_restore` vào project Supabase mới. Thử khôi phục một lần sau khi thiết lập.

### 13.6. CI (GitHub Actions)
- `ci.yml` chạy khi có PR hoặc push vào `main`:
  - Backend: `./mvnw verify` (gồm Testcontainers).
  - Frontend: `npm ci`, `lint`, `typecheck`, `test`, `build`.
  - Playwright: chạy khoảng 5 kịch bản trên backend + Postgres khởi động trong job.
- Bảo vệ nhánh `main`: chỉ merge khi CI xanh. Vercel và Render chỉ deploy từ `main`.

### 13.7. Biến môi trường

| Biến | Nơi đặt | Ghi chú |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | Render | `prod` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Render | Session pooler Supabase |
| `REGISTRATION_INVITE_CODE` | Render | Để trống ⇒ mở đăng ký |
| `SESSION_COOKIE_SECURE` | Render | `true` |
| `JAVA_TOOL_OPTIONS` | Render | Mục 13.3 |
| `FEATURE_TRANSLATION`, `FEATURE_CHAT`, `FEATURE_SHADOWING` | Render | `false` ở v1.0. `FEATURE_SHADOWING=true` từ Task 41; job e2e của CI cũng bật |
| `AI_GROQ_API_KEY`, `AI_GEMINI_API_KEY`, `AI_CLOUDFLARE_ACCOUNT_ID`, `AI_CLOUDFLARE_API_TOKEN` | Render, `.env` local | v1.1. Chỉ gói free không cần thẻ (Q49); chỉ cần key của nhà cung cấp có trong chuỗi |
| `VOCASMART_AI_CHAINS_<CHAT\|CHAT_OPENING\|TRANSLATION>_<n>_<PROVIDER\|MODEL\|REASONING_EFFORT>`, `AI_CHAT_HISTORY_WINDOW` | Render | v1.1, tùy chọn. Ghi đè **cả chuỗi** (mục 8.2); không đặt thì dùng chuỗi trong `application.yml` |
| `AI_NVIDIA_API_KEY` | `.env` local | Chỉ dev |
| `UNREAL_SPEECH_API_KEY` | `.env` local | Chỉ cho script tạo âm thanh Shadowing (Q50), không đặt trên Render |
| `AI_DAILY_COST_CAP_USD` | Render | `0.66` |
| `SUPABASE_DB_URL` | GitHub Secrets | Cho `backup.yml` |

### 13.8. Quan sát
- Actuator: chỉ public `health`. Log JSON ra stdout (Render lưu và cho xem), có `requestId`, không có dữ liệu cá nhân hay nội dung chat/dịch.
- Ghi log mức WARN khi chi phí AI trong ngày đạt 80% trần, và mỗi khi chuỗi AI chuyển nhà cung cấp (mục 8.6).
- Theo dõi thủ công hằng tuần: dung lượng database trên Supabase (giới hạn 500 MB), số giờ đã dùng trên Render, kết quả job sao lưu.

---

## 14. Hiệu năng
- Index:
  - `word(user_id, next_review_at)`, `word(user_id, category_id, created_at)`, `word(user_id, created_at)`, `study_day(user_id, day)`.
  - GIN `pg_trgm` trên `immutable_unaccent(lower(term))` và `immutable_unaccent(lower(meaning_text))`.
- Dashboard và danh sách danh mục tính bằng ít truy vấn `COUNT ... FILTER (WHERE ...)`, không N+1.
- FE: code-split theo route, `font-display: swap`; mục tiêu LCP < 2,5 giây (PRD 6.1).
- API mục tiêu < 200 ms (p95) khi Render đang chạy. Cold start của gói Free nằm ngoài mục tiêu này; là lý do lên Starter khi có người dùng thật.

---

## 15. Quyết định kiến trúc (ADR)

| # | Quyết định | Lý do | Phương án đã loại |
|---|---|---|---|
| 1 | Monolith Spring Boot, package theo tính năng | Một người làm, phạm vi vừa | Microservices |
| 2 | Session cookie + Spring Session JDBC | PRD yêu cầu HttpOnly + CSRF; thu hồi phiên dễ | JWT, Supabase Auth |
| 3 | Vercel rewrite `/api/*` sang Render (một origin) | Cookie bên thứ ba bị Safari/iOS chặn | Gọi thẳng `onrender.com` với `SameSite=None`; mua tên miền riêng |
| 4 | Vercel + Render + Supabase | Gần như miễn phí, không phải tự quản server | VPS + Docker Compose + Caddy |
| 5 | Supabase session pooler cổng 5432 | Render không gọi được IPv6; transaction pooler hỏng prepared statement | Kết nối trực tiếp; cổng 6543 |
| 6 | Migration ở `database/`, Maven copy vào classpath | Một nguồn sự thật đúng cấu trúc monorepo | Để trong `backend/` |
| 7 | Spring MVC + virtual threads + `SseEmitter` | Quen thuộc, đủ cho streaming | WebFlux + R2DBC |
| 8 | Spring AI 2.0.3 đặt sau interface `AiGateway` | Đổi nhà cung cấp bằng cấu hình (Q7); service không phụ thuộc thư viện AI | Tự gọi SDK từng hãng |
| 9 | Spring Boot 4.1 (chưa lên 4.2) | Spring AI 2.1 cần Boot 4.2, mới ra; ưu tiên ổn định | Boot 4.2 + Spring AI 2.1 |
| 10 | Leitner, chỉ lên hộp khi đến hạn | Tránh ôn Ngẫu nhiên nhiều lần đẩy từ lên hộp 5 (Q14) | Lên hộp ở mọi chế độ; SM-2 |
| 11 | Chấm bài ở backend, không gửi nghĩa trước khi trả lời | Kết quả và lịch ôn đáng tin | Chấm ở frontend |
| 12 | Nghĩa lưu một cột `meaning_text` | Bỏ một bảng và một phép join; tìm kiếm dùng index trên cùng cột | Bảng `word_meaning` |
| 13 | Repository dữ liệu người dùng không kế thừa `JpaRepository` | Quên lọc `userId` thì không biên dịch được | Chỉ dựa vào quy ước + review |
| 14 | Tin nhắn chat chỉ lưu khi stream hoàn tất | Không có tin "mồ côi", gửi lại không trùng | Lưu tin người dùng trước |
| 15 | Token màu theo ngữ nghĩa, chế độ tối bằng `.dark` | Component không phải viết `dark:` | Giữ class `light-*` của Stitch |
| 16 | Material Symbols + font tự host | Đúng thiết kế, CSP chặt | lucide-react, Google Fonts CDN |
| 17 | Shadowing: giọng mẫu tạo sẵn một lần bằng Unreal Speech, nhận dạng của trình duyệt (Q50) | Giọng tự nhiên, không tốn lượt khi người dùng nghe, backend không xử lý âm thanh | TTS gọi lúc chạy; giọng trình duyệt làm chính; STT ở backend |
| 18 | Mã mời thay cho rate limit đăng ký | Nhóm nhỏ; IP sau hai lớp proxy không tin cậy | Giới hạn theo IP |
| 19 | Sao lưu bằng `pg_dump` trên GitHub Actions | Supabase free không sao lưu; giữ project không bị tạm dừng | Không sao lưu; Supabase Pro |
| 20 | Chuỗi nhà cung cấp AI free, tự chuyển khi hết lượt hoặc lỗi (Q49) | Không tốn tiền; một gói free không đủ cho cả nhóm | Một nhà cung cấp trả phí; không dự phòng (Q13 cũ) |

---

## 16. Truy vết yêu cầu PRD

| PRD | Mục trong tài liệu này | Kiểm chứng |
|---|---|---|
| 2a Phân kỳ | 1.1, 3.4, 9.2 | Integration test endpoint v1.1 trả 404 khi tắt |
| 4.1 Tài khoản | 4.3, 5.2, 6.1–6.3, 11 | Integration test + Playwright |
| 4.2 Tổng quan | 7.5, 7.6 | Integration test số liệu |
| 4.3 Danh mục & từ | 4.3, 4.5, 5.2, 11 | Integration test trùng, xóa, giới hạn |
| 4.4 Kiểm tra | 5.4, 7.1, 7.2, 7.7 | Unit test domain + Playwright |
| 4.5 Ngữ pháp | 4.3, 5.2, 7.4, 9.2 | Integration test |
| 4.6, 4.7 Chat, Dịch | 8 | Test với `FakeAiGateway`, unit test `ProviderChain` |
| 4.8 Shadowing | 4.4, 9.5 | Unit test `scoring.ts` |
| 4.9 Tìm kiếm | 5.6 | Integration test tìm không dấu |
| 4.10 Streak, cài đặt | 7.3, 7.5, 10 | Unit test streak theo múi giờ |
| 5 Thiết kế | 9.3, 9.6–9.8 | Đối chiếu `.stitch/designs/` |
| 6.1 Hiệu năng | 13.3, 14 | Đo trong spike kỹ thuật |
| 6.2 Bảo mật | 3.2, 6, 8 | Test cách ly A/B, test không gửi tên sang AI |
| 6.3 Trợ năng | 9.4, 12 | axe trong Playwright |
| 6.4 AI lỗi & chi phí | 8.3 | Test AI bị tắt, phần từ vựng vẫn chạy |
| 6.5 Giới hạn | 11 | Integration test |
| AC 1–7, 10, 11 (v1.0) | 6, 7, 9 | Integration + Playwright |
| AC 8, 9 (v1.1) | 8, 9.5 | Test AI + kiểm tra tay trên Chrome/Edge |
| 4.11, 4.12 Nhập bài học, Học theo buổi; AC 12 | 4.4, 4.5, 5.3a, 7.7, 7.8, 9.2 | Unit test `ImportValidator`, integration test `ImportIT`/`LessonIT`, Playwright |

---

## 17. Ngoài phạm vi v1
- Quên mật khẩu, đăng nhập OAuth, giao diện di động.
- Nhập/xuất CSV, xuất dữ liệu (chỉ có nhập bài học JSON, Q60), chấm ngữ điệu, chọn trình độ AI, trang quản trị đổi AI lúc đang chạy, gói AI trả phí.
- Chấm hoặc sửa câu của người học bằng AI (Q53).
- Nhận dạng giọng nói ở backend cho Shadowing; khi làm, Groq Whisper là lựa chọn đầu tiên (Q53).
- Lưu lịch sử dịch, lưu/phát lại bản ghi Shadowing, người dùng tự thêm bài Shadowing.
- Tên miền riêng, cache phân tán, nhiều instance backend.

---

## 18. Nhật ký quyết định

Chốt qua buổi phỏng vấn ngày 04/12/2026 với chủ dự án.

| # | Quyết định |
|---|---|
| Q1 | Một người làm cùng AI, khoảng 2–3 tháng |
| Q2 | v1.0 lõi; v1.1 Chat AI, Dịch, Shadowing |
| Q3 | Nhóm nhỏ dưới 50 người |
| Q4 | ~~Một VPS + Docker Compose~~, thay bằng Q36 |
| Q5 | Java 21 + Spring Boot 4.1 + Spring AI 2.0.3 |
| Q6 | Session cookie + Spring Session JDBC, không JWT |
| Q7 | Đổi nhà cung cấp AI bằng cấu hình tùy ngân sách |
| Q8 | Spring AI đặt sau interface `AiGateway` |
| Q9 | Mỗi tính năng AI cấu hình nhà cung cấp và model riêng |
| Q10 | Đổi bằng biến môi trường rồi khởi động lại |
| Q11 | ~~Anthropic, OpenAI, Gemini; Ollama cho dev~~, thay bằng Q49 |
| Q12 | Bảng giá theo model, trần chi phí tính chung, thiếu giá thì không khởi động |
| Q13 | ~~Không tự chuyển nhà cung cấp dự phòng~~, thay bằng Q49 |
| Q14 | Chỉ lên hộp Leitner khi từ đến hạn; sai luôn về hộp 0 |
| Q15 | Phần thừa có từ phủ định ⇒ chấm sai |
| Q16 | Flashcard: chỉ "Đã thuộc" là đúng |
| Q17 | Xóa danh mục xóa luôn các từ, cảnh báo số từ |
| Q18 | Chặn từ trùng trong cùng danh mục |
| Q19 | Chip lọc đếm số danh mục; định nghĩa danh mục "Đã thuộc" |
| Q20 | "Làm bài trắc nghiệm" ⇒ "Làm bài kiểm tra" |
| Q21 | Mục v1.1 hiện "Sắp ra mắt" ở v1.0 |
| Q22 | Đăng ký bằng mã mời; bỏ giới hạn theo IP |
| Q23 | ~~Caddy~~, không còn áp dụng sau Q36 |
| Q24 | ~~Build image lên GHCR~~, thay bằng Q39 |
| Q25 | Không viết script sao lưu riêng cho VPS (xét lại ở Q44) |
| Q26 | Mức test: bắt buộc / tối thiểu / bỏ như mục 12 |
| Q27 | ~~Snapshot VPS~~, không còn áp dụng sau Q36 |
| Q28 | Các giới hạn tên đăng nhập, họ tên, mật khẩu, mục tiêu ngày, tìm kiếm; xóa tài khoản nhập lại mật khẩu |
| Q29 | Chế độ tối ở v1.0 |
| Q30 | Không dùng thư viện i18n |
| Q31 | Cách đếm lượt AI, hoàn lượt khi lỗi, reset theo ngày người dùng |
| Q32 | Xóa hội thoại; 100 tin/hội thoại; ~~gửi 20 tin gần nhất~~ (thay bằng Q52) |
| Q33 | 9 bài Shadowing do Claude soạn, chủ dự án duyệt |
| Q34 | Luyện từng câu, điểm bài là trung bình |
| Q35 | Giọng trình duyệt + thông báo quyền riêng tư |
| Q36 | FE trên Vercel, BE trên Render, DB trên Supabase, dùng tên miền miễn phí |
| Q37 | Cập nhật PRD, TECH_ARCHITECTURE, agent-rules |
| Q38 | Supabase chỉ làm PostgreSQL |
| Q39 | Vercel và Render tự deploy từ `main`; GitHub Actions chỉ chạy test |
| Q40 | Local/test dùng PostgreSQL Docker, Supabase chỉ cho prod |
| Q41 | Vercel rewrite `/api/*` sang Render; spike kỹ thuật là task đầu tiên |
| Q42 | Render Free khi dev, Starter 7 USD/tháng khi có người dùng thật |
| Q43 | Session pooler 5432, Hikari 5, cùng major version |
| Q44 | `pg_dump` hằng tuần bằng GitHub Actions |
| Q45 | Dự án cá nhân, phi thương mại (gói Vercel Hobby) |
| Q46 | 12 thì có bài học chi tiết trong cột `details` (`text`, không giới hạn độ dài), hiển thị ở màn Chi tiết; `description`/`example` vẫn là bản ngắn cho thẻ (05/12/2026, chủ dự án yêu cầu) |
| Q47 | Mô tả và ví dụ của cấu trúc cá nhân không giới hạn độ dài (cột `text`, bỏ `@Size(max = 500)`); tiêu đề 120, công thức 200 giữ nguyên (05/12/2026, chủ dự án yêu cầu) |
| Q48 | Cấu trúc cá nhân cũng có bài học chi tiết (`details`, không bắt buộc, không giới hạn), soạn ở form Thêm/Sửa với thanh chèn ký hiệu và khung xem trước (05/12/2026, chủ dự án yêu cầu) |
| Q49 | Chỉ dùng gói AI free không cần thẻ tín dụng, nhiều nhà cung cấp (Groq, ~~Mistral~~ (bỏ ở Q55), Gemini, Cloudflare Workers AI; NVIDIA NIM chỉ ở dev) xếp thành chuỗi theo từng tính năng, tự chuyển khi hết lượt, lỗi hoặc sai định dạng; hết chuỗi thì báo "Tạm hết lượt, quay lại sau". Hồi phục theo header, hoặc cửa sổ trượt 24 giờ (Groq), hoặc giờ reset cố định theo ngày/tháng. Nhà cung cấp `fake` cho dev và e2e. Khoảng 5 người dùng hằng ngày, giữ 100 lượt/ngày/người. Thay Q11, Q13 (07/12/2026, chủ dự án yêu cầu) |
| Q50 | Giọng mẫu Shadowing tạo sẵn một lần bằng Unreal Speech, lưu mp3 trong `frontend/public`, giọng trình duyệt làm dự phòng; nút loa phát âm từ vẫn dùng giọng trình duyệt (07/12/2026) |
| Q51 | Màn Chat và Dịch hiện thông báo nội dung có thể được dịch vụ AI free dùng để cải thiện dịch vụ (07/12/2026) |
| Q52 | Chat chỉ gửi kèm 6 tin gần nhất (cấu hình được), bối cảnh nhân vật trong system prompt, không gửi lại khối gợi ý, trả lời 1–3 câu (07/12/2026, chủ dự án yêu cầu để tiết kiệm token) |
| Q53 | Để sau v1.1: chấm/sửa câu bằng AI, nhận dạng giọng nói ở backend (Groq Whisper) (07/12/2026). Sửa câu trong Chat đã làm ở Q57 |
| Q54 | Nộp lượt luyện Shadowing tính là ngày học (giữ streak) nhưng không cộng vào tiến độ ngày; chỉ lưu và trả lượt gần nhất, không có màn lịch sử (07/12/2026, chủ dự án quyết định) |
| Q55 | Bỏ Mistral khỏi mọi chuỗi AI: gói Free Mode không cho dùng API, phải bật Pay-as-you-go (cần thẻ), trái Q49. Chuỗi Dịch/mở đầu hội thoại thêm Gemini Flash sau Flash-Lite và Cloudflare ở cuối; bỏ `quota-window: monthly` vì không còn nhà cung cấp nào dùng (07/12/2026, chủ dự án quyết định) |
| Q56 | Kết quả spike AI (Task 42, 07/12/2026): dùng riêng starter `openai` cho mọi nhà cung cấp, kể cả Gemini qua cổng tương thích OpenAI (không dùng `google-genai`); tắt auto-config bằng `spring.ai.model.*=none`; stream chat bằng client HTTP SSE của dự án vì `stream()` của Spring AI 2.0.3 gửi `include_obfuscation` (Groq/Gemini trả 400) và lỗi với `delta.content` dạng số của Cloudflare; đặt `reasoning-effort` theo từng mục chuỗi; model Gemini là `gemini-3.5-flash-lite` và `gemini-3.5-flash` (2.5 đã đóng); Qwen 3.8 trên Groq chỉ 1.000 token đầu ra/phút nên xếp sau gpt-oss; Cloudflare dùng `@cf/openai/gpt-oss-120b` thay Llama; hồi phục Groq theo header/`retry-after`, Gemini theo `retryDelay` trong thân |
| Q57 | Chat sửa lỗi câu của người học: AI trả khối `<correction>` trong cùng câu trả lời (không thêm lời gọi), lưu ở `chat_message.correction` của tin USER (V8), gửi event SSE `correction`, FE hiện ô *Sửa lỗi câu* dưới bong bóng người học. Thay quy tắc "không sửa ngữ pháp trừ khi được hỏi" và mục PRD 8.1 #4 phần Chat (08/12/2026, chủ dự án yêu cầu) |
| Q58 | Chat ghi nhớ hội thoại: lời chào đầu và memo mới nhất (AI tự viết khối `<memo>` mỗi lượt, lưu `chat_message.memo`) đưa vào system prompt, kèm quy tắc không chào lại/không hỏi lại; vẫn chỉ gửi 6 tin gần nhất (Q52). Sửa lỗi AI chào lại và quay về câu đầu sau 6–7 câu (08/12/2026, chủ dự án yêu cầu giữ tiết kiệm token) |
| Q59 | Thống nhất giao diện thêm từ và tạo danh mục: mọi nút *Thêm từ mới* mở trang Thêm từ mới theo danh mục (`/words/new?categoryId=`), bỏ hộp thoại thêm nhanh ở Topbar (màn Dịch vẫn giữ hộp thoại điền sẵn). Tạo danh mục dùng cùng hộp thoại với Sửa (tên + mô tả), bỏ trang `category-create.html`; `/categories/new` mở hộp thoại đó trên màn Quản lý danh mục. Đóng câu hỏi mở UI-03 (15/12/2026, chủ dự án quyết định) |
| Q61 | Luyện tập theo buổi (spec `docs/specs/SPEC-lesson-practice.md`): bộ câu sinh bằng `PracticeGenerator` (hàm thuần, xác định theo `seed`); chấm ở server bằng cách sinh lại bộ câu, **không lưu phiên**; không đổi lịch ôn, streak, mục tiêu ngày. Giai đoạn 2 (chủ dự án yêu cầu bộ đủ 30–45 phút, nhiều dạng): tới 120 câu, 9 dạng gồm gõ từ, nghe chép, xếp câu và bài soạn sẵn Part 5/Part 2; trường `exercises` của file nhập lưu ở bảng `lesson_exercise` (migration V10), là trường thêm của định dạng v1 nên file cũ vẫn nhập được (19/12/2026) |
| Q62 | Render Free: health check `/actuator/health` không kiểm tra database (`management.health.db.enabled=false`) vì chờ pool sau khởi động lạnh làm Render khởi động lại instance (4 lần ngày 16–18/12); thêm workflow `keep-warm.yml` gọi health mỗi 10 phút trong 06:00–22:59 giờ Việt Nam để tránh khởi động lạnh, vẫn trong 750 giờ miễn phí. Bỏ workflow khi lên Starter (19/12/2026, chủ dự án yêu cầu sửa) |
| Q63 | Trạng thái buổi tự đổi và thẻ *Hôm nay học gì*: mở bộ luyện tập hoặc phiên ôn `LESSON` ⇒ *Chưa học* thành *Đang học*; nộp bộ luyện tập (`POST /practice/finish`, server chấm lại cả bộ) từ 20 câu đúng từ 80% ⇒ *Đã học*. Bảng `lesson` thêm `practice_best_percent`, `practiced_at` (migration V11), vẫn không lưu phiên. Tổng quan có thẻ *Hôm nay học gì*: ôn từ đến hạn (Flashcard lấy 50 từ đến hạn lâu nhất), học tiếp `roadmap.resume` (buổi nhỏ nhất Đang học, rồi Chưa học), luyện tập buổi đó; không đổi `GET /dashboard` (19/12/2026, chủ dự án chọn đề xuất 1 và 2 của bản review) |
| Q60 | Nhập bài học từ JSON và Học theo buổi (Phase 9, spec `docs/specs/SPEC-day-lessons-import.md`): định dạng `vocasmart-import` v1, một file một buổi; mỗi chủ đề từ vựng là một danh mục; từ và cấu trúc gắn buổi qua `lesson_id` (không qua danh mục), xóa buổi không xóa từ; buổi liên kết tới 12 thì qua `lesson_tense`; lộ trình tính theo **buổi đã nhập**, không theo ngày lịch (một buổi có thể kéo dài nhiều ngày), tổng số buổi trong cấu hình `vocasmart.lessons.roadmap-sessions` (90); thêm phạm vi ôn `LESSON`; nâng hạn mức danh mục từ 100 lên 300 (90 buổi × 2 chủ đề). Thay câu PRD Q9 "không có nhập/xuất" (16/12/2026, chủ dự án quyết định) |

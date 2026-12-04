# Voca Smart - Kiến trúc kỹ thuật (Technical Architecture)

> Tài liệu này là **nguồn sự thật cao nhất** về kỹ thuật của dự án (thứ tự ưu tiên: `TECH_ARCHITECTURE.md` → `PRD.md` → `PLAN.md`).
> Mọi thay đổi kiến trúc, thêm thư viện hoặc đổi quy ước phải cập nhật tài liệu này trước.

---

## 1. Tổng quan

### 1.1. Mục tiêu kỹ thuật
- Hiện thực đầy đủ PRD v1: tài khoản, từ vựng, ôn tập Leitner, ngữ pháp, dịch, chat AI, shadowing, tìm kiếm, streak.
- **Cách ly dữ liệu tuyệt đối** giữa người dùng (PRD 6.2, tiêu chí nghiệm thu 2).
- Logic nghiệp vụ (chấm bài, lịch ôn, streak) là **hàm thuần có test**.
- Phần từ vựng và kiểm tra **vẫn chạy khi dịch vụ AI lỗi** (PRD 6.4).
- Đơn giản để vận hành: 1 backend, 1 database, 1 frontend tĩnh. Chưa cần microservice.

### 1.2. Công nghệ chính

| Tầng | Công nghệ | Ghi chú |
|---|---|---|
| Backend | **Java 21 (LTS)**, **Spring Boot 4.0.x**, Maven | Bật virtual threads |
| Bảo mật | Spring Security 7, Spring Session JDBC | Phiên qua cookie, CSRF, argon2id |
| Truy cập dữ liệu | Spring Data JPA (Hibernate), native SQL khi cần | |
| Migration | **Flyway** | Script SQL nằm ở `database/` |
| Database | **PostgreSQL 17** | Extension `unaccent`, `pg_trgm` |
| AI | Anthropic Java SDK (`com.anthropic:anthropic-java`) | Bọc sau interface `AiGateway` |
| API docs | springdoc-openapi | Sinh kiểu TypeScript cho FE |
| Frontend | **React 18**, **Vite**, **TypeScript** | Desktop-only (≥ 1280px) |
| UI | Tailwind CSS v4, shadcn/ui (Radix) | Token màu theo `docs/DESIGN.md` (xuất từ Stitch) |
| Icon | Material Symbols Outlined (gói npm `material-symbols`, tự host) | Đúng bộ icon thiết kế Stitch dùng |
| Font | `@fontsource` Outfit, Inter, JetBrains Mono (tự host) | Không tải font từ CDN ở production |
| Thông báo (toast) | `sonner` (qua shadcn/ui) | "Đã lưu từ mới vào danh mục!", "Đã lưu cấu trúc ngữ pháp!" |
| State server | TanStack Query | |
| Router | React Router | |
| Form | React Hook Form + Zod | |
| Test BE | JUnit 5, AssertJ, Mockito, Testcontainers, MockMvc | |
| Test FE | Vitest, React Testing Library, MSW, Playwright, axe-core | |
| Hạ tầng | Docker, Docker Compose, Nginx | |

> Khi khởi tạo dự án, dùng bản patch mới nhất của từng phiên bản ở trên. Không tự ý đổi phiên bản major.

---

## 2. Cấu trúc monorepo

```
VocaSmart/
├── backend/                     # Spring Boot API (Java 21, Maven)
├── frontend/                    # React + Vite SPA
├── database/                    # Migration Flyway, seed, tài liệu schema
├── docs/                        # PRD.md, TECH_ARCHITECTURE.md, PLAN.md, DESIGN.md
├── .stitch/designs/             # 19 màn hình HTML xuất từ Stitch (chỉ để tham chiếu, không build)
├── .agents/                     # Quy tắc & skills cho AI agent
├── .github/workflows/           # CI
├── docker-compose.yml           # Postgres cho dev (+ toàn bộ stack khi chạy profile full)
├── .env.example                 # Mẫu biến môi trường (không chứa bí mật thật)
└── README.md
```

Tên thư mục dùng chữ thường: `backend`, `frontend`, `database`.

### 2.1. `database/`

```
database/
├── migrations/
│   ├── V1__init_schema.sql
│   ├── V2__seed_grammar_tenses.sql      # 12 thì hệ thống
│   ├── V3__seed_shadowing_lessons.sql   # Bài shadowing mẫu
│   └── ...
├── seed/
│   └── dev_sample_data.sql              # Dữ liệu mẫu CHỈ cho môi trường dev
├── docker/
│   └── init.sql                         # Tạo extension unaccent, pg_trgm
└── README.md                            # ERD, quy ước đặt tên, cách chạy
```

**Nguồn sự thật của schema là `database/migrations/`.** Maven copy thư mục này vào classpath `db/migration` khi build, nên Flyway trong Spring Boot tự chạy migration lúc khởi động:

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

Quy tắc migration:
- Không bao giờ sửa file migration đã merge. Muốn đổi thì tạo file `V{n+1}__...sql` mới.
- `spring.jpa.hibernate.ddl-auto=validate` (Hibernate chỉ kiểm tra, không tự tạo bảng).

### 2.2. `backend/`

Tổ chức **theo tính năng (package-by-feature)**, mỗi tính năng có các lớp `controller → service → repository`. Logic nghiệp vụ thuần nằm riêng trong `domain`.

```
backend/
├── pom.xml
└── src/
    ├── main/java/com/vocasmart/
    │   ├── VocaSmartApplication.java
    │   ├── common/
    │   │   ├── config/          # SecurityConfig, WebConfig, ClockConfig, OpenApiConfig
    │   │   ├── security/        # CurrentUser, UserPrincipal, LoginRateLimiter
    │   │   ├── error/           # GlobalExceptionHandler (ProblemDetail), mã lỗi
    │   │   └── time/            # UserTimeService: "hôm nay" theo múi giờ người dùng
    │   ├── domain/              # ★ Hàm thuần, KHÔNG phụ thuộc Spring/JPA
    │   │   ├── review/          # LeitnerScheduler, ReviewOutcome, Box
    │   │   ├── grading/         # AnswerGrader, VietnameseNormalizer
    │   │   ├── streak/          # StreakCalculator
    │   │   └── grammar/         # GrammarTitleParser ("Tên VN (Tên EN)")
    │   ├── auth/                # Đăng ký, đăng nhập, đăng xuất, /me
    │   ├── user/                # Cài đặt, đổi mật khẩu, xóa tài khoản
    │   ├── vocabulary/          # Category, Word
    │   ├── review/              # Phiên ôn tập (5 chế độ), flashcard, gõ nghĩa
    │   ├── grammar/             # 12 thì + cấu trúc cá nhân + trạng thái học
    │   ├── dashboard/           # Tổng hợp số liệu trang Tổng quan, lịch học
    │   ├── activity/            # Ngày học (study_day), streak
    │   ├── search/              # Tìm kiếm toàn cục
    │   ├── translation/         # Dịch 2 chiều + từ nổi bật
    │   ├── chat/                # Hội thoại AI, streaming SSE
    │   ├── shadowing/           # Bài luyện, lưu điểm
    │   └── ai/                  # AiGateway, AnthropicAiGateway, AiQuotaService, AiCostGuard
    ├── main/resources/
    │   ├── application.yml
    │   ├── application-dev.yml
    │   ├── application-prod.yml
    │   └── prompts/             # Prompt template cho chat, dịch
    └── test/java/com/vocasmart/
        ├── domain/              # Unit test hàm thuần (bắt buộc)
        ├── <feature>/           # Test service + controller (MockMvc)
        └── it/                  # Integration test với Testcontainers PostgreSQL
```

Cấu trúc bên trong một tính năng (ví dụ `vocabulary`):

```
vocabulary/
├── CategoryController.java      # REST, chỉ map request/response, không chứa logic
├── CategoryService.java         # Nghiệp vụ, @Transactional, kiểm tra giới hạn
├── CategoryRepository.java      # Spring Data JPA, mọi method có userId
├── Category.java                # @Entity
└── dto/                         # CreateCategoryRequest, CategoryResponse (Java record)
```

#### Ánh xạ quy tắc agent sang Java

File `.agents/rules/agent-rules.md` dùng tên thư mục kiểu JavaScript. Trong backend Java, áp dụng như sau:

| Quy tắc | Hiện thực trong backend |
|---|---|
| `lib/data`: mọi truy vấn dữ liệu người dùng nhận `userId` từ phiên | Lớp `*Repository` + `*Service`. `userId` chỉ lấy từ `@CurrentUser` (Spring Security), **không bao giờ** từ path/body/query |
| `lib/domain`: logic nghiệp vụ là hàm thuần có test | Package `com.vocasmart.domain`, không import Spring/JPA, có test JUnit |

### 2.3. `frontend/`

```
frontend/
├── package.json
├── vite.config.ts               # proxy /api -> http://localhost:8080 khi dev
├── tailwind.config.ts
├── index.html
└── src/
    ├── main.tsx
    ├── app/
    │   ├── router.tsx           # Định nghĩa route, RequireAuth
    │   ├── providers.tsx        # QueryClientProvider, ThemeProvider
    │   └── layout/              # AppShell, Sidebar, Topbar (2 biến thể), QuickAddWordDialog
    ├── features/                # Chia theo tính năng, khớp với backend
    │   ├── auth/
    │   ├── dashboard/
    │   ├── vocabulary/
    │   ├── review/
    │   ├── grammar/
    │   ├── translation/
    │   ├── chat/
    │   ├── shadowing/
    │   ├── search/
    │   └── settings/
    │       └── (mỗi feature gồm: pages/, components/, api.ts, hooks.ts, schemas.ts)
    ├── components/
    │   ├── ui/                  # Component shadcn/ui (Button, Dialog, Input, Select, Tabs, ...)
    │   └── shared/              # Component dùng chung theo Stitch (xem mục 9.6)
    ├── lib/
    │   ├── api/
    │   │   ├── client.ts        # fetch wrapper: credentials, CSRF header, ProblemDetail
    │   │   ├── sse.ts           # Đọc stream SSE qua fetch (POST)
    │   │   └── schema.d.ts      # Sinh tự động từ OpenAPI
    │   ├── speech/              # Web Speech API: TTS, SpeechRecognition, MediaRecorder
    │   └── format/              # Định dạng ngày, số (tabular-nums)
    ├── styles/
    │   └── tokens.css           # CSS variables từ Stitch: màu, font, bo góc, motion
    └── test/                    # MSW handlers, test utils
```

---

## 3. Kiến trúc hệ thống

### 3.1. Sơ đồ tổng thể

```mermaid
graph LR
    U[Trình duyệt<br/>React SPA] -- "HTTPS, cookie phiên<br/>/api/v1/*" --> N[Nginx]
    N -- "File tĩnh" --> U
    N -- "Reverse proxy /api" --> B[Spring Boot API]
    B -- JDBC --> P[(PostgreSQL)]
    B -- "HTTPS (chỉ chat & dịch)" --> A[Anthropic API]
    U -. "Web Speech API<br/>(TTS, nhận dạng giọng nói)" .-> W[Trình duyệt]
```

- **Cùng một origin** cho FE và API (Nginx khi prod, Vite proxy khi dev) ⇒ cookie `SameSite=Lax` hoạt động, không cần CORS.
- Phát âm (TTS) và chấm Shadowing chạy **hoàn toàn trên trình duyệt** bằng Web Speech API. Backend chỉ lưu điểm.
- Chỉ **Chat AI** và **Dịch** gọi ra Anthropic. Mọi tính năng khác không phụ thuộc AI.

### 3.2. Phân lớp backend

```mermaid
graph TD
    C[Controller<br/>REST, validate DTO] --> S[Service<br/>giao dịch, phân quyền, giới hạn]
    S --> D[domain<br/>hàm thuần]
    S --> R[Repository<br/>JPA, luôn lọc userId]
    S --> G[AiGateway]
    R --> DB[(PostgreSQL)]
```

Quy tắc phụ thuộc:
- `controller` → `service` → `repository` / `domain` / `ai`. Không gọi ngược chiều.
- `domain` không phụ thuộc gì ngoài JDK (`java.time`, `java.util`). Thời gian truyền vào qua tham số hoặc `Clock`, không gọi `LocalDate.now()` trực tiếp.
- Controller không trả `@Entity`, luôn trả DTO (Java `record`).

---

## 4. Thiết kế cơ sở dữ liệu

### 4.1. Quy ước
- Tên bảng, cột: `snake_case`, bảng số ít (`word`, `category`).
- Khóa chính: `uuid` (sinh bằng `gen_random_uuid()`). Không dùng ID tăng dần để không lộ quy mô và khó đoán.
- Thời điểm: `timestamptz` (lưu UTC). Ngày theo người dùng: `date`.
- Mọi bảng dữ liệu người dùng có `user_id uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE` ⇒ xóa tài khoản xóa sạch dữ liệu.
- Giới hạn độ dài trong PRD 6.5 được ràng buộc **ở cả 2 nơi**: Bean Validation (DTO) và `CHECK` trong DB.

### 4.2. Sơ đồ quan hệ (ERD)

```mermaid
erDiagram
    app_user ||--o{ category : owns
    app_user ||--o{ word : owns
    category ||--o{ word : contains
    word ||--o{ word_meaning : has
    app_user ||--o{ review_session : runs
    review_session ||--o{ review_session_item : contains
    word ||--o{ review_session_item : "is tested in"
    app_user ||--o{ study_day : "learns on"
    app_user ||--o{ grammar_topic : "owns (custom)"
    grammar_topic ||--o{ grammar_progress : tracked
    app_user ||--o{ grammar_progress : tracks
    app_user ||--o{ conversation : has
    conversation ||--o{ chat_message : contains
    shadowing_lesson ||--o{ shadowing_sentence : contains
    app_user ||--o{ shadowing_attempt : records
    shadowing_lesson ||--o{ shadowing_attempt : "attempted in"
    app_user ||--o{ ai_usage_daily : consumes
```

### 4.3. Các bảng chính

**Tài khoản**

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `app_user` | `id`, `username`, `display_name`, `password_hash`, `daily_goal` (mặc định 25), `timezone` (mặc định `Asia/Ho_Chi_Minh`), `theme` (`LIGHT`/`DARK`/`SYSTEM`), `created_at` | Unique index trên `lower(username)` ⇒ không phân biệt hoa thường |
| `spring_session`, `spring_session_attributes` | Do Spring Session JDBC quản lý | Phiên lưu ở DB, khởi động lại server không mất phiên |
| `login_attempt` | `username_key`, `ip`, `attempted_at`, `success` | Giới hạn đăng nhập sai |

**Từ vựng & ôn tập**

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `category` | `id`, `user_id`, `name`, `description`, `created_at` | Unique `(user_id, lower(name))`. Tối đa 100/người |
| `word` | `id`, `user_id`, `category_id`, `term`, `part_of_speech`, `example`, `example_meaning`, `box` (0–5), `next_review_at`, `last_reviewed_at`, `created_at` | `part_of_speech`: `VERB, NOUN, ADJECTIVE, ADVERB, PHRASAL_VERB, PHRASE`. Tối đa 5.000/người. Index `(user_id, next_review_at)` |
| `word_meaning` | `id`, `word_id`, `meaning`, `position` | Nhiều nghĩa chấp nhận (tách theo dấu phẩy khi nhập) |
| `review_session` | `id`, `user_id`, `mode`, `scope`, `scope_category_id`, `status` (`IN_PROGRESS`/`COMPLETED`), `current_index`, `started_at`, `completed_at`, `parent_session_id` | `mode`: `FLASHCARD, DAILY, WEEKLY, RANDOM, CATEGORY`. `scope`: `DUE_TODAY, LEARNED_TODAY, ALL, CATEGORY` (ô "Phạm vi" trên thiết kế). `parent_session_id` dùng cho "Ôn lại N từ sai" |
| `review_session_item` | `id`, `session_id`, `word_id`, `position`, `answer_text`, `flashcard_rating`, `is_correct`, `answered_at`, `box_before`, `box_after` | Lưu từng câu ⇒ tải lại trang không mất tiến độ |
| `study_day` | `user_id`, `day` (date), `words_reviewed`, `words_added` | PK `(user_id, day)`. Dùng cho streak, lịch học, tiến độ ngày |

**Ngữ pháp**

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `grammar_topic` | `id`, `kind` (`TENSE`/`CUSTOM`), `owner_user_id` (NULL với 12 thì), `title_vi`, `title_en`, `formula`, `description`, `example`, `sort_order`, `created_at` | `CHECK`: `kind='TENSE'` ⇔ `owner_user_id IS NULL`. 12 thì seed bằng migration. Tối đa 200 `CUSTOM`/người |
| `grammar_progress` | `user_id`, `topic_id`, `status` (`NOT_STARTED`/`REVIEWING`/`LEARNED`), `updated_at` | PK `(user_id, topic_id)`. Không có dòng ⇒ `NOT_STARTED` |

**AI, dịch, shadowing**

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `conversation` | `id`, `user_id`, `topic_input`, `topic_en`, `topic_vi`, `character_name`, `created_at`, `updated_at` | `topic_input` là chữ người dùng gõ; AI chuẩn hóa thành `topic_en`/`topic_vi` và chọn `character_name` (phụ đề "Nhân vật: Barista tại quán cà phê • Chủ đề: Ordering Coffee") |
| `chat_message` | `id`, `conversation_id`, `role` (`USER`/`ASSISTANT`), `content`, `suggestions` (`jsonb`), `created_at` | `suggestions`: 3 câu gợi ý kèm nghĩa |
| `ai_usage_daily` | `user_id`, `day`, `chat_count`, `translate_count` | Hạn mức 100/ngày mỗi loại |
| `ai_cost_daily` | `day`, `input_tokens`, `output_tokens`, `estimated_cost_usd` | Trần chi phí toàn hệ thống |
| `shadowing_lesson` | `id`, `topic` (`OFFICE`/`IELTS`/`DAILY`), `title`, `accent` (`en-US`), `sort_order` | Nội dung hệ thống, seed bằng migration. Thời lượng bài = tổng `duration_ms` các câu (PRD 8.1 #6) |
| `shadowing_sentence` | `id`, `lesson_id`, `position`, `text_en`, `text_vi`, `duration_ms`, `audio_url` (NULL ở v1) | `duration_ms` là thời lượng chuẩn ở tốc độ 1.0x, dùng cho thanh thời gian "00:14 / 00:48" và điểm Tốc độ. `audio_url` để dành khi chuyển sang file âm thanh thật |
| `shadowing_attempt` | `id`, `user_id`, `lesson_id`, `pronunciation_score`, `speed_score`, `total_score`, `created_at` | Không lưu file ghi âm ở v1 |

> Lịch sử dịch **không lưu** ở v1 (PRD không yêu cầu), chỉ đếm hạn mức.

---

## 5. Thiết kế API

### 5.1. Quy ước chung
- Tiền tố: `/api/v1`. JSON, tên trường `camelCase`.
- Lỗi theo chuẩn **RFC 9457 `ProblemDetail`**, thêm trường `code` (ví dụ `VALIDATION_ERROR`, `CATEGORY_NAME_DUPLICATED`, `AI_QUOTA_EXCEEDED`, `AI_UNAVAILABLE`) và `errors` (lỗi theo từng trường). Thông báo tiếng Việt do **frontend** hiển thị dựa trên `code`.
- Phân trang: `?page=0&size=10`, trả `{ items, page, size, totalItems, totalPages }`.
- Không bao giờ nhận `userId` từ client. Tài nguyên không thuộc người dùng hiện tại ⇒ trả **404** (không phải 403, tránh lộ sự tồn tại).

### 5.2. Danh sách endpoint

| Nhóm | Method & đường dẫn | Mô tả |
|---|---|---|
| Auth | `GET /auth/csrf` | Khởi tạo cookie CSRF |
| | `POST /auth/register` | Đăng ký, tự đăng nhập |
| | `POST /auth/login` | Đăng nhập |
| | `POST /auth/logout` | Đăng xuất |
| | `GET /auth/me` | Người dùng hiện tại |
| User | `GET/PATCH /users/me/settings` | Tên hiển thị, mục tiêu ngày, múi giờ, giao diện |
| | `POST /users/me/password` | Đổi mật khẩu |
| | `DELETE /users/me` | Xóa tài khoản & toàn bộ dữ liệu (yêu cầu nhập lại mật khẩu) |
| Layout | `GET /me/header` | Dữ liệu dùng chung cho Sidebar/Topbar: tên, chữ viết tắt avatar, mục tiêu ngày, streak |
| Dashboard | `GET /dashboard` | Lời chào, số từ cần ôn, tiến độ ngày (`reviewedToday/dailyGoal`), 1 từ mẫu cho thẻ flashcard, trạng thái 4 kỹ năng, 3 danh mục nhiều từ cần ôn nhất |
| | `GET /dashboard/calendar?month=2026-12` | Ngày đã học trong tháng + "Ngày đã vào học X / Y ngày" |
| Category | `GET /categories?filter=ALL\|DUE_TODAY\|MASTERED` | `items[]` (số từ, số cần ôn, % đã thuộc, `completedToday`) + `summary` (`totalWords`, `dueToday`, `mastered`) cho 3 chip lọc |
| | `GET /categories/options` | Danh sách gọn `{id, name, wordCount}` cho các ô chọn danh mục |
| | `POST /categories`, `GET/PUT/DELETE /categories/{id}` | |
| Word | `GET /categories/{id}/words?page=&size=10&q=` | Bảng từ của danh mục đang chọn, `q` cho ô "Tìm từ vựng hoặc nghĩa..." |
| | `GET /words/recent?limit=5` | "Vừa thêm gần đây" (kèm `createdAt` để hiện "2 phút trước") |
| | `POST /words`, `GET/PUT/DELETE /words/{id}` | |
| Review | `GET /review-sessions/scopes?mode=` | Các lựa chọn ô "Phạm vi" kèm số từ, ví dụ "Từ học hôm nay (4 từ)", "Giao tiếp công sở (6 từ)" |
| | `POST /review-sessions` | Body: `mode`, `scope`, `categoryId?` ⇒ tạo phiên (≤ 50 từ) |
| | `GET /review-sessions/active` | Lấy phiên đang dở (khôi phục khi tải lại trang) |
| | `GET /review-sessions/{id}` | Từ hiện tại, tiến độ `k / N`, thống kê realtime, hàng đợi "Từ tiếp theo" (3 từ) |
| | `POST /review-sessions/{id}/answers` | Body: `itemId`, `answerText` **hoặc** `flashcardRating` ⇒ kết quả chấm, nghĩa đúng, thống kê mới |
| | `GET /review-sessions/{id}/summary` | Bảng tổng hợp |
| | `POST /review-sessions/{id}/retry-wrong` | Tạo phiên mới từ các từ sai |
| Grammar | `GET /grammar?kind=TENSE\|CUSTOM` | Kèm trạng thái học của người dùng |
| | `GET /grammar/{id}` | Chi tiết |
| | `POST /grammar`, `PUT/DELETE /grammar/{id}` | Chỉ với `CUSTOM` của chính mình |
| | `PUT /grammar/{id}/progress` | Body: `status` |
| Search | `GET /search?q=` | Gợi ý từ vựng + ngữ pháp, tối đa 10 kết quả |
| Translation | `POST /translations` | Body: `text`, `direction` (`EN_VI`/`VI_EN`) ⇒ `translation`, `highlights[]` |
| Chat | `GET /conversations`, `GET /conversations/{id}` | Lịch sử |
| | `POST /conversations` | Body: `topicInput` ⇒ AI chọn nhân vật, chuẩn hóa chủ đề, trả lời chào đầu tiên + 3 gợi ý |
| | `POST /conversations/{id}/messages` | **SSE stream** câu trả lời |
| | `GET /chat/suggested-topics` | 3 chủ đề gợi ý |
| Shadowing | `GET /shadowing/lessons?topic=`, `GET /shadowing/lessons/{id}` | |
| | `POST /shadowing/lessons/{id}/attempts` | Lưu điểm do trình duyệt tính |
| Hệ thống | `GET /actuator/health` | Health check (không public chi tiết) |

### 5.3. Quy tắc dữ liệu trả về cho màn kiểm tra
- Chế độ **gõ nghĩa**: `GET /review-sessions/{id}` **không** trả nghĩa của từ hiện tại, chỉ trả `term`, `partOfSpeech`, `categoryName`, `example` (cho nút *Gợi ý*). Nghĩa đúng chỉ trả về trong response của `POST /answers`. Chấm bài **luôn ở backend**.
- Chế độ **Flashcard**: trả kèm nghĩa và câu ví dụ để lật thẻ ngay, không cần gọi thêm API.
- Thống kê "Kết quả phiên học" (`% đúng`, `Đã thuộc / Cần ôn / Chưa nhớ`) đếm theo **trạng thái của từ sau khi chấm** (`box_after` ⇒ nhãn ở mục 7.2), backend tính sẵn để FE chỉ hiển thị.

### 5.4. Hợp đồng FE–BE
- Backend xuất OpenAPI tại `/v3/api-docs` (chỉ bật ở dev).
- Frontend chạy `npm run gen:api` (dùng `openapi-typescript`) để sinh `src/lib/api/schema.d.ts`. Không viết tay kiểu dữ liệu API.

---

## 6. Bảo mật

### 6.1. Xác thực & phiên
- **Spring Security** với form-login dạng JSON (custom `AuthenticationFilter` hoặc endpoint `/auth/login` gọi `AuthenticationManager`).
- **Phiên server-side** bằng Spring Session JDBC. Cookie `SESSION`: `HttpOnly`, `Secure` (prod), `SameSite=Lax`, hết hạn sau 30 ngày không hoạt động.
- Đổi session ID sau khi đăng nhập (chống session fixation, mặc định của Spring Security).
- Mật khẩu băm bằng **argon2id**: `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()` (cần thư viện `bcprov` của BouncyCastle).
- Đăng nhập sai: chỉ trả 1 thông báo chung (`INVALID_CREDENTIALS`). Giới hạn **5 lần sai / 15 phút** theo `lower(username)` và theo IP, lưu ở bảng `login_attempt` ⇒ vượt thì trả `429` với `Retry-After`.

### 6.2. CSRF
- `CookieCsrfTokenRepository.withHttpOnlyFalse()`: server đặt cookie `XSRF-TOKEN`, FE đọc và gửi header `X-XSRF-TOKEN` cho mọi request thay đổi dữ liệu (`POST/PUT/PATCH/DELETE`).
- FE gọi `GET /auth/csrf` một lần khi khởi động app.

### 6.3. Cách ly dữ liệu người dùng
1. `userId` **chỉ** lấy từ `SecurityContext` qua annotation `@CurrentUser UUID userId`.
2. Mọi method repository của dữ liệu người dùng phải có `userId` trong điều kiện:
   ```java
   Optional<Word> findByIdAndUserId(UUID id, UUID userId);
   Page<Word> findByCategoryIdAndUserId(UUID categoryId, UUID userId, Pageable pageable);
   ```
   **Cấm** dùng `findById(id)` cho dữ liệu người dùng.
3. Không tìm thấy (hoặc của người khác) ⇒ `ResourceNotFoundException` ⇒ HTTP 404.
4. Integration test bắt buộc: người dùng A gọi mọi endpoint với ID của người dùng B ⇒ luôn 404 (tiêu chí nghiệm thu 2).

### 6.4. Khác
- Bí mật (khóa API, mật khẩu DB) chỉ qua **biến môi trường**. Có `.env.example`, `.env` nằm trong `.gitignore`.
- Không log mật khẩu, nội dung chat, tên đăng nhập ở mức INFO.
- Header bảo mật qua Nginx: `Content-Security-Policy`, `X-Content-Type-Options`, `Referrer-Policy`, `Strict-Transport-Security`.

---

## 7. Logic nghiệp vụ cốt lõi (package `domain`)

Tất cả là lớp thuần, có unit test bao phủ đầy đủ các trường hợp trong PRD.

### 7.1. `AnswerGrader` - chấm bài gõ nghĩa (PRD 4.4)
```java
public final class AnswerGrader {
    /** Trả true nếu answer khớp ít nhất một nghĩa chấp nhận. */
    public static boolean isCorrect(String answer, List<String> acceptedMeanings) { ... }
}
```
Thuật toán:
1. `normalize(s)`: chữ thường → bỏ dấu tiếng Việt (`Normalizer` NFD + bỏ dấu kết hợp, `đ`→`d`) → bỏ dấu câu → gộp khoảng trắng → `trim`.
2. Câu trả lời rỗng sau chuẩn hóa ⇒ sai.
3. Với mỗi nghĩa `m` (đã chuẩn hóa), đúng nếu một trong các điều kiện:
   - `a.equals(m)`
   - `a.contains(m)` (câu trả lời chứa trọn đáp án)
   - `m.contains(a)` **và** `a.length() >= 3` **và** `a.length() >= 0.6 * m.length()`

### 7.2. `LeitnerScheduler` - lịch ôn tập
```java
public record ReviewOutcome(int newBox, Instant nextReviewAt) {}

public final class LeitnerScheduler {
    static final int[] INTERVAL_DAYS = {0, 1, 3, 7, 14, 30};
    public ReviewOutcome apply(int currentBox, ReviewResult result, LocalDate todayInUserTz, ZoneId zone) { ... }
}
```

| Kết quả | Hộp mới |
|---|---|
| Gõ đúng / Flashcard "Đã thuộc" | `min(box + 1, 5)` |
| Gõ sai / Flashcard "Chưa nhớ" | `0` |
| Flashcard "Cần ôn thêm" | `max(box, 1)` |

- `nextReviewAt` = đầu ngày (`00:00`) của `today + INTERVAL_DAYS[newBox]` theo múi giờ người dùng, đổi sang `Instant`.
- Từ mới: `box = 0`, `next_review_at = thời điểm tạo` ⇒ đến hạn ngay trong ngày.
- **Đến hạn hôm nay**: `next_review_at < đầu ngày mai` theo múi giờ người dùng (bao gồm cả từ quá hạn).
- Trạng thái hiển thị: hộp 0 ⇒ *Chưa nhớ*, hộp 1–2 ⇒ *Cần ôn*, hộp 3–5 ⇒ *Đã thuộc*.

### 7.3. `StreakCalculator`
```java
public static int currentStreak(Set<LocalDate> studyDays, LocalDate today) { ... }
```
- Nếu `today` có học ⇒ đếm lùi từ `today`. Nếu không nhưng `today - 1` có học ⇒ đếm lùi từ hôm qua. Ngược lại ⇒ 0.
- Ngày học = ngày có ít nhất 1 từ được ôn hoặc được thêm (cập nhật `study_day` bằng `INSERT ... ON CONFLICT DO UPDATE` trong cùng transaction với thao tác ôn/thêm).

### 7.4. Chọn từ cho phiên ôn tập (`review` service)

| Chế độ | Truy vấn (luôn kèm `user_id`) | Thứ tự |
|---|---|---|
| `FLASHCARD` | Đến hạn hôm nay, tùy chọn lọc `category_id` | `next_review_at` tăng dần |
| `DAILY` | `created_at` hoặc `last_reviewed_at` trong hôm nay, **hoặc** đến hạn hôm nay | Ngẫu nhiên |
| `WEEKLY` | Thêm trong 7 ngày qua, **hoặc** có `review_session_item.is_correct = false` trong 7 ngày qua | Ngẫu nhiên |
| `RANDOM` | Toàn bộ kho | Ngẫu nhiên, lấy 10 |
| `CATEGORY` | Mọi từ của danh mục đã chọn | Ngẫu nhiên |

- Ô **Phạm vi** trên thiết kế (`GET /review-sessions/scopes`) thu hẹp tập từ ở trên:
  - `FLASHCARD`: "Tất cả danh mục (N từ)" hoặc từng danh mục; N = số từ **đến hạn** trong phạm vi đó.
  - `DAILY`: "Từ học hôm nay (N từ)" (`LEARNED_TODAY`), "Tất cả danh mục" hoặc từng danh mục (`DUE_TODAY`, có thể lọc danh mục).
  - `CATEGORY`: bắt buộc chọn danh mục rồi bấm *Đồng ý* mới tạo phiên.
- Giới hạn tối đa **50 từ/phiên**. Danh sách từ được "chụp" vào `review_session_item` khi tạo phiên.
- Mỗi người chỉ có **1 phiên `IN_PROGRESS`** tại một thời điểm; tạo phiên mới thì phiên cũ được đóng.
- Đếm ngược 3 giây tự chuyển từ là logic **frontend**; backend chỉ nhận câu trả lời.

### 7.5. `GrammarTitleParser`
- `"Câu điều kiện loại 2 (Second Conditional)"` ⇒ `titleVi = "Câu điều kiện loại 2"`, `titleEn = "Second Conditional"` (lấy cặp ngoặc **cuối cùng**). Không có ngoặc ⇒ `titleEn = null`.
- Trường *Ví dụ* lưu nguyên một chuỗi như người dùng nhập. API trả thêm `exampleEn` và `exampleVi` đã tách sẵn (dòng đầu là câu tiếng Anh, phần trong ngoặc đơn ở dòng sau là nghĩa), vì thẻ ở màn Danh sách hiển thị hai phần này thành 2 dòng riêng. Không tách được ⇒ `exampleVi = null`, hiển thị nguyên chuỗi.

---

## 8. Tích hợp AI

### 8.1. Thiết kế
```java
public interface AiGateway {
    TranslationResult translate(String text, Direction direction);
    void streamChat(ChatContext context, ChatStreamListener listener); // delta, suggestions, done, error
}
```
- Hiện thực mặc định: `AnthropicAiGateway` dùng Anthropic Java SDK. Model cấu hình qua biến môi trường `AI_MODEL` (mặc định dòng Haiku để tiết kiệm chi phí).
- Test dùng `FakeAiGateway`, không gọi API thật.
- Prompt template đặt trong `resources/prompts/`, không hard-code trong Java.

### 8.2. Quyền riêng tư
- `ChatContext` chỉ chứa chủ đề, lịch sử tin nhắn của hội thoại; **không** chứa `username`, `displayName` hay `userId` (PRD 6.2).

### 8.3. Hạn mức & trần chi phí (PRD 4.6, 4.7, 6.4)
1. `AiQuotaService`: kiểm tra và tăng `ai_usage_daily` (100 chat/ngày, 100 dịch/ngày) bằng `UPDATE ... WHERE count < limit RETURNING`, tránh race condition. Vượt ⇒ `429 AI_QUOTA_EXCEEDED`.
2. `AiCostGuard`: sau mỗi lần gọi, cộng token vào `ai_cost_daily`. Trước khi gọi, nếu chi phí hôm nay ≥ `AI_DAILY_COST_CAP_USD` (mặc định `0.66` ≈ 20 USD/tháng) ⇒ `503 AI_DISABLED`, FE hiện thông báo thân thiện và ẩn nút gửi.
3. Lỗi/timeout từ Anthropic ⇒ `502 AI_UNAVAILABLE`. Timeout: 30 giây. Không ảnh hưởng tới các module khác.

### 8.4. Streaming chat (SSE)

```mermaid
sequenceDiagram
    participant FE as React
    participant BE as Spring Boot
    participant AI as Anthropic
    FE->>BE: POST /conversations/{id}/messages (X-XSRF-TOKEN)
    BE->>BE: Kiểm tra quyền sở hữu, hạn mức, trần chi phí
    BE->>BE: Lưu tin nhắn USER
    BE->>AI: messages.stream(...)
    loop Từng đoạn
        AI-->>BE: text delta
        BE-->>FE: event: delta
    end
    BE->>BE: Tách 3 câu gợi ý (JSON cuối câu trả lời)
    BE->>BE: Lưu tin nhắn ASSISTANT + suggestions
    BE-->>FE: event: suggestions
    BE-->>FE: event: done
```

- Backend trả `SseEmitter` (Spring MVC + virtual threads), `Content-Type: text/event-stream`.
- Vì cần `POST` và header CSRF, FE **không dùng `EventSource`** mà đọc `response.body` bằng `ReadableStream` (`lib/api/sse.ts`).
- Prompt yêu cầu model trả lời hội thoại, sau đó một khối `<suggestions>[{ "en": "...", "vi": "..." }]</suggestions>`. Backend không stream phần khối này cho FE mà parse và gửi qua event `suggestions`.
- Tin nhắn lỗi: FE giữ nguyên nội dung đã nhập, hiện nút *Gửi lại*.
- **Mở đầu hội thoại** (`POST /conversations`, không stream): model trả JSON `{ characterName, topicEn, topicVi, greeting, suggestions[3] }`. Backend lưu `conversation` và tin nhắn chào đầu tiên. Màn *Chat AI* ban đầu hiện 3 chủ đề gợi ý (EN + VI) lấy từ `GET /chat/suggested-topics` (danh sách cố định trong cấu hình, không gọi AI).
- Panel *Gợi ý* bên phải luôn hiển thị `suggestions` của tin nhắn AI mới nhất. Bấm một gợi ý chỉ điền vào ô chat.

### 8.5. Dịch
- Non-streaming. Model trả JSON `{ "translation": "...", "highlights": [{ "term": "...", "meaning": "..." }] }`. Backend validate JSON, lỗi parse ⇒ `502 AI_UNAVAILABLE`.
- Nút *Lưu vào danh mục* ở FE gọi lại `POST /words` bình thường.

---

## 9. Frontend

### 9.1. Nguyên tắc
- **Server state** (dữ liệu từ API) quản lý bằng TanStack Query. **UI state** cục bộ dùng `useState`/`useReducer`. Không dùng Redux ở v1.
- Mỗi feature có `api.ts` (hàm gọi API) và `hooks.ts` (`useCategories`, `useCreateWord`...). Component không gọi `fetch` trực tiếp.
- Sau mutation, `invalidateQueries` các key liên quan (ví dụ thêm từ ⇒ invalidate `dashboard`, `categories`, `words`).
- Form: React Hook Form + Zod, schema Zod khớp giới hạn PRD 6.5.

### 9.2. Định tuyến

Bảng dưới ánh xạ **19 màn hình Stitch** (lưu tại `.stitch/designs/`) sang route. Một số file Stitch chỉ là **trạng thái** của cùng một màn hình, không phải route riêng.

| Route | Màn hình | File thiết kế | Topbar |
|---|---|---|---|
| `/login` | Đăng nhập | `login.html` | Không có (trang public, căn giữa) |
| `/register` | Đăng ký | `register.html` | Không có |
| `/` | Tổng quan | `dashboard.html` | Đầy đủ |
| `/categories` | Quản lý danh mục (bố cục 2 cột: danh sách danh mục + bảng từ của danh mục đang chọn) | `categories.html` | Đầy đủ |
| `/categories/:id` | Như trên, chọn sẵn danh mục `:id` (giữ lựa chọn khi tải lại trang) | `categories.html` | Đầy đủ |
| `/categories/new` | Tạo danh mục (form + xem trước) | `category-create.html` | Quay lại |
| `/words/new?categoryId=` | Thêm từ mới (form + xem trước + vừa thêm gần đây) | `word-create.html` | Quay lại |
| `/review?mode=flashcard\|daily\|weekly\|random\|category` | Kiểm tra & Flashcard: chip chọn chế độ, ô Phạm vi, làm bài, panel kết quả + hàng đợi | `review-flashcard.html`, `review-daily.html`, `review-by-category.html`, `review-answer-correct.html`, `review-answer-wrong.html` | Đầy đủ |
| `/review/sessions/:id/summary` | Tổng hợp kết quả | `review-summary.html` | Quay lại |
| `/grammar?tab=tenses\|structures` | Danh sách ngữ pháp (2 tab) | `grammar-list.html` | Đầy đủ |
| `/grammar/:id` | Chi tiết cấu trúc | `grammar-detail.html` | Quay lại |
| `/grammar/new`, `/grammar/:id/edit` | Thêm / sửa cấu trúc | `grammar-create.html` | Quay lại |
| `/translate` | Dịch tiếng Anh | `translation.html` | Đầy đủ |
| `/shadowing?topic=&lesson=` | Shadowing | `shadowing.html` | Đầy đủ |
| `/chat`, `/chat/:conversationId` | Chat AI (chưa chọn chủ đề / đang hội thoại) | `chat-start.html`, `chat-conversation.html` | Đầy đủ |
| `/settings` | Cài đặt | *Chưa có thiết kế* (PRD 8.1 #8) | Quay lại |

- Màn hình Kiểm tra là **một trang có máy trạng thái** (`useReducer`): `chọn chế độ → chọn phạm vi → đang làm → phản hồi (đếm ngược 3 giây) → hết phiên`. Hết phiên thì chuyển sang route Tổng hợp. Phiên đang dở được khôi phục từ `GET /review-sessions/active`.
- "Thêm từ mới" và "Tạo danh mục mới" có **cả hai dạng**: hộp thoại nhanh (từ Topbar, Tổng quan, Quản lý danh mục) và trang đầy đủ. Hai dạng dùng chung schema Zod và hook `useCreateWord` / `useCreateCategory`.

- `RequireAuth` gọi `GET /auth/me`; `401` ⇒ chuyển về `/login` (tiêu chí nghiệm thu 1).
- Chi tiết ngữ pháp lấy dữ liệu theo `:id` từ API, không truyền dữ liệu qua URL/state (PRD 4.5).

### 9.3. Design system
Nguồn token: `docs/DESIGN.md` (file `lexiflow_design_system.md` xuất từ Stitch). Đây là bảng màu Material 3 đầy đủ cho cả sáng và tối.

**Đặt tên token theo ngữ nghĩa, không theo chế độ.** HTML Stitch dùng class kiểu `bg-light-primary`, `text-light-on-surface` (gắn chữ `light-` vào tên). Khi chuyển sang React, **bỏ tiền tố `light-`/`dark-`**:

```css
/* styles/tokens.css (Tailwind v4) */
@theme {
  --color-primary: #006948;
  --color-on-primary: #FFFFFF;
  --color-surface: #F5FBF5;
  --color-surface-container-lowest: #FFFFFF;
  --color-on-surface: #171D19;
  --color-outline-variant: #BCCAC0;
  --color-accent: #F59E0B;
  --color-success: #059669;
  /* ... đủ các token trong DESIGN.md ... */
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

⇒ Class `bg-light-primary` trong Stitch thành `bg-primary` trong React và tự đổi màu khi bật chế độ tối. Không viết `dark:` lặp lại ở từng component.

- Typography: tạo class tiện ích theo thang chữ trong `DESIGN.md` (`text-display-lg`, `text-headline-md`, `text-title-lg`, `text-body-md`, `text-label-sm`, `text-mono-md`...). Số liệu luôn có `tabular-nums`.
- Bo góc: thẻ 16px (`rounded-lg`), ô nhập 12px (`rounded-md`), nút/chip `rounded-full`.
- Motion: `120ms ease-out` đổi trạng thái; `220ms cubic-bezier(0.2,0,0,1)` mở lớp phủ; `150ms` đóng. Tắt khi `prefers-reduced-motion`.
- Chế độ tối: class `dark` trên `<html>`, lưu lựa chọn trong cài đặt người dùng (`theme`).
- Sidebar: thiết kế Stitch đang dùng `w-64` (256px), PRD và `DESIGN.md` ghi **240px** ⇒ dùng **240px**.
- Component shadcn/ui được chỉnh theo token trên, không dùng bảng màu mặc định của shadcn.

### 9.4. Trợ năng (WCAG 2.2 AA)
- Mọi tương tác dùng được bằng bàn phím; thẻ bấm được là `<button>`/`<a>` hoặc có `role`, `tabIndex`, xử lý Enter/Space.
- Ô nhập có `<label>`, lỗi gắn `aria-describedby`. Kết quả chấm bài thông báo qua `aria-live="polite"`.
- Trạng thái không chỉ dựa vào màu (có icon + chữ).
- Mỗi màn hình có trạng thái **trống, đang tải, lỗi**.
- Playwright + `@axe-core/playwright` chạy trên mọi trang trong CI.

### 9.5. Web Speech API (`lib/speech`)
- **Phát âm từ** (nút loa ở thẻ từ, flashcard, ô dịch): `speechSynthesis` với giọng `en-US`.
- **Trình phát Shadowing**: thiết kế có nút Play, chọn tốc độ 0.75x / 1.0x / 1.25x, thanh thời gian "00:14 / 00:48" và làm nổi câu đang phát. Ở v1:
  - Phát **từng câu** bằng `SpeechSynthesisUtterance` (`lang = en-US`, `rate` = tốc độ đã chọn). Hết câu thì tự phát câu sau và đổi câu được làm nổi.
  - Thời gian hiển thị tính từ `duration_ms` của các câu (chia cho tốc độ), vì `speechSynthesis` không cho biết thời lượng thật.
  - Chọn giọng: ưu tiên giọng `en-US` của Google/Microsoft nếu trình duyệt có, để giọng ổn định giữa các lần nghe.
  - Nếu sau này có file âm thanh (`audio_url`), dùng `<audio>` với `playbackRate`, giao diện không phải đổi.
- **Ghi âm**: `getUserMedia` + `MediaRecorder`, hiện "Đang ghi âm..." (xử lý trường hợp người dùng từ chối micro).
- **Chấm điểm Shadowing** (chỉ Chrome/Edge): `SpeechRecognition` lấy transcript, so khớp với câu gốc:
  - *Phát âm* = tỷ lệ từ khớp (so sánh theo từ sau chuẩn hóa).
  - *Tốc độ* = so sánh thời lượng nói với `duration_ms` của câu.
  - *Tổng* = trung bình có trọng số. Công thức đặt trong `features/shadowing/scoring.ts`, có unit test.
  - Thiết kế có ô **Ngữ điệu (85%)** nhưng PRD để sau v1 ⇒ **ẩn ô này**, chỉ hiện Phát âm, Tốc độ và Tổng.
- Trình duyệt không hỗ trợ ⇒ hiện thông báo rõ ràng, vẫn cho nghe.

### 9.6. Component dùng chung (rút ra từ thiết kế Stitch)
`DESIGN.md` nhắc tới sticker sheet `components/*.html` nhưng file zip không có, nên danh sách dưới đây được rút ra từ 19 màn hình.

| Component | Dùng ở | Ghi chú |
|---|---|---|
| `AppShell` | Mọi trang sau đăng nhập | Sidebar trái + Topbar + vùng nội dung tối đa 1200px |
| `Sidebar` | | Logo, 7 mục điều hướng (icon Material Symbols), `aria-current="page"` ở mục đang mở, cuối là avatar chữ viết tắt + tên + "Mục tiêu: 25 từ/ngày" |
| `Topbar` (biến thể đầy đủ) | Tổng quan, Danh mục, Kiểm tra, Ngữ pháp, Dịch, Shadowing, Chat | Tiêu đề + mô tả trang, ô tìm kiếm, `StreakBadge`, nút *Thêm từ mới* |
| `Topbar` (biến thể quay lại) | Tạo danh mục, Thêm từ, Thêm/Chi tiết ngữ pháp, Tổng hợp | Nút mũi tên quay lại, tiêu đề + mô tả, `StreakBadge` |
| `StreakBadge` | Topbar | Icon `local_fire_department` màu accent + "14 ngày" |
| `GlobalSearch` | Topbar | Combobox có gợi ý, dùng bàn phím (`role="combobox"`) |
| `ChipGroup` | Chế độ ôn tập, bộ lọc danh mục, từ loại, chủ đề Shadowing, tốc độ, trạng thái ngữ pháp | Chip dạng viên thuốc, `aria-pressed` |
| `StatusBadge` | Từ (*Chưa nhớ / Cần ôn / Đã thuộc*), ngữ pháp (*Chưa học / Đang ôn / Đã học*) | Có icon + chữ, không chỉ dùng màu |
| `WordCard` / `FlashCard` | Tổng quan, Flashcard, xem trước Thêm từ | Lật thẻ bằng `transform` 220ms |
| `GrammarCard` | Danh sách ngữ pháp, xem trước Thêm cấu trúc | Công thức dùng font mono màu primary |
| `PreviewPanel` | Tạo danh mục, Thêm từ, Thêm cấu trúc | Cập nhật realtime theo `watch()` của React Hook Form |
| `SessionStatsPanel` | Kiểm tra, Tổng hợp | % đúng + 3 số đếm |
| `UpNextQueue` | Kiểm tra | "Từ tiếp theo" (3 từ) |
| `SpeakButton` | Mọi nơi có nút loa | Gọi `lib/speech`, có `aria-label` |
| `StudyCalendar` | Tổng quan | Lưới tháng T2–CN, đánh dấu ngày đã học |
| `ConfirmDialog` | Xóa danh mục, từ, cấu trúc, tài khoản | |
| `EmptyState`, `ErrorState`, `Skeleton` | Mọi màn hình | Thiết kế Stitch chưa có, tự thiết kế theo token |

### 9.7. Cách dùng file thiết kế khi code
- File trong `.stitch/designs/` là **bản tham chiếu**: xem bố cục, khoảng cách, class Tailwind và chữ trên giao diện. Không copy nguyên file vào `frontend/`.
- Khi chuyển một màn hình sang React:
  1. Tách thành component theo mục 9.6.
  2. Đổi class `*-light-*` thành token ngữ nghĩa (mục 9.3).
  3. Thay dữ liệu mẫu (Minh Anh, 18 từ, 14 ngày, 142 từ...) bằng dữ liệu từ API.
  4. Giữ nguyên `aria-*` mà Stitch đã có, bổ sung chỗ còn thiếu.
- Chữ trên giao diện lấy theo **PRD** khi hai bên khác nhau (mục 9.8).

### 9.8. Điểm khác nhau giữa thiết kế Stitch và PRD (ưu tiên PRD)

| # | Thiết kế Stitch | Cách làm |
|---|---|---|
| 1 | 19 file HTML (PRD ghi 17 màn hình) | Một số file là trạng thái của cùng màn hình (bảng 9.2). Cập nhật PRD sau |
| 2 | Thêm cấu trúc ngữ pháp có ô *Phân loại* | Bỏ ô này (PRD 4.5) |
| 3 | Danh sách ngữ pháp dùng nhãn "Đã nắm" | Dùng "Đã học" |
| 4 | Thêm từ chỉ có 5 từ loại, thiếu *Cụm động từ* | Đủ 6 từ loại |
| 5 | Shadowing có điểm *Ngữ điệu* | Ẩn ở v1 |
| 6 | Màn Dịch thiếu nút lưu từ nổi bật | Thêm nút *Lưu vào danh mục* cho mỗi từ nổi bật (mở `QuickAddWordDialog` điền sẵn) |
| 7 | Phụ đề Dịch "phân tích ... cấu trúc câu", Chat "sửa lỗi câu" | Sửa phụ đề cho khớp tính năng thật |
| 8 | Chat AI chưa có danh sách lịch sử hội thoại | Thêm danh sách hội thoại + nút *Hội thoại mới* (PRD 4.6) |
| 9 | Màn Chi tiết ngữ pháp chưa có nút *Sửa*, *Xóa* | Thêm cho cấu trúc cá nhân |
| 10 | Logo khác nhau: `menu_book` (đăng nhập) và `auto_stories` (sidebar) | Thống nhất dùng `auto_stories` |
| 11 | "Chưa có tài khoản ?", "Sai rồi ! Nghĩa của từ là :" | Sửa thành "Chưa có tài khoản?", "Sai rồi! Nghĩa của từ là:" |
| 12 | Form nhập sẵn giá trị mẫu (Tiếng Anh du lịch, collaborate...) | Form mở ra trống, chỉ có placeholder |
| 13 | Sidebar 256px | 240px |
| 14 | Chưa có màn Cài đặt, trạng thái trống/lỗi, hộp thoại xác nhận xóa | Tự thiết kế theo token |

---

## 10. Thời gian & múi giờ
- Server chạy UTC. DB lưu `timestamptz`.
- `UserTimeService` (bean) cung cấp: `today(userId)`, `startOfDay(date, zone)`, `startOfTomorrow(zone)` dựa trên `app_user.timezone` và một `Clock` được inject (test thay bằng `Clock.fixed`).
- Không gọi `LocalDate.now()` / `Instant.now()` trực tiếp trong service hoặc domain.

---

## 11. Kiểm thử

| Loại | Công cụ | Phạm vi bắt buộc |
|---|---|---|
| Unit (domain) | JUnit 5, AssertJ | `AnswerGrader`, `LeitnerScheduler`, `StreakCalculator`, `GrammarTitleParser`: bao phủ mọi quy tắc PRD |
| Service | JUnit + Mockito | Giới hạn dữ liệu, luồng phiên ôn tập, hạn mức AI |
| Controller | `@WebMvcTest` + MockMvc | Validate, mã lỗi, CSRF, 401 |
| Integration | `@SpringBootTest` + **Testcontainers PostgreSQL** | Migration, truy vấn chọn từ, **cách ly dữ liệu A/B** |
| FE unit/component | Vitest + RTL + MSW | Form, hook, logic chấm Shadowing |
| E2E | Playwright + axe | Luồng chính PRD 3.2, kiểm tra trợ năng |

- Lệnh: `./mvnw verify` (backend), `npm run test`, `npm run test:e2e` (frontend).
- Task chỉ được đánh dấu hoàn thành khi test tương ứng chạy xanh (theo quy tắc agent).

---

## 12. Môi trường & cấu hình

### 12.1. Chạy local
```bash
# 1. Khởi động PostgreSQL
docker compose up -d postgres

# 2. Backend (cổng 8080, profile dev) - Flyway tự chạy migration
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# 3. Frontend (cổng 5173, proxy /api -> 8080)
cd frontend && npm install && npm run dev
```

### 12.2. Biến môi trường

| Biến | Ví dụ | Ghi chú |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/vocasmart` | |
| `DB_USERNAME` / `DB_PASSWORD` | `vocasmart` / *(bí mật)* | |
| `ANTHROPIC_API_KEY` | *(bí mật)* | Không có ⇒ AI tắt, app vẫn chạy |
| `AI_MODEL` | `claude-haiku-5-5` | |
| `AI_DAILY_COST_CAP_USD` | `0.66` | |
| `AI_CHAT_DAILY_LIMIT` / `AI_TRANSLATE_DAILY_LIMIT` | `100` / `100` | |
| `SESSION_COOKIE_SECURE` | `true` (prod) | `false` khi dev HTTP |

### 12.3. Triển khai
- **Backend**: build jar ⇒ Docker image `eclipse-temurin:21-jre`.
- **Frontend**: `npm run build` ⇒ file tĩnh phục vụ bởi **Nginx**, Nginx reverse proxy `/api/` sang backend (tắt buffering cho SSE: `proxy_buffering off`).
- **Database**: PostgreSQL managed hoặc container có volume + backup hằng ngày.
- `docker-compose.yml` profile `full` chạy đủ `postgres`, `backend`, `nginx` để demo.

### 12.4. CI (GitHub Actions)
- `backend.yml`: `./mvnw verify` (bao gồm Testcontainers) khi thay đổi `backend/**` hoặc `database/**`.
- `frontend.yml`: `npm ci`, `lint`, `typecheck`, `test`, `build` khi thay đổi `frontend/**`.
- `e2e.yml`: chạy Playwright trên stack docker compose (chạy cho PR vào `main`).

---

## 13. Quan sát & vận hành
- Spring Boot Actuator: `health`, `info`, `metrics` (chỉ `health` public).
- Log JSON có `requestId` (MDC), không chứa dữ liệu cá nhân hay nội dung chat.
- Metric quan trọng: số lần gọi AI, token, chi phí ước tính/ngày, tỷ lệ lỗi AI, độ trễ token đầu tiên của chat (mục tiêu < 3 giây).

---

## 14. Hiệu năng
- Index: `word(user_id, next_review_at)`, `word(user_id, category_id)`, `word(user_id, created_at)`, `study_day(user_id, day)`, GIN `pg_trgm` trên `unaccent(lower(term))` và nghĩa cho tìm kiếm.
- Dashboard tổng hợp bằng ít truy vấn `COUNT ... FILTER (WHERE ...)` thay vì N+1.
- FE: code-split theo route (`React.lazy`), font `font-display: swap`, mục tiêu LCP < 2,5 giây.
- API thông thường mục tiêu < 200 ms (p95).

---

## 15. Quyết định kiến trúc (ADR tóm tắt)

| # | Quyết định | Lý do | Phương án đã cân nhắc |
|---|---|---|---|
| 1 | Monolith Spring Boot, chia package theo tính năng | Nhóm nhỏ, phạm vi v1 vừa phải, dễ vận hành | Microservices (quá phức tạp cho v1) |
| 2 | Session cookie + Spring Session JDBC | PRD yêu cầu cookie HttpOnly + CSRF; thu hồi phiên dễ | JWT (khó thu hồi, dễ lưu sai chỗ ở FE) |
| 3 | Migration SQL đặt ở `database/`, Maven copy vào classpath | Đúng cấu trúc monorepo mong muốn, 1 nguồn sự thật | Để trong `backend/src/main/resources` |
| 4 | Spring MVC + virtual threads + `SseEmitter` | Quen thuộc với Spring dev, đủ cho streaming | WebFlux (phức tạp hơn, phải dùng R2DBC) |
| 5 | Anthropic Java SDK sau interface `AiGateway` | Ít phụ thuộc, dễ thay model/nhà cung cấp, dễ test | Spring AI (thêm tầng trừu tượng, phụ thuộc lịch phát hành) |
| 6 | Leitner 6 hộp | PRD Q4, dễ giải thích | SM-2 |
| 7 | Shadowing chấm trên trình duyệt | Miễn phí, không gửi âm thanh ra ngoài | Dịch vụ chấm phát âm trả phí |
| 8 | UUID làm khóa chính | Không lộ quy mô, khó đoán | `bigint identity` |
| 9 | Token màu đặt tên theo ngữ nghĩa (`primary`), đổi giá trị bằng class `.dark` | Bảng màu sáng/tối trong `DESIGN.md` đầy đủ; component không cần viết `dark:` | Giữ class `light-*`/`dark-*` của Stitch |
| 10 | Material Symbols + font tự host | Đúng thiết kế, không phụ thuộc CDN, CSP chặt hơn | lucide-react (mặc định của shadcn) |
| 11 | Shadowing v1 phát bằng `speechSynthesis` theo từng câu | Không cần soạn và lưu file âm thanh; có `audio_url` để nâng cấp sau | Sinh sẵn file mp3 bằng dịch vụ TTS |
| 12 | Màn Kiểm tra là 1 trang có máy trạng thái | Thiết kế gom 5 chế độ và các trạng thái vào cùng khung | Mỗi chế độ một route |
| 13 | Chấm bài gõ nghĩa ở backend, không gửi nghĩa trước khi trả lời | Kết quả và lịch ôn đáng tin cậy | Chấm ở frontend |

---

## 16. Ngoài phạm vi v1 (để mở rộng sau)
- Quên mật khẩu qua email, đăng nhập OAuth.
- Ứng dụng di động / responsive.
- Nhập/xuất CSV, chấm ngữ điệu, chọn trình độ AI.
- Lưu lịch sử dịch, lưu file ghi âm Shadowing, file âm thanh Shadowing thu sẵn.
- Giao diện di động (HTML Stitch có sẵn nút menu và breakpoint `lg:` nhưng v1 chỉ làm desktop).
- Cache phân tán (Redis), triển khai nhiều instance (khi đó chuyển rate-limit sang Redis).

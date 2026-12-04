# Voca Smart - Kiến trúc kỹ thuật (Technical Architecture)

> Tài liệu này là **nguồn sự thật cao nhất về kỹ thuật** của dự án (thứ tự ưu tiên: `TECH_ARCHITECTURE.md` → `PRD.md` → `PLAN.md`).
> Tài liệu kỹ thuật **không tự ý đổi quy tắc nghiệp vụ** của PRD. Chỗ nào PRD chưa rõ, tài liệu ghi cách làm mặc định và đưa vào mục 18 *Câu hỏi mở* để chủ dự án xác nhận.
> Mọi thay đổi kiến trúc, thêm thư viện hoặc đổi quy ước phải cập nhật tài liệu này trước.

Tài liệu liên quan: `docs/PRD.md` (yêu cầu), `docs/DESIGN.md` (design system từ Stitch), `.stitch/designs/*.html` (19 màn hình), `.agents/rules/agent-rules.md` (quy tắc cho AI agent).

---

## 1. Tổng quan

### 1.1. Mục tiêu kỹ thuật
- Hiện thực đầy đủ PRD v1: tài khoản, từ vựng, ôn tập Leitner, ngữ pháp, dịch, chat AI, shadowing, tìm kiếm, streak, cài đặt.
- **Cách ly dữ liệu tuyệt đối** giữa người dùng (PRD 6.2, tiêu chí nghiệm thu 2).
- Logic nghiệp vụ (chấm bài, lịch ôn, streak) là **hàm thuần có test**.
- Phần từ vựng và kiểm tra **vẫn chạy khi dịch vụ AI lỗi** (PRD 6.4).
- Đơn giản để vận hành: 1 backend, 1 database, 1 frontend tĩnh. Không dùng microservice, không dùng cache phân tán ở v1.

### 1.2. Công nghệ chính

| Tầng | Công nghệ | Ghi chú |
|---|---|---|
| Backend | **Java 21 (LTS)**, **Spring Boot 4.0.x**, Maven Wrapper | Bật virtual threads |
| Bảo mật | Spring Security 7, Spring Session JDBC | Phiên qua cookie, CSRF, argon2id (cần `bcprov` của BouncyCastle) |
| Truy cập dữ liệu | Spring Data JPA (Hibernate), native SQL cho truy vấn thống kê | |
| Migration | **Flyway** | Script SQL nằm ở `database/migrations/` |
| Database | **PostgreSQL 17** | Extension `unaccent`, `pg_trgm` |
| AI | Anthropic Java SDK (`com.anthropic:anthropic-java`) | Bọc sau interface `AiGateway` |
| API docs | springdoc-openapi (bản hỗ trợ Spring Boot 4) | Nguồn để sinh kiểu TypeScript cho FE |
| Frontend | **React 19**, **Vite**, **TypeScript** (strict) | Desktop-only (≥ 1280px) |
| UI | Tailwind CSS v4 (`@tailwindcss/vite`), shadcn/ui (Radix) | Token theo `docs/DESIGN.md` |
| Icon | Material Symbols Outlined (gói npm `material-symbols`, tự host) | Đúng bộ icon thiết kế Stitch dùng |
| Font | `@fontsource` Outfit, Inter, JetBrains Mono (tự host) | Không tải font từ CDN ở production |
| Thông báo (toast) | `sonner` (qua shadcn/ui) | "Đã lưu từ mới vào danh mục!", "Đã lưu cấu trúc ngữ pháp!" |
| Server state | TanStack Query v5 | |
| Router | React Router | |
| Form | React Hook Form + Zod | |
| Test BE | JUnit 5, AssertJ, Mockito, Testcontainers, MockMvc | |
| Test FE | Vitest, React Testing Library, MSW, Playwright, `@axe-core/playwright` | |
| Hạ tầng | Docker, Docker Compose, Nginx | |

> Khi khởi tạo dự án, dùng bản patch mới nhất của từng phiên bản ở trên. Không tự ý đổi phiên bản major hoặc thêm thư viện ngoài bảng này.

### 1.3. Nguyên tắc thiết kế
1. **Backend là nguồn sự thật.** Chấm bài, lịch ôn, streak, hạn mức đều tính ở backend; frontend chỉ hiển thị.
2. **Mọi con số trên giao diện tính từ dữ liệu thật** (PRD 8.1 #1). Không viết cứng số liệu mẫu của Stitch.
3. **"Hôm nay" luôn theo múi giờ của người dùng**, không theo múi giờ máy chủ hay trình duyệt (mục 10).
4. **Chọn cách đơn giản nhất đáp ứng PRD.** Thêm lớp trừu tượng chỉ khi có lý do cụ thể (dễ test, dễ thay nhà cung cấp AI).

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
│   ├── V1__init_schema.sql              # Bảng nghiệp vụ + bảng Spring Session
│   ├── V2__seed_grammar_tenses.sql      # 12 thì hệ thống
│   ├── V3__seed_shadowing_lessons.sql   # Bài shadowing
│   └── ...
├── seed/
│   └── dev_sample_data.sql              # Dữ liệu mẫu CHỈ cho môi trường dev, không chạy ở prod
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
- `spring.jpa.hibernate.ddl-auto=validate`: Hibernate chỉ kiểm tra, không tự tạo bảng.
- Bảng của Spring Session cũng tạo bằng Flyway (copy script `schema-postgresql.sql` của Spring Session vào `V1`), đặt `spring.session.jdbc.initialize-schema=never`.

### 2.2. `backend/`

Tổ chức **theo tính năng (package-by-feature)**, mỗi tính năng có các lớp `controller → service → repository`. Logic nghiệp vụ thuần nằm riêng trong `domain`.

```
backend/
├── pom.xml
├── mvnw
└── src/
    ├── main/java/com/vocasmart/
    │   ├── VocaSmartApplication.java
    │   ├── common/
    │   │   ├── config/          # SecurityConfig, WebConfig, ClockConfig, OpenApiConfig
    │   │   ├── security/        # @CurrentUser, UserPrincipal, LoginRateLimiter
    │   │   ├── error/           # GlobalExceptionHandler (ProblemDetail), ErrorCode
    │   │   ├── persistence/     # UserOwnedRepository (mục 6.3)
    │   │   └── time/            # UserTimeService: "hôm nay" theo múi giờ người dùng
    │   ├── domain/              # ★ Hàm thuần, KHÔNG phụ thuộc Spring/JPA
    │   │   ├── review/          # LeitnerScheduler, ReviewResult, WordStatus
    │   │   ├── grading/         # AnswerGrader, VietnameseNormalizer
    │   │   ├── streak/          # StreakCalculator
    │   │   └── grammar/         # GrammarTitleParser, GrammarExampleParser
    │   ├── auth/                # Đăng ký, đăng nhập, đăng xuất, /auth/me
    │   ├── user/                # Cài đặt, đổi mật khẩu, xóa tài khoản
    │   ├── vocabulary/          # Category, Word
    │   ├── review/              # Phiên ôn tập (5 chế độ), flashcard, gõ nghĩa
    │   ├── grammar/             # 12 thì + cấu trúc cá nhân + trạng thái học
    │   ├── dashboard/           # Số liệu trang Tổng quan, lịch học
    │   ├── activity/            # Ngày học (study_day), streak, tiến độ ngày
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
├── CategoryRepository.java      # Kế thừa UserOwnedRepository, mọi method có userId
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
├── vite.config.ts               # plugin @tailwindcss/vite; proxy /api -> http://localhost:8080 khi dev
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
    │   └── shared/              # Component dùng chung theo Stitch (mục 9.6)
    ├── lib/
    │   ├── api/
    │   │   ├── client.ts        # fetch wrapper: credentials, CSRF header, ProblemDetail
    │   │   ├── sse.ts           # Đọc stream SSE qua fetch (POST)
    │   │   └── schema.d.ts      # Sinh tự động từ OpenAPI
    │   ├── speech/              # Web Speech API: TTS, SpeechRecognition
    │   └── format/              # Định dạng ngày theo múi giờ người dùng, số (tabular-nums)
    ├── styles/
    │   └── tokens.css           # @theme Tailwind v4: màu, font, bo góc, motion (mục 9.3)
    └── test/                    # MSW handlers, test utils
```

Tailwind v4 cấu hình bằng CSS (`@theme` trong `tokens.css`), **không có `tailwind.config.ts`**.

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
    U -. "Web Speech API<br/>(TTS, nhận dạng giọng nói)" .-> W[Dịch vụ giọng nói<br/>của trình duyệt]
```

- **Cùng một origin** cho FE và API (Nginx khi prod, Vite proxy khi dev) ⇒ cookie `SameSite=Lax` hoạt động, không cần CORS.
- Phát âm (TTS) và chấm Shadowing chạy **trên trình duyệt** bằng Web Speech API. Backend chỉ lưu điểm. Lưu ý: Chrome/Edge có thể gửi âm thanh tới máy chủ nhận dạng giọng nói của nhà cung cấp trình duyệt (mục 9.5).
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
- `controller` → `service` → `repository` / `domain` / `ai`. Không gọi ngược chiều. Service của tính năng này được gọi service của tính năng khác (ví dụ `review` gọi `activity` để ghi ngày học), không gọi thẳng repository của tính năng khác.
- `domain` không phụ thuộc gì ngoài JDK (`java.time`, `java.util`). Thời gian truyền vào qua tham số, không gọi `LocalDate.now()` trực tiếp.
- Controller không trả `@Entity`, luôn trả DTO (Java `record`).

---

## 4. Thiết kế cơ sở dữ liệu

### 4.1. Quy ước
- Tên bảng, cột: `snake_case`, bảng số ít (`word`, `category`).
- Khóa chính: `uuid` (sinh bằng `gen_random_uuid()`). Không dùng ID tăng dần để không lộ quy mô.
- Thời điểm: `timestamptz` (lưu UTC). Ngày theo người dùng: `date`.
- Giá trị liệt kê (enum) lưu bằng `varchar` + `CHECK (col IN (...))`, map bằng `@Enumerated(EnumType.STRING)`. Không dùng kiểu `ENUM` của PostgreSQL vì khó thêm giá trị qua migration.
- Mọi bảng dữ liệu người dùng có `user_id uuid NOT NULL REFERENCES app_user(id) ON DELETE CASCADE` ⇒ xóa tài khoản xóa sạch dữ liệu.
- Giới hạn độ dài (mục 11) được ràng buộc **ở cả 2 nơi**: Bean Validation (DTO) và `CHECK` trong DB.

### 4.2. Sơ đồ quan hệ (ERD)

```mermaid
erDiagram
    app_user ||--o{ category : owns
    app_user ||--o{ word : owns
    category ||--o{ word : contains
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
| `login_attempt` | `id`, `username_key`, `ip`, `attempted_at`, `success` | Giới hạn đăng nhập sai và đăng ký (mục 6.1). Dọn bản ghi > 7 ngày bằng job hằng ngày |

**Từ vựng & ôn tập**

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `category` | `id`, `user_id`, `name`, `description`, `created_at`, `updated_at` | Unique `(user_id, lower(name))` |
| `word` | `id`, `user_id`, `category_id`, `term`, `part_of_speech` (NULL được), `meaning_text`, `example`, `example_meaning`, `box` (0–5), `next_review_at`, `last_reviewed_at`, `created_at`, `updated_at` | `part_of_speech`: `VERB, NOUN, ADJECTIVE, ADVERB, PHRASAL_VERB, PHRASE` (PRD không bắt buộc trường này). `meaning_text` lưu nguyên chuỗi người dùng nhập, ví dụ `"Tinh gọn, tối ưu hóa quy trình"`; các nghĩa chấp nhận được tách theo dấu phẩy khi chấm (mục 7.1). `category_id` `ON DELETE CASCADE` (xem Q3 mục 18) |
| `review_session` | `id`, `user_id`, `mode`, `scope`, `scope_category_id`, `status`, `current_index`, `started_at`, `completed_at`, `parent_session_id` | `mode`: `FLASHCARD, DAILY, WEEKLY, RANDOM, CATEGORY`. `scope`: `DUE_TODAY, LEARNED_TODAY, ALL, CATEGORY` (ô "Phạm vi" trên thiết kế). `status`: `IN_PROGRESS, COMPLETED, ABANDONED`. `parent_session_id` dùng cho "Ôn lại N từ sai". Partial unique index `(user_id) WHERE status='IN_PROGRESS'` |
| `review_session_item` | `id`, `session_id`, `word_id`, `position`, `answer_text`, `flashcard_rating`, `is_correct`, `answered_at`, `box_before`, `box_after` | Lưu từng câu ⇒ tải lại trang không mất tiến độ. `word_id` `ON DELETE CASCADE` |
| `study_day` | `user_id`, `day` (date), `words_reviewed`, `words_added` | PK `(user_id, day)`. Dùng cho streak, lịch học, tiến độ ngày (mục 7.5) |

**Ngữ pháp**

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `grammar_topic` | `id`, `kind` (`TENSE`/`CUSTOM`), `owner_user_id` (NULL với 12 thì), `title_vi`, `title_en`, `formula`, `description`, `example`, `sort_order`, `created_at`, `updated_at` | `CHECK`: `kind='TENSE'` ⇔ `owner_user_id IS NULL`. 12 thì seed bằng migration |
| `grammar_progress` | `user_id`, `topic_id`, `status` (`NOT_STARTED`/`REVIEWING`/`LEARNED`), `updated_at` | PK `(user_id, topic_id)`. Không có dòng ⇒ `NOT_STARTED`. `topic_id` `ON DELETE CASCADE` |

**AI, dịch, shadowing**

| Bảng | Cột chính | Ghi chú |
|---|---|---|
| `conversation` | `id`, `user_id`, `topic_input`, `topic_en`, `topic_vi`, `character_name`, `created_at`, `updated_at` | `topic_input` là chữ người dùng gõ; AI chuẩn hóa thành `topic_en`/`topic_vi` và chọn `character_name` (phụ đề "Nhân vật: Barista tại quán cà phê • Chủ đề: Ordering Coffee") |
| `chat_message` | `id`, `conversation_id`, `role` (`USER`/`ASSISTANT`), `content`, `suggestions` (`jsonb`), `created_at` | `suggestions`: 3 câu gợi ý `{en, vi}` của tin nhắn AI |
| `ai_usage_daily` | `user_id`, `day`, `chat_count`, `translate_count` | PK `(user_id, day)`, `day` theo múi giờ người dùng |
| `ai_cost_daily` | `day` (UTC), `input_tokens`, `output_tokens`, `estimated_cost_usd` | Trần chi phí toàn hệ thống |
| `shadowing_lesson` | `id`, `topic` (`OFFICE`/`IELTS`/`DAILY`), `title`, `accent` (`en-US`), `sort_order` | Nội dung hệ thống, seed bằng migration. Thời lượng bài = tổng `duration_ms` các câu (PRD 8.1 #6) |
| `shadowing_sentence` | `id`, `lesson_id`, `position`, `text_en`, `text_vi`, `duration_ms`, `audio_url` (NULL ở v1) | `duration_ms`: thời lượng chuẩn ở tốc độ 1.0x, dùng cho thanh thời gian và điểm Tốc độ |
| `shadowing_attempt` | `id`, `user_id`, `lesson_id`, `pronunciation_score`, `speed_score`, `total_score`, `created_at` | Không lưu âm thanh |

> Lịch sử dịch **không lưu** ở v1 (PRD không yêu cầu), chỉ đếm hạn mức.

### 4.4. Định nghĩa các trạng thái suy ra (không lưu cột riêng)

| Khái niệm | Định nghĩa |
|---|---|
| Trạng thái từ | Hộp 0 ⇒ *Chưa nhớ*; hộp 1–2 ⇒ *Cần ôn*; hộp 3–5 ⇒ *Đã thuộc* (PRD 4.4) |
| Huy hiệu ở danh sách từ | Hộp 0–2 ⇒ *Cần ôn*; hộp 3–5 ⇒ *Đã thuộc* (PRD 4.3 chỉ có 2 huy hiệu) |
| Từ đến hạn hôm nay | `next_review_at < đầu ngày mai` theo múi giờ người dùng (gồm cả từ quá hạn) |
| % đã thuộc của danh mục | Số từ hộp ≥ 3 / tổng số từ, làm tròn xuống. Danh mục rỗng ⇒ 0% |
| Danh mục "Đã hoàn thành hôm nay" | Có ≥ 1 từ được ôn hôm nay **và** không còn từ đến hạn |

---

## 5. Thiết kế API

### 5.1. Quy ước chung
- Tiền tố: `/api/v1`. JSON, tên trường `camelCase`, thời điểm dạng ISO-8601 UTC, ngày dạng `yyyy-MM-dd`.
- Lỗi theo chuẩn **RFC 9457 `ProblemDetail`**, thêm trường `code` (mục 5.4) và `errors` (lỗi theo từng trường). Câu thông báo tiếng Việt do **frontend** hiển thị dựa trên `code`.
- Phân trang: `?page=0&size=10`, trả `{ items, page, size, totalItems, totalPages }`.
- Không bao giờ nhận `userId` từ client. Tài nguyên không tồn tại hoặc thuộc người khác ⇒ **404** (không trả 403, tránh lộ sự tồn tại).

### 5.2. Danh sách endpoint

| Nhóm | Method & đường dẫn | Mô tả |
|---|---|---|
| Auth | `GET /auth/csrf` | Khởi tạo cookie CSRF |
| | `POST /auth/register` | Đăng ký, tự đăng nhập |
| | `POST /auth/login` | Đăng nhập |
| | `POST /auth/logout` | Đăng xuất |
| | `GET /auth/me` | Người dùng hiện tại + dữ liệu cho Sidebar/Topbar: `displayName`, `initials`, `dailyGoal`, `timezone`, `theme`, `streak`, `today` (ngày hiện tại theo múi giờ người dùng) |
| User | `PATCH /users/me/settings` | Tên hiển thị, mục tiêu ngày, múi giờ, giao diện |
| | `POST /users/me/password` | Đổi mật khẩu (nhập mật khẩu cũ) |
| | `DELETE /users/me` | Xóa tài khoản & toàn bộ dữ liệu (nhập lại mật khẩu) |
| Dashboard | `GET /dashboard` | Số liệu trang Tổng quan (mục 7.6) |
| | `GET /dashboard/calendar?month=2026-12` | Ngày đã học trong tháng + "Ngày đã vào học X / Y ngày" |
| Category | `GET /categories?filter=ALL\|DUE_TODAY\|MASTERED` | `items[]` (số từ, số cần ôn, % đã thuộc, `completedToday`) + `counts` cho 3 chip lọc |
| | `GET /categories/options` | Danh sách gọn `{id, name, wordCount, dueCount}` cho các ô chọn danh mục |
| | `POST /categories`, `GET/PUT/DELETE /categories/{id}` | `DELETE` trả về số từ đã xóa theo |
| Word | `GET /categories/{id}/words?page=&size=10&q=` | Từ của danh mục, mới nhất trước; `q` lọc theo từ hoặc nghĩa |
| | `GET /words/recent?limit=5` | "Vừa thêm gần đây" (kèm `createdAt`) |
| | `POST /words`, `GET/PUT/DELETE /words/{id}` | Sửa từ/nghĩa **không** đặt lại lịch ôn |
| Review | `GET /review-sessions/scopes?mode=` | Các lựa chọn ô "Phạm vi" kèm số từ |
| | `POST /review-sessions` | Body: `mode`, `scope`, `categoryId?` ⇒ tạo phiên (≤ 50 từ). Phiên `IN_PROGRESS` cũ chuyển `ABANDONED` |
| | `GET /review-sessions/active` | Phiên đang dở (204 nếu không có) |
| | `GET /review-sessions/{id}` | Từ hiện tại, tiến độ `k / N`, thống kê, hàng đợi "Từ tiếp theo" (3 từ) |
| | `POST /review-sessions/{id}/answers` | Body: `itemId`, `answerText` **hoặc** `flashcardRating` ⇒ kết quả chấm, nghĩa đúng, thống kê mới |
| | `GET /review-sessions/{id}/summary` | Bảng tổng hợp |
| | `POST /review-sessions/{id}/retry-wrong` | Tạo phiên mới từ các từ sai |
| Grammar | `GET /grammar?kind=TENSE\|CUSTOM` | Kèm trạng thái học của người dùng và `counts` cho 2 tab |
| | `GET /grammar/{id}` | Chi tiết |
| | `POST /grammar`, `PUT/DELETE /grammar/{id}` | Chỉ với `CUSTOM` của chính mình. Sửa/xóa `TENSE` ⇒ 403 `GRAMMAR_READONLY` |
| | `PUT /grammar/{id}/progress` | Body: `status` |
| Search | `GET /search?q=` | Gợi ý từ vựng của người dùng + ngữ pháp (12 thì + cấu trúc của người dùng), tối đa 10 |
| Translation | `POST /translations` | Body: `text`, `direction` (`EN_VI`/`VI_EN`) ⇒ `translation`, `highlights[]`, `remainingToday` |
| Chat | `GET /chat/suggested-topics` | 3 chủ đề gợi ý `{en, vi}` (danh sách cố định trong cấu hình) |
| | `GET /conversations`, `GET /conversations/{id}` | Lịch sử hội thoại / tin nhắn |
| | `POST /conversations` | Body: `topicInput` ⇒ AI chọn nhân vật, chuẩn hóa chủ đề, lời chào + 3 gợi ý |
| | `POST /conversations/{id}/messages` | **SSE stream** câu trả lời (mục 8.4) |
| Shadowing | `GET /shadowing/lessons?topic=`, `GET /shadowing/lessons/{id}` | |
| | `POST /shadowing/lessons/{id}/attempts` | Lưu điểm do trình duyệt tính (backend kiểm tra 0–100) |
| Hệ thống | `GET /actuator/health` | Health check (không public chi tiết) |

### 5.3. Quy tắc riêng cho màn Kiểm tra
- Chế độ **gõ nghĩa**: `GET /review-sessions/{id}` **không** trả nghĩa của từ hiện tại, chỉ trả `term`, `partOfSpeech`, `categoryName`, `example` (cho nút *Gợi ý*). Nghĩa đúng chỉ có trong response của `POST /answers`. Chấm bài **luôn ở backend**.
- Chế độ **Flashcard**: trả kèm nghĩa và câu ví dụ để lật thẻ ngay.
- `POST /answers` chỉ nhận đúng `itemId` hiện tại. Gửi lại item đã trả lời ⇒ 409 `ITEM_ALREADY_ANSWERED` (chống bấm 2 lần).
- Thống kê "Kết quả phiên học" (`% đúng`, `Đã thuộc / Cần ôn / Chưa nhớ`) đếm theo **trạng thái của từ sau khi chấm** (`box_after`), backend tính sẵn.
- Từ bị xóa giữa phiên: item bị xóa theo, phiên tự bỏ qua và `N` giảm tương ứng.

### 5.4. Mã lỗi

| `code` | HTTP | Khi nào | Thông báo FE (gợi ý) |
|---|---|---|---|
| `VALIDATION_ERROR` | 400 | Dữ liệu không hợp lệ, kèm `errors` theo trường | Theo từng trường |
| `UNAUTHENTICATED` | 401 | Chưa đăng nhập / hết phiên | Chuyển về `/login` |
| `INVALID_CREDENTIALS` | 401 | Sai tên đăng nhập hoặc mật khẩu | "Tên đăng nhập hoặc mật khẩu không đúng" |
| `CSRF_INVALID` | 403 | Thiếu/sai CSRF token | Tải lại token rồi thử lại 1 lần |
| `GRAMMAR_READONLY` | 403 | Sửa/xóa 12 thì hệ thống | |
| `NOT_FOUND` | 404 | Không có hoặc không thuộc người dùng | |
| `USERNAME_TAKEN` | 409 | Trùng tên đăng nhập | "Tên đăng nhập đã được sử dụng" |
| `CATEGORY_NAME_DUPLICATED` | 409 | Trùng tên danh mục | |
| `WORD_DUPLICATED` | 409 | Trùng từ trong cùng danh mục (Q4) | |
| `ITEM_ALREADY_ANSWERED` | 409 | Trả lời lại một câu | Tải lại phiên |
| `LIMIT_EXCEEDED` | 422 | Vượt giới hạn số lượng (mục 11), kèm `limit` | "Bạn đã đạt tối đa N ..." |
| `TOO_MANY_ATTEMPTS` | 429 | Đăng nhập sai / đăng ký quá nhiều, kèm `Retry-After` | |
| `AI_QUOTA_EXCEEDED` | 429 | Hết lượt chat/dịch trong ngày | |
| `AI_UNAVAILABLE` | 502 | AI lỗi, timeout, trả sai định dạng | Hiện nút *Gửi lại* / *Thử lại* |
| `AI_DISABLED` | 503 | Vượt trần chi phí hệ thống hoặc chưa cấu hình AI | Thông báo thân thiện, ẩn nút gửi |

### 5.5. Tìm kiếm
- Ô tìm kiếm ở Topbar **đổi hành vi theo trang**, giống PRD và thiết kế:
  - Trang *Ngữ pháp*: lọc các thẻ trong tab đang mở **ở frontend** (theo tên, công thức, mô tả), không gọi API (PRD 4.5).
  - Trang *Quản lý danh mục*: placeholder "Tìm từ vựng hoặc nghĩa...", lọc từ của danh mục đang chọn qua `GET /categories/{id}/words?q=`.
  - Các trang khác: tìm toàn cục `GET /search?q=` với gợi ý dạng "resilient - Kiên cường", "Present Perfect - Thì hiện tại hoàn thành" (PRD 4.9).
- `q` từ 2 đến 50 ký tự. So khớp không phân biệt hoa thường và không dấu (`unaccent` + `pg_trgm`). Thứ tự: khớp đầu chuỗi trước, rồi theo độ tương đồng. Gọi API sau khi ngừng gõ 250 ms.

### 5.6. Hợp đồng FE–BE
- Backend xuất OpenAPI tại `/v3/api-docs` (chỉ bật ở dev).
- Frontend chạy `npm run gen:api` (`openapi-typescript`) để sinh `src/lib/api/schema.d.ts`. Không viết tay kiểu dữ liệu API. CI kiểm tra file sinh ra khớp với backend.

---

## 6. Bảo mật

### 6.1. Xác thực & phiên
- **Spring Security**, endpoint `POST /auth/login` nhận JSON và gọi `AuthenticationManager`, lưu `SecurityContext` vào phiên.
- **Phiên server-side** bằng Spring Session JDBC. Cookie `SESSION`: `HttpOnly`, `Secure` (prod), `SameSite=Lax`, hết hạn sau 30 ngày không hoạt động.
- Đổi session ID sau khi đăng nhập (chống session fixation, mặc định của Spring Security).
- **Đổi mật khẩu** ⇒ hủy mọi phiên khác của người dùng. **Xóa tài khoản** ⇒ hủy mọi phiên (dùng `FindByIndexNameSessionRepository` của Spring Session).
- Mật khẩu băm bằng **argon2id**: `Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()`. Giới hạn mật khẩu tối đa 128 ký tự để tránh tốn CPU khi băm chuỗi quá dài.
- Đăng nhập sai: chỉ trả 1 thông báo chung (`INVALID_CREDENTIALS`), thời gian phản hồi như nhau dù tên đăng nhập có tồn tại hay không. Giới hạn **5 lần sai / 15 phút** theo `lower(username)` và **20 lần sai / 15 phút** theo IP ⇒ `429` kèm `Retry-After`.
- Đăng ký: tối đa **5 tài khoản / giờ / IP** (ứng dụng công khai, PRD Q2).

### 6.2. CSRF
- Dùng cấu hình CSRF cho SPA của Spring Security: cookie `XSRF-TOKEN` (không `HttpOnly`), FE gửi header `X-XSRF-TOKEN` cho mọi request `POST/PUT/PATCH/DELETE`, kể cả `/auth/login` và `/auth/register`.
- FE gọi `GET /auth/csrf` khi khởi động app và **đọc lại cookie trước mỗi request** (không cache token), vì Spring Security đổi token sau đăng nhập/đăng xuất.

### 6.3. Cách ly dữ liệu người dùng
1. `userId` **chỉ** lấy từ `SecurityContext` qua `@CurrentUser UUID userId` (custom `HandlerMethodArgumentResolver`).
2. Repository của dữ liệu người dùng kế thừa `UserOwnedRepository<T>` (mở rộng `org.springframework.data.repository.Repository`, **không** kế thừa `JpaRepository`). Nhờ vậy không có sẵn `findById(id)`; chỉ khai báo các method có `userId`:
   ```java
   Optional<Word> findByIdAndUserId(UUID id, UUID userId);
   Page<Word> findByCategoryIdAndUserId(UUID categoryId, UUID userId, Pageable pageable);
   ```
   Code nào lấy dữ liệu người dùng mà quên `userId` sẽ **không biên dịch được**.
3. Không tìm thấy (hoặc của người khác) ⇒ `ResourceNotFoundException` ⇒ HTTP 404.
4. Integration test bắt buộc: người dùng A gọi mọi endpoint với ID của người dùng B ⇒ luôn 404 (tiêu chí nghiệm thu 2).
5. Kiểm tra giới hạn số lượng (100 danh mục, 5.000 từ, 200 cấu trúc) trong cùng transaction với lệnh `INSERT`, khóa dòng `app_user` (`SELECT ... FOR UPDATE`) để 2 request song song không vượt giới hạn.

### 6.4. Nội dung do người dùng và AI tạo ra
- Mọi nội dung (từ, nghĩa, ví dụ, tin nhắn chat, bản dịch) hiển thị dưới dạng **văn bản thuần** qua JSX. Không dùng `dangerouslySetInnerHTML`, không render Markdown/HTML từ AI.
- Prompt đặt nội dung người dùng trong khối phân tách rõ ràng và dặn model chỉ coi đó là dữ liệu. Output của AI luôn được validate trước khi lưu (mục 8).

### 6.5. Khác
- Bí mật (khóa API, mật khẩu DB) chỉ qua **biến môi trường**. Có `.env.example`, `.env` nằm trong `.gitignore`.
- Không log mật khẩu, nội dung chat, bản dịch, tên đăng nhập ở mức INFO.
- Nginx: header `Content-Security-Policy` (`default-src 'self'`; font và icon tự host nên không cần domain ngoài), `X-Content-Type-Options`, `Referrer-Policy`, `Strict-Transport-Security`; `limit_req` theo IP cho `/api/` (ví dụ 20 request/giây, burst 40).
- `Permissions-Policy: microphone=(self)` để chỉ trang của ứng dụng được xin quyền micro.

---

## 7. Logic nghiệp vụ cốt lõi

Các mục 7.1–7.4 nằm trong package `domain` (hàm thuần, unit test bao phủ mọi quy tắc PRD). Mục 7.5–7.7 là truy vấn trong service.

### 7.1. `AnswerGrader` - chấm bài gõ nghĩa (PRD 4.4)
```java
public final class AnswerGrader {
    /** meaningText: chuỗi nghĩa gốc, ví dụ "Tinh gọn, tối ưu hóa quy trình". */
    public static boolean isCorrect(String answer, String meaningText) { ... }
}
```
Thuật toán:
1. Tách `meaningText` theo dấu phẩy ⇒ danh sách nghĩa chấp nhận (bỏ phần rỗng).
2. `normalize(s)`: chữ thường → bỏ dấu tiếng Việt (`Normalizer` NFD + bỏ dấu kết hợp, `đ`→`d`) → bỏ dấu câu → gộp khoảng trắng → `trim`.
3. Câu trả lời rỗng sau chuẩn hóa ⇒ sai.
4. Với mỗi nghĩa `m` (đã chuẩn hóa), đúng nếu một trong các điều kiện:
   - `a` bằng `m`.
   - `a` chứa trọn `m`.
   - `m` chứa trọn `a` **và** `a` dài ≥ 3 ký tự **và** `a` dài ≥ 60% độ dài `m`.
5. "Chứa trọn" so theo **ranh giới từ** (dãy từ liên tiếp), không so chuỗi ký tự thô, để "hop" không khớp nhầm bên trong "hoptac".

Test bắt buộc có các ví dụ: đúng hoàn toàn, khác dấu, thừa dấu câu, trả lời dài hơn, trả lời ngắn hơn ở ngưỡng 60%, câu trả lời 2 ký tự, nhiều nghĩa, ô rỗng, và trường hợp phủ định "không khả thi" (xem Q7 mục 18).

### 7.2. `LeitnerScheduler` - lịch ôn tập
```java
public enum ReviewResult { TYPED_CORRECT, TYPED_WRONG, FLASH_MASTERED, FLASH_NEED_REVIEW, FLASH_NOT_REMEMBERED }
public record ReviewOutcome(int newBox, LocalDate nextReviewDate) {}

public final class LeitnerScheduler {
    static final int[] INTERVAL_DAYS = {0, 1, 3, 7, 14, 30};
    public static ReviewOutcome apply(int currentBox, ReviewResult result, LocalDate today) { ... }
}
```

| Kết quả | Hộp mới |
|---|---|
| Gõ đúng / Flashcard "Đã thuộc" | `min(box + 1, 5)` |
| Gõ sai / Flashcard "Chưa nhớ" | `0` |
| Flashcard "Cần ôn thêm" | `max(box, 1)` |

- `nextReviewDate = today + INTERVAL_DAYS[newBox]`. Service đổi sang `next_review_at` = 00:00 của ngày đó theo múi giờ người dùng.
- Hộp 0 ⇒ `next_review_at` = đầu hôm nay ⇒ từ vẫn đến hạn trong ngày (PRD: "Cùng ngày").
- Từ mới: `box = 0`, `next_review_at = thời điểm tạo` ⇒ đến hạn ngay.
- Lịch ôn được cập nhật ở **mọi chế độ** (kể cả Ngẫu nhiên, Theo danh mục), đúng như PRD. Xem Q1 mục 18.

### 7.3. `StreakCalculator`
```java
public static int currentStreak(SortedSet<LocalDate> studyDays, LocalDate today) { ... }
```
- `today` có học ⇒ đếm lùi từ `today`. Nếu không nhưng `today - 1` có học ⇒ đếm lùi từ hôm qua. Ngược lại ⇒ 0 (PRD 4.10).
- Service chỉ nạp `study_day` của tối đa 400 ngày gần nhất.

### 7.4. `GrammarTitleParser` & `GrammarExampleParser`
- `"Câu điều kiện loại 2 (Second Conditional)"` ⇒ `titleVi = "Câu điều kiện loại 2"`, `titleEn = "Second Conditional"` (lấy cặp ngoặc **cuối cùng**). Không có ngoặc ⇒ `titleEn = null`.
- Trường *Ví dụ* lưu nguyên chuỗi người dùng nhập. API trả thêm `exampleEn` và `exampleVi` đã tách sẵn: dòng đầu là câu tiếng Anh, phần trong ngoặc đơn ở dòng sau là nghĩa. Thẻ ở màn Danh sách hiển thị hai phần này thành 2 dòng riêng. Không tách được ⇒ `exampleVi = null`, hiển thị nguyên chuỗi.

### 7.5. Ngày học, tiến độ ngày
Trong **cùng transaction** với thao tác thêm từ hoặc trả lời câu ôn, service `activity` chạy `INSERT ... ON CONFLICT (user_id, day) DO UPDATE` vào `study_day`:
- Thêm từ ⇒ `words_added + 1`.
- Trả lời câu ôn ⇒ `words_reviewed + 1` **chỉ khi đây là lần đầu từ đó được ôn trong ngày** (kiểm tra `last_reviewed_at` trước khi cập nhật). Một từ ôn nhiều lần trong ngày chỉ tính 1.
- "{đã ôn} / {mục tiêu} từ hôm nay" = `words_reviewed` của hôm nay / `daily_goal`.
- Ngày học = có dòng `study_day` (PRD 4.10). Đổi múi giờ không tính lại các ngày đã ghi.

### 7.6. Số liệu trang Tổng quan (`GET /dashboard`)

| Khối | Dữ liệu |
|---|---|
| Lời chào | `displayName`, `dueToday` (số từ đến hạn), `today` |
| Tiến độ ngày | `reviewedToday`, `dailyGoal` |
| Thẻ flashcard mẫu | 1 từ đến hạn sớm nhất (`term`, `partOfSpeech`, `categoryName`, `meaningText`, `example`); không có ⇒ `null` |
| Thẻ Ngữ pháp | "12 thì cơ bản & N cấu trúc của bạn"; "Đang học: {thì `REVIEWING` cập nhật gần nhất, nếu không có thì thì `NOT_STARTED` đầu tiên} · {số thì `LEARNED`}/12 thì" |
| Thẻ Dịch | "Còn {X}/100 lượt dịch hôm nay" |
| Thẻ Shadowing | Bài luyện gần nhất kèm điểm, nếu chưa có thì bài đầu tiên kèm thời lượng thật |
| Thẻ Chat AI | Chủ đề hội thoại gần nhất, nếu chưa có thì "Chưa có hội thoại" |
| Danh mục | 3 danh mục có nhiều từ cần ôn nhất (rồi mới tạo gần nhất): tên, số cần ôn, tổng số từ |
| Streak | Lấy từ `GET /auth/me` |

Khi AI bị tắt, thẻ Dịch và Chat hiện trạng thái "Tạm ngưng", các khối khác không đổi.

### 7.7. Chọn từ cho phiên ôn tập (`review` service)

| Chế độ | Truy vấn (luôn kèm `user_id`) | Thứ tự |
|---|---|---|
| `FLASHCARD` | Đến hạn hôm nay, tùy chọn lọc `category_id` | `next_review_at` tăng dần |
| `DAILY` | `LEARNED_TODAY`: `created_at` hoặc `last_reviewed_at` trong hôm nay. `DUE_TODAY`: đến hạn hôm nay, có thể lọc danh mục | Ngẫu nhiên |
| `WEEKLY` | Thêm trong 7 ngày qua **hoặc** có `review_session_item.is_correct = false` trong 7 ngày qua | Ngẫu nhiên |
| `RANDOM` | Toàn bộ kho | Ngẫu nhiên, lấy 10 |
| `CATEGORY` | Mọi từ của danh mục đã chọn (bắt buộc chọn rồi bấm *Đồng ý*) | Ngẫu nhiên |

- Giới hạn **50 từ/phiên**. Danh sách từ được "chụp" vào `review_session_item` khi tạo phiên.
- Mỗi người chỉ có **1 phiên `IN_PROGRESS`**.
- Phạm vi không có từ nào ⇒ `POST /review-sessions` trả `items: []`, FE hiện trạng thái trống "Thêm từ mới" / "Chọn phạm vi khác" (PRD 4.4).
- Flashcard: `is_correct = true` chỉ khi chọn "Đã thuộc" (xem Q2 mục 18).
- "Ôn lại N từ sai" = các item có `is_correct = false`.
- Đếm ngược 3 giây tự chuyển từ là logic **frontend**.

---

## 8. Tích hợp AI

### 8.1. Thiết kế
```java
public interface AiGateway {
    ConversationOpening openConversation(String topicInput);
    TranslationResult translate(String text, Direction direction);
    void streamChat(ChatContext context, ChatStreamListener listener); // onDelta, onComplete(fullText, suggestions), onError
}
```
- Hiện thực mặc định: `AnthropicAiGateway` dùng Anthropic Java SDK. Model cấu hình qua `AI_MODEL` (mặc định dòng Haiku để rẻ và nhanh, đáp ứng token đầu tiên < 3 giây).
- Khi cần JSON (mở đầu hội thoại, dịch), dùng **tool use** của Anthropic API với JSON schema để ép đúng định dạng, rồi validate lại ở backend.
- Test dùng `FakeAiGateway`, không gọi API thật.
- Prompt template đặt trong `resources/prompts/`, không viết cứng trong Java.

### 8.2. Quyền riêng tư
- `ChatContext` chỉ chứa chủ đề, nhân vật và lịch sử tin nhắn của hội thoại; **không** chứa `username`, `displayName` hay `userId` (PRD 6.2). Có test kiểm tra request gửi đi không chứa 2 giá trị này.

### 8.3. Hạn mức & trần chi phí (PRD 4.6, 4.7, 6.4)
1. **Hạn mức theo người dùng** (`AiQuotaService`): trước khi gọi AI, tăng `ai_usage_daily` bằng `UPDATE ... SET chat_count = chat_count + 1 WHERE chat_count < :limit RETURNING`, không có dòng trả về ⇒ `429 AI_QUOTA_EXCEEDED`. Nếu lần gọi AI **lỗi**, hoàn lại 1 lượt. Mỗi tin nhắn người dùng gửi tính 1 lượt chat; tạo hội thoại mới cũng tính 1 lượt.
2. **Trần chi phí hệ thống** (`AiCostGuard`): sau mỗi lần gọi, cộng token vào `ai_cost_daily` và tính `estimated_cost_usd` theo giá cấu hình (`AI_PRICE_INPUT_PER_MTOK`, `AI_PRICE_OUTPUT_PER_MTOK`). Trước khi gọi, nếu chi phí hôm nay (UTC) ≥ `AI_DAILY_COST_CAP_USD` (mặc định `0.66` ≈ 20 USD/tháng, PRD Q6) ⇒ `503 AI_DISABLED`.
3. Lỗi/timeout từ Anthropic ⇒ `502 AI_UNAVAILABLE`. Timeout 30 giây. Không ảnh hưởng tới các module khác.
4. Giới hạn ngữ cảnh: chỉ gửi **20 tin nhắn gần nhất** của hội thoại để chi phí mỗi lượt không tăng mãi.

### 8.4. Chat AI

**Mở đầu hội thoại** (`POST /conversations`, không stream): model trả `{ characterName, topicEn, topicVi, greeting, suggestions[3] }`. Backend lưu `conversation` và tin nhắn chào đầu tiên.

**Gửi tin nhắn** (`POST /conversations/{id}/messages`, SSE):

```mermaid
sequenceDiagram
    participant FE as React
    participant BE as Spring Boot
    participant AI as Anthropic
    FE->>BE: POST /conversations/{id}/messages (X-XSRF-TOKEN)
    BE->>BE: Kiểm tra quyền sở hữu, độ dài, hạn mức, trần chi phí
    BE->>AI: messages.stream(20 tin gần nhất + tin mới)
    loop Từng đoạn
        AI-->>BE: text delta
        BE-->>FE: event: delta
    end
    BE->>BE: Tách khối gợi ý ở cuối câu trả lời
    BE->>BE: Lưu tin USER + tin ASSISTANT (cùng transaction)
    BE-->>FE: event: suggestions
    BE-->>FE: event: done
    Note over BE,FE: Lỗi giữa chừng ⇒ event: error, không lưu gì, hoàn lượt
```

- Backend trả `SseEmitter` (Spring MVC + virtual threads), timeout 60 giây. Nginx tắt buffering cho đường dẫn này.
- FE **không dùng `EventSource`** (chỉ hỗ trợ GET, không gửi được header CSRF) mà đọc `response.body` bằng `ReadableStream` (`lib/api/sse.ts`).
- **Chỉ lưu khi hoàn tất**: tin của người dùng và của AI được lưu cùng lúc khi stream xong. Nếu lỗi, không lưu gì; FE giữ nguyên nội dung đã nhập và hiện nút *Gửi lại* (PRD 4.6).
- Người dùng rời trang giữa chừng ⇒ backend hủy stream tới Anthropic để không tốn thêm token.
- **Gợi ý trả lời**: prompt yêu cầu model kết thúc bằng khối `<suggestions>[{"en":"...","vi":"..."}]</suggestions>`. Backend giữ lại phần văn bản từ khi gặp `<suggestions` (không stream phần này cho FE), parse ở cuối và gửi qua event `suggestions`. Parse lỗi ⇒ gửi danh sách rỗng, câu trả lời vẫn được lưu.
- Panel *Gợi ý* luôn hiển thị `suggestions` của tin nhắn AI mới nhất. Bấm gợi ý chỉ điền vào ô chat.

### 8.5. Dịch
- Không stream. Model trả `{ translation, highlights: [{ term, meaning, partOfSpeech? }] }`. Validate độ dài từng trường; sai định dạng ⇒ `502 AI_UNAVAILABLE` và hoàn lượt.
- Nút *Lưu vào danh mục* ở mỗi từ nổi bật mở `QuickAddWordDialog` điền sẵn từ, nghĩa, từ loại; lưu qua `POST /words` như bình thường.

---

## 9. Frontend

### 9.1. Nguyên tắc
- **Server state** quản lý bằng TanStack Query. **UI state** cục bộ dùng `useState`/`useReducer`. Không dùng Redux ở v1.
- Mỗi feature có `api.ts` (hàm gọi API) và `hooks.ts` (`useCategories`, `useCreateWord`...). Component không gọi `fetch` trực tiếp.
- Sau mutation, `invalidateQueries` các key liên quan (ví dụ thêm từ ⇒ `me`, `dashboard`, `categories`, `words`).
- Form: React Hook Form + Zod, schema Zod khớp giới hạn ở mục 11. Backend vẫn validate lại.
- **Ngày giờ hiển thị theo `timezone` của người dùng** (từ `GET /auth/me`), dùng `Intl.DateTimeFormat` với `timeZone`. Không dùng múi giờ của trình duyệt. "Thứ Tư, 02/12" lấy từ `today` do backend trả về.

### 9.2. Định tuyến

Bảng dưới ánh xạ **19 màn hình Stitch** (lưu tại `.stitch/designs/`) sang route. Một số file Stitch chỉ là **trạng thái** của cùng một màn hình.

| Route | Màn hình | File thiết kế | Topbar |
|---|---|---|---|
| `/login` | Đăng nhập | `login.html` | Không có (trang public, căn giữa) |
| `/register` | Đăng ký | `register.html` | Không có |
| `/` | Tổng quan | `dashboard.html` | Đầy đủ |
| `/categories`, `/categories/:id` | Quản lý danh mục (2 cột: danh sách danh mục + bảng từ của danh mục đang chọn; `:id` giữ lựa chọn khi tải lại trang) | `categories.html` | Đầy đủ |
| `/categories/new` | Tạo danh mục (form + xem trước) | `category-create.html` | Quay lại |
| `/words/new?categoryId=` | Thêm từ mới (form + xem trước + vừa thêm gần đây) | `word-create.html` | Quay lại |
| `/review?mode=flashcard\|daily\|weekly\|random\|category` | Kiểm tra & Flashcard | `review-flashcard.html`, `review-daily.html`, `review-by-category.html`, `review-answer-correct.html`, `review-answer-wrong.html` | Đầy đủ |
| `/review/sessions/:id/summary` | Tổng hợp kết quả | `review-summary.html` | Quay lại |
| `/grammar?tab=tenses\|structures` | Danh sách ngữ pháp (2 tab) | `grammar-list.html` | Đầy đủ |
| `/grammar/:id` | Chi tiết cấu trúc | `grammar-detail.html` | Quay lại |
| `/grammar/new`, `/grammar/:id/edit` | Thêm / sửa cấu trúc | `grammar-create.html` | Quay lại |
| `/translate` | Dịch tiếng Anh | `translation.html` | Đầy đủ |
| `/shadowing?topic=&lesson=` | Shadowing | `shadowing.html` | Đầy đủ |
| `/chat`, `/chat/:conversationId` | Chat AI (chưa chọn chủ đề / đang hội thoại) | `chat-start.html`, `chat-conversation.html` | Đầy đủ |
| `/settings` | Cài đặt | *Chưa có thiết kế* (PRD 8.1 #8) | Quay lại |

- `RequireAuth` gọi `GET /auth/me`; `401` ⇒ chuyển về `/login?next=...`, đăng nhập xong quay lại trang cũ (tiêu chí nghiệm thu 1). Đã đăng nhập mà vào `/login`, `/register` ⇒ chuyển về `/`.
- Màn hình Kiểm tra là **một trang có máy trạng thái** (`useReducer`): `chọn chế độ → chọn phạm vi → đang làm → phản hồi (đếm ngược 3 giây) → hết phiên`. Hết phiên thì chuyển sang route Tổng hợp. Vào trang mà có phiên đang dở (`GET /review-sessions/active`) ⇒ tiếp tục phiên đó (tiêu chí nghiệm thu 6).
- "Thêm từ mới" và "Tạo danh mục mới" có **cả hai dạng**: hộp thoại nhanh (từ Topbar, Tổng quan, Quản lý danh mục, màn Dịch) và trang đầy đủ. Hai dạng dùng chung schema Zod và hook.
- Chi tiết ngữ pháp lấy dữ liệu theo `:id` từ API, không truyền dữ liệu qua URL/state (PRD 4.5). Lưu cấu trúc xong ⇒ toast + về `/grammar?tab=structures`.

### 9.3. Design system
Nguồn token: `docs/DESIGN.md` (file `lexiflow_design_system.md` xuất từ Stitch), gồm bảng màu Material 3 đầy đủ cho cả sáng và tối.

**Đặt tên token theo ngữ nghĩa, không theo chế độ.** HTML Stitch dùng class kiểu `bg-light-primary`, `text-light-on-surface`. Khi chuyển sang React, **bỏ tiền tố `light-`/`dark-`**:

```css
/* styles/tokens.css (Tailwind v4) */
@import "tailwindcss";
@custom-variant dark (&:where(.dark, .dark *));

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

- Typography: class tiện ích theo thang chữ trong `DESIGN.md` (`text-display-lg`, `text-headline-md`, `text-title-lg`, `text-body-md`, `text-label-sm`, `text-mono-md`...). Số liệu luôn có `tabular-nums`.
- Bo góc: thẻ 16px (`rounded-lg`), ô nhập 12px (`rounded-md`), nút/chip `rounded-full`.
- Motion: `120ms ease-out` đổi trạng thái; `220ms cubic-bezier(0.2,0,0,1)` mở lớp phủ; `150ms` đóng. Tắt khi `prefers-reduced-motion`.
- Chế độ tối: class `dark` trên `<html>`. Lựa chọn lưu ở cài đặt người dùng (`theme`) và bản sao trong `localStorage` để trang đăng nhập và lúc tải trang không bị nháy màu.
- Sidebar: thiết kế Stitch dùng `w-64` (256px), PRD và `DESIGN.md` ghi **240px** ⇒ dùng **240px**.
- Component shadcn/ui được chỉnh theo token trên, không dùng bảng màu mặc định của shadcn.

### 9.4. Trợ năng (WCAG 2.2 AA)
- Mọi tương tác dùng được bằng bàn phím; thẻ bấm được là `<button>`/`<a>`; thẻ ngữ pháp mở bằng Enter/Space (PRD 4.5).
- Ô nhập có `<label>`, lỗi gắn `aria-describedby`. Kết quả chấm bài và đếm ngược thông báo qua `aria-live="polite"`.
- Trạng thái không chỉ dựa vào màu (có icon + chữ).
- Hộp thoại giữ focus bên trong, `Esc` để đóng, trả focus về nút đã mở.
- Mỗi màn hình có trạng thái **trống, đang tải, lỗi**.
- Playwright + `@axe-core/playwright` chạy trên mọi trang trong CI, không cho phép lỗi mức `serious` hoặc `critical` (tiêu chí nghiệm thu 10).

### 9.5. Web Speech API (`lib/speech`)
- **Phát âm từ** (nút loa ở thẻ từ, flashcard, ô dịch): `speechSynthesis` với giọng `en-US`.
- **Trình phát Shadowing** (thiết kế có nút Play, tốc độ 0.75x / 1.0x / 1.25x, thanh thời gian và làm nổi câu đang phát):
  - Phát **từng câu** bằng `SpeechSynthesisUtterance` (`lang = en-US`, `rate` = tốc độ đã chọn). Hết câu thì tự phát câu sau và đổi câu được làm nổi.
  - Thời gian hiển thị tính từ `duration_ms` của các câu (chia cho tốc độ), vì `speechSynthesis` không cho biết thời lượng thật.
  - Chọn giọng: ưu tiên giọng `en-US` của Google/Microsoft nếu có, để giọng ổn định giữa các lần nghe.
  - Khi có `audio_url`, dùng `<audio>` với `playbackRate`, giao diện không phải đổi.
- **Ghi âm nhại lại và chấm điểm** (chỉ Chrome/Edge): dùng `SpeechRecognition` (tự xin quyền micro, hiện "Đang ghi âm..."). Không dùng `MediaRecorder` vì v1 không lưu hay phát lại bản ghi.
  - *Phát âm* = tỷ lệ từ khớp giữa transcript và câu gốc (so theo từ sau chuẩn hóa).
  - *Tốc độ* = so thời gian nói (từ lúc bắt đầu tới kết quả cuối) với `duration_ms` của câu.
  - *Tổng* = trung bình có trọng số. Công thức đặt trong `features/shadowing/scoring.ts`, có unit test.
  - Thiết kế có ô **Ngữ điệu** nhưng PRD để sau v1 ⇒ **ẩn ô này**.
  - Chrome/Edge xử lý giọng nói trên máy chủ của nhà cung cấp trình duyệt ⇒ trước lần ghi âm đầu tiên hiện thông báo ngắn cho người dùng (xem Q8 mục 18).
- Từ chối micro hoặc trình duyệt không hỗ trợ ⇒ thông báo rõ ràng, vẫn cho nghe (tiêu chí nghiệm thu 9).

### 9.6. Component dùng chung (rút ra từ thiết kế Stitch)
`DESIGN.md` nhắc tới sticker sheet `components/*.html` nhưng file xuất từ Stitch không có, nên danh sách dưới đây rút ra từ 19 màn hình.

| Component | Dùng ở | Ghi chú |
|---|---|---|
| `AppShell` | Mọi trang sau đăng nhập | Sidebar trái + Topbar + vùng nội dung tối đa 1200px, lưới 12 cột, khoảng cách 24px |
| `Sidebar` | | Logo, 7 mục điều hướng (icon Material Symbols), `aria-current="page"`, cuối là avatar chữ viết tắt + tên + "Mục tiêu: N từ/ngày" |
| `Topbar` (đầy đủ) | Tổng quan, Danh mục, Kiểm tra, Ngữ pháp, Dịch, Shadowing, Chat | Tiêu đề + mô tả trang, ô tìm kiếm (mục 5.5), `StreakBadge`, nút *Thêm từ mới* |
| `Topbar` (quay lại) | Tạo danh mục, Thêm từ, Thêm/Chi tiết ngữ pháp, Tổng hợp, Cài đặt | Nút quay lại, tiêu đề + mô tả, `StreakBadge` |
| `StreakBadge` | Topbar | Icon `local_fire_department` màu accent + "N ngày" |
| `GlobalSearch` | Topbar | Combobox có gợi ý, dùng bàn phím (`role="combobox"`) |
| `ChipGroup` | Chế độ ôn tập, bộ lọc danh mục, từ loại, chủ đề Shadowing, tốc độ, trạng thái ngữ pháp | Chip dạng viên thuốc, `aria-pressed` |
| `StatusBadge` | Từ, ngữ pháp | Có icon + chữ |
| `WordCard` / `FlashCard` | Tổng quan, Flashcard, xem trước Thêm từ | Lật thẻ bằng `transform` 220ms |
| `GrammarCard` | Danh sách ngữ pháp, xem trước Thêm cấu trúc | Công thức dùng font mono màu primary |
| `PreviewPanel` | Tạo danh mục, Thêm từ, Thêm cấu trúc | Cập nhật realtime theo `watch()` của React Hook Form |
| `SessionStatsPanel` | Kiểm tra, Tổng hợp | % đúng + 3 số đếm |
| `UpNextQueue` | Kiểm tra | "Từ tiếp theo" (3 từ) |
| `SpeakButton` | Mọi nơi có nút loa | Gọi `lib/speech`, có `aria-label` |
| `StudyCalendar` | Tổng quan | Lưới tháng T2–CN, đánh dấu ngày đã học |
| `ConfirmDialog` | Xóa danh mục (ghi rõ số từ sẽ bị xóa), từ, cấu trúc, tài khoản | |
| `EmptyState`, `ErrorState`, `Skeleton` | Mọi màn hình | Stitch chưa có thiết kế, tự làm theo token |

### 9.7. Cách dùng file thiết kế khi code
- File trong `.stitch/designs/` là **bản tham chiếu** về bố cục, khoảng cách, class Tailwind và chữ trên giao diện. Không copy nguyên file vào `frontend/`.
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
| 6 | Màn Dịch thiếu nút lưu từ nổi bật | Thêm nút *Lưu vào danh mục* cho mỗi từ nổi bật |
| 7 | Phụ đề Dịch "phân tích ... cấu trúc câu", Chat "sửa lỗi câu" | Sửa phụ đề cho khớp tính năng thật |
| 8 | Chat AI chưa có danh sách lịch sử hội thoại | Thêm danh sách hội thoại + nút *Hội thoại mới* (PRD 4.6) |
| 9 | Màn Chi tiết ngữ pháp chưa có nút *Sửa*, *Xóa* | Thêm cho cấu trúc cá nhân |
| 10 | Logo khác nhau: `menu_book` (đăng nhập) và `auto_stories` (sidebar) | Thống nhất dùng `auto_stories` |
| 11 | "Chưa có tài khoản ?", "Sai rồi ! Nghĩa của từ là :" | "Chưa có tài khoản?", "Sai rồi! Nghĩa của từ là:" |
| 12 | Form nhập sẵn giá trị mẫu (Tiếng Anh du lịch, collaborate...) | Form mở ra trống, chỉ có placeholder |
| 13 | Sidebar 256px | 240px |
| 14 | Chưa có màn Cài đặt, trạng thái trống/lỗi, hộp thoại xác nhận xóa | Tự thiết kế theo token |
| 15 | Chip lọc danh mục hiện số **từ** ("Tất cả (370)"), nhưng bộ lọc lọc **danh mục** | Hiện số danh mục (xem Q6) |
| 16 | Nút "Làm bài trắc nghiệm" ở Tổng quan, nhưng ứng dụng không có bài trắc nghiệm | Đổi thành "Làm bài kiểm tra", mở chế độ *Theo ngày* (xem Q9) |
| 17 | Thẻ Shadowing ở Tổng quan ghi "3 phút", bài thật 48 giây | Lấy thời lượng thật (PRD 8.1 #6) |
| 18 | Dashboard ghi "45 cấu trúc câu thông dụng" | "N cấu trúc của bạn", N là số thật (PRD 4.5) |

---

## 10. Thời gian & múi giờ
- Server chạy UTC. DB lưu `timestamptz`.
- Một bean `Clock` dùng chung toàn ứng dụng; test thay bằng `Clock.fixed`. Không gọi `LocalDate.now()` / `Instant.now()` không tham số trong service hoặc domain.
- `UserTimeService` cung cấp `today(user)`, `startOfDay(date, zone)`, `startOfTomorrow(user)` dựa trên `app_user.timezone`.
- `timezone` chỉ nhận ID hợp lệ của IANA (`ZoneId.of`), mặc định `Asia/Ho_Chi_Minh`.

---

## 11. Giới hạn dữ liệu & hạn mức

Bảng tổng hợp mọi giới hạn. Áp dụng ở Zod (FE), Bean Validation (BE) và `CHECK` (DB). Độ dài tính sau khi cắt khoảng trắng hai đầu.

| Mục | Giới hạn | Nguồn |
|---|---|---|
| Họ và tên | 1–60 ký tự | Đề xuất |
| Tên đăng nhập | 3–30 ký tự, chỉ `a-z 0-9 . _`, không phân biệt hoa thường | Đề xuất (Q5) |
| Mật khẩu | 8–128 ký tự | PRD 4.1 + đề xuất mức trên |
| Mục tiêu ngày | 1–200 từ, mặc định 25 | Đề xuất |
| Tên danh mục | 1–60 ký tự, không trùng trong cùng người dùng | PRD 6.5, 4.3 |
| Mô tả danh mục | ≤ 200 ký tự | PRD 6.5 |
| Số danh mục mỗi người | 100 | PRD 6.5 |
| Từ tiếng Anh | 1–80 ký tự | PRD 6.5 |
| Nghĩa tiếng Việt | 1–200 ký tự (cả chuỗi, gồm nhiều nghĩa cách nhau dấu phẩy) | PRD 6.5 |
| Câu ví dụ / nghĩa câu ví dụ | ≤ 300 ký tự mỗi trường | PRD 6.5 |
| Số từ mỗi người | 5.000 | PRD 6.5 |
| Từ mỗi trang | 10 | PRD 4.3 |
| Từ mỗi phiên ôn | ≤ 50; chế độ Ngẫu nhiên 10 | PRD 4.4 |
| Tiêu đề / công thức / mô tả / ví dụ ngữ pháp | 120 / 200 / 500 / 500 ký tự | PRD 4.5 |
| Số cấu trúc ngữ pháp mỗi người | 200 | PRD 4.5 |
| Tin nhắn chat | ≤ 500 ký tự; 100 tin/ngày/người | PRD 4.6 |
| Chủ đề hội thoại nhập tay | ≤ 100 ký tự | Đề xuất |
| Văn bản dịch | ≤ 500 ký tự; 100 lượt/ngày/người | PRD 4.7 |
| Chuỗi tìm kiếm | 2–50 ký tự, tối đa 10 kết quả | Đề xuất |
| Đăng nhập sai | 5 lần / 15 phút / tên đăng nhập; 20 lần / 15 phút / IP | PRD 4.1 + đề xuất |
| Đăng ký | 5 tài khoản / giờ / IP | Đề xuất (PRD Q2) |
| Chi phí AI toàn hệ thống | 0,66 USD/ngày (≈ 20 USD/tháng) | PRD Q6 |

---

## 12. Kiểm thử

| Loại | Công cụ | Phạm vi bắt buộc |
|---|---|---|
| Unit (domain) | JUnit 5, AssertJ (+ `@ParameterizedTest`) | `AnswerGrader`, `LeitnerScheduler`, `StreakCalculator`, `GrammarTitleParser`, `GrammarExampleParser`: mọi quy tắc PRD và các ví dụ ở mục 7 |
| Service | JUnit + Mockito | Giới hạn dữ liệu, luồng phiên ôn tập, hạn mức AI (kể cả hoàn lượt) |
| Controller | `@WebMvcTest` + MockMvc | Validate, mã lỗi (mục 5.4), CSRF, 401 |
| Integration | `@SpringBootTest` + **Testcontainers PostgreSQL** | Migration, truy vấn chọn từ theo múi giờ, giới hạn khi request song song, **cách ly dữ liệu A/B trên mọi endpoint** |
| AI | `FakeAiGateway` | Stream thành công, lỗi giữa chừng, JSON sai định dạng, không gửi tên người dùng |
| FE unit/component | Vitest + RTL + MSW | Form, hook, máy trạng thái màn Kiểm tra, công thức chấm Shadowing |
| E2E | Playwright + axe | Luồng chính PRD 3.2, tải lại trang giữa phiên, kiểm tra trợ năng |

- Lệnh: `./mvnw verify` (backend), `npm run test`, `npm run test:e2e` (frontend).
- Ánh xạ tiêu chí nghiệm thu PRD sang test ở mục 17.
- Task chỉ được đánh dấu hoàn thành khi test tương ứng chạy xanh (theo quy tắc agent). Không được tắt hay bỏ qua test để CI xanh.

---

## 13. Môi trường & cấu hình

### 13.1. Chạy local
```bash
# 1. Khởi động PostgreSQL
docker compose up -d postgres

# 2. Backend (cổng 8080, profile dev) - Flyway tự chạy migration
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev

# 3. Frontend (cổng 5173, proxy /api -> 8080)
cd frontend && npm install && npm run dev
```

### 13.2. Biến môi trường

| Biến | Ví dụ | Ghi chú |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/vocasmart` | |
| `DB_USERNAME` / `DB_PASSWORD` | `vocasmart` / *(bí mật)* | |
| `ANTHROPIC_API_KEY` | *(bí mật)* | Không có ⇒ AI tắt (`AI_DISABLED`), app vẫn chạy |
| `AI_MODEL` | `claude-haiku-5-5` | |
| `AI_PRICE_INPUT_PER_MTOK` / `AI_PRICE_OUTPUT_PER_MTOK` | theo bảng giá hiện hành | Dùng để ước tính chi phí |
| `AI_DAILY_COST_CAP_USD` | `0.66` | |
| `AI_CHAT_DAILY_LIMIT` / `AI_TRANSLATE_DAILY_LIMIT` | `100` / `100` | |
| `SESSION_COOKIE_SECURE` | `true` (prod) | `false` khi dev HTTP |

### 13.3. Triển khai
- **Backend**: build jar ⇒ Docker image `eclipse-temurin:21-jre`, chạy bằng user không phải root.
- **Frontend**: `npm run build` ⇒ file tĩnh phục vụ bởi **Nginx**. Nginx reverse proxy `/api/` sang backend, tắt buffering cho đường dẫn SSE (`proxy_buffering off`, `proxy_read_timeout 75s`).
- **Database**: PostgreSQL managed hoặc container có volume + backup hằng ngày, giữ 7 bản.
- `docker-compose.yml` profile `full` chạy đủ `postgres`, `backend`, `nginx` để demo.

### 13.4. CI (GitHub Actions)
- `backend.yml`: `./mvnw verify` (bao gồm Testcontainers) khi thay đổi `backend/**` hoặc `database/**`.
- `frontend.yml`: `npm ci`, `lint`, `typecheck`, `test`, `build` khi thay đổi `frontend/**`.
- `e2e.yml`: chạy Playwright trên stack docker compose cho PR vào `main`.

---

## 14. Quan sát & vận hành
- Spring Boot Actuator: `health`, `info`, `metrics` (chỉ `health` public).
- Log JSON có `requestId` (MDC), không chứa dữ liệu cá nhân hay nội dung chat/dịch.
- Metric quan trọng: số lần gọi AI, token, chi phí ước tính/ngày, tỷ lệ lỗi AI, độ trễ token đầu tiên của chat (mục tiêu < 3 giây), số lần đăng nhập sai.
- Cảnh báo khi chi phí AI trong ngày đạt 80% trần.

---

## 15. Hiệu năng
- Index: `word(user_id, next_review_at)`, `word(user_id, category_id, created_at)`, `word(user_id, created_at)`, `study_day(user_id, day)`, GIN `pg_trgm` trên `unaccent(lower(term))` và `unaccent(lower(meaning_text))` cho tìm kiếm.
- Dashboard và danh sách danh mục tổng hợp bằng ít truy vấn `COUNT ... FILTER (WHERE ...)` thay vì N+1.
- FE: code-split theo route (`React.lazy`), font `font-display: swap`, mục tiêu LCP < 2,5 giây trên 4G (PRD 6.1).
- API thông thường mục tiêu < 200 ms (p95).

---

## 16. Quyết định kiến trúc (ADR tóm tắt)

| # | Quyết định | Lý do | Phương án đã cân nhắc |
|---|---|---|---|
| 1 | Monolith Spring Boot, chia package theo tính năng | Nhóm nhỏ, phạm vi v1 vừa phải, dễ vận hành | Microservices (quá phức tạp cho v1) |
| 2 | Session cookie + Spring Session JDBC | PRD yêu cầu cookie HttpOnly + CSRF; thu hồi phiên dễ | JWT (khó thu hồi, dễ lưu sai chỗ ở FE) |
| 3 | Migration SQL đặt ở `database/`, Maven copy vào classpath | Đúng cấu trúc monorepo mong muốn, 1 nguồn sự thật | Để trong `backend/src/main/resources` |
| 4 | Spring MVC + virtual threads + `SseEmitter` | Quen thuộc với Spring dev, đủ cho streaming | WebFlux (phức tạp hơn, phải dùng R2DBC) |
| 5 | Anthropic Java SDK sau interface `AiGateway` | Ít phụ thuộc, dễ thay model/nhà cung cấp, dễ test | Spring AI (thêm tầng trừu tượng, phụ thuộc lịch phát hành) |
| 6 | Leitner 6 hộp | PRD Q4, dễ giải thích | SM-2 |
| 7 | Shadowing chấm trên trình duyệt | Miễn phí, không cần backend xử lý âm thanh. Đổi lại: chỉ chạy trên Chrome/Edge và âm thanh do nhà cung cấp trình duyệt xử lý | Dịch vụ chấm phát âm trả phí |
| 8 | UUID làm khóa chính | Không lộ quy mô, khó đoán | `bigint identity` |
| 9 | Token màu đặt tên theo ngữ nghĩa, đổi giá trị bằng class `.dark` | Bảng màu sáng/tối trong `DESIGN.md` đầy đủ; component không cần viết `dark:` | Giữ class `light-*`/`dark-*` của Stitch |
| 10 | Material Symbols + font tự host | Đúng thiết kế, không phụ thuộc CDN, CSP chặt hơn | lucide-react (mặc định của shadcn) |
| 11 | Shadowing v1 phát bằng `speechSynthesis` theo từng câu | Không cần soạn và lưu file âm thanh; có `audio_url` để nâng cấp sau | Sinh sẵn file mp3 bằng dịch vụ TTS |
| 12 | Màn Kiểm tra là 1 trang có máy trạng thái | Thiết kế gom 5 chế độ và các trạng thái vào cùng khung | Mỗi chế độ một route |
| 13 | Chấm bài gõ nghĩa ở backend, không gửi nghĩa trước khi trả lời | Kết quả và lịch ôn đáng tin cậy | Chấm ở frontend |
| 14 | Nghĩa lưu 1 cột `meaning_text`, tách theo dấu phẩy khi chấm | Bỏ được 1 bảng và 1 phép join; tìm kiếm theo nghĩa dùng index trigram trên cùng cột | Bảng `word_meaning` riêng |
| 15 | Repository dữ liệu người dùng không kế thừa `JpaRepository` | Quên lọc `userId` thì không biên dịch được, thay vì chỉ dựa vào review code | Chỉ quy ước + review |
| 16 | Tin nhắn chat chỉ lưu khi stream hoàn tất | Không có tin "mồ côi" khi AI lỗi, gửi lại không bị trùng | Lưu tin người dùng trước khi gọi AI |

---

## 17. Truy vết yêu cầu PRD

| PRD | Nội dung | Mục trong tài liệu này | Kiểm chứng |
|---|---|---|---|
| 4.1 | Tài khoản | 4.3, 5.2 (Auth), 6.1–6.3, 11 | Controller test + E2E đăng ký/đăng nhập |
| 4.2 | Tổng quan | 7.5, 7.6, 5.2 (Dashboard) | Integration test số liệu dashboard |
| 4.3 | Danh mục & từ vựng | 4.3, 4.4, 5.2 (Category, Word), 11 | Integration test giới hạn, trùng tên |
| 4.4 | Kiểm tra & Flashcard | 5.3, 7.1, 7.2, 7.7 | Unit test domain + E2E 5 chế độ |
| 4.5 | Ngữ pháp | 4.3, 5.2 (Grammar), 7.4, 9.2 | Integration test 12 thì + cấu trúc cá nhân |
| 4.6 | Chat AI | 8.1–8.4 | Test với `FakeAiGateway` |
| 4.7 | Dịch | 8.5 | Test với `FakeAiGateway` |
| 4.8 | Shadowing | 4.3, 9.5 | Unit test `scoring.ts` + E2E từ chối micro |
| 4.9 | Tìm kiếm | 5.5 | Integration test tìm không dấu |
| 4.10 | Mục tiêu ngày, streak, cài đặt | 7.3, 7.5, 10, 5.2 (User) | Unit test streak theo múi giờ |
| 5 | Thiết kế | 9.3, 9.6–9.8 | Đối chiếu `.stitch/designs/` |
| 6.1 | Hiệu năng | 15 | Lighthouse ở CI (tùy chọn) |
| 6.2 | Bảo mật | 6, 8.2 | Test cách ly A/B, test không gửi tên sang AI |
| 6.3 | Trợ năng | 9.4 | axe trong Playwright |
| 6.4 | AI lỗi & chi phí | 8.3, 7.6 | Test tắt AI, phần từ vựng vẫn chạy |
| 6.5 | Giới hạn dữ liệu | 11 | Controller + integration test |
| AC 1 | Chưa đăng nhập ⇒ về `/login` | 9.2 | E2E |
| AC 2 | Không thấy dữ liệu người khác | 6.3 | Integration test A/B mọi endpoint |
| AC 3 | Người mới tự làm được phiên đầu | 9.2, 9.6 (trạng thái trống) | E2E luồng PRD 3.2 |
| AC 4–5 | 5 chế độ, chấm đúng, lịch ôn đúng | 7.1, 7.2, 7.7 | Unit + integration + E2E |
| AC 6 | Tải lại trang không mất tiến độ | 4.3 (`review_session_item`), 9.2 | E2E |
| AC 7 | Ngữ pháp | 4.3, 5.2 | Integration test |
| AC 8 | Chat, dịch | 8 | Test với `FakeAiGateway` |
| AC 9 | Shadowing | 9.5 | E2E (Chrome) |
| AC 10 | Bàn phím, trợ năng, khớp Stitch | 9.4, 9.7 | axe + review giao diện |
| AC 11 | AI lỗi vẫn dùng được phần từ vựng | 3.1, 8.3 | Integration test khi `AiGateway` lỗi |

---

## 18. Câu hỏi mở (cần chủ dự án xác nhận)

Các điểm PRD chưa quy định hoặc quy định có rủi ro. Cột *Mặc định* là cách sẽ làm nếu chưa có trả lời; xác nhận xong thì cập nhật PRD và xóa dòng tương ứng ở đây.

| # | Câu hỏi | Mặc định | Ghi chú của Tech Lead / BA |
|---|---|---|---|
| Q1 | Ôn một từ **chưa đến hạn** (chế độ Ngẫu nhiên, Theo danh mục, Theo tuần) và trả lời đúng thì có lên hộp không? | Có, đúng như PRD 4.4 | Rủi ro: ôn Ngẫu nhiên nhiều lần trong một ngày có thể đẩy từ lên hộp 5 (30 ngày) dù chưa thật sự nhớ. **Khuyến nghị:** chỉ lên hộp khi từ đến hạn, còn trả lời sai thì luôn về hộp 0 |
| Q2 | Flashcard "Cần ôn thêm" tính là đúng hay sai trong % đúng và "Ôn lại từ sai"? | Sai (chỉ "Đã thuộc" là đúng) | Người học tự nhận chưa chắc thì nên được ôn lại |
| Q3 | Xóa danh mục còn từ thì xử lý thế nào? | Xóa luôn các từ, hộp thoại ghi rõ "Sẽ xóa N từ" | Phương án khác: bắt chuyển từ sang danh mục khác trước khi xóa |
| Q4 | Có cho trùng từ tiếng Anh trong cùng danh mục? | Không (không phân biệt hoa thường) | Khác danh mục thì cho trùng |
| Q5 | Quy tắc tên đăng nhập? | 3–30 ký tự, `a-z 0-9 . _` | PRD chỉ nói "duy nhất, không phân biệt hoa thường" |
| Q6 | Số trên chip lọc danh mục là số danh mục hay số từ? Thế nào là danh mục "Đã thuộc"? | Số danh mục. "Đã thuộc" = có ≥ 1 từ và mọi từ ở hộp ≥ 3 | Thiết kế đang hiện số từ, chưa khớp với ý nghĩa bộ lọc |
| Q7 | Quy tắc "câu trả lời chứa trọn đáp án là đúng" khiến "không khả thi" được chấm đúng cho đáp án "khả thi". Có xử lý từ phủ định không? | Giữ đúng quy tắc PRD | **Khuyến nghị:** coi là sai nếu phần thừa có từ phủ định (`không`, `chẳng`, `chưa`) |
| Q8 | Shadowing: Chrome/Edge gửi giọng nói tới máy chủ của nhà cung cấp trình duyệt. Có chấp nhận? | Chấp nhận, hiện thông báo trước lần ghi âm đầu tiên | Ảnh hưởng tới cam kết quyền riêng tư (PRD 6.2) |
| Q9 | Nút "Làm bài trắc nghiệm" ở Tổng quan mở bài gì? | Đổi nhãn thành "Làm bài kiểm tra", mở chế độ *Theo ngày* | v1 không có dạng trắc nghiệm nhiều lựa chọn |
| Q10 | Lần gọi AI bị lỗi có trừ lượt trong ngày không? | Không, hoàn lại lượt | |

---

## 19. Ngoài phạm vi v1
- Quên mật khẩu qua email, đăng nhập OAuth.
- Giao diện di động / responsive (HTML Stitch có sẵn nút menu và breakpoint `lg:` nhưng v1 chỉ làm desktop).
- Nhập/xuất CSV, chấm ngữ điệu, chọn trình độ cho AI.
- Lưu lịch sử dịch, lưu hoặc phát lại bản ghi Shadowing, file âm thanh Shadowing thu sẵn.
- Cache phân tán (Redis), triển khai nhiều instance (khi đó chuyển rate-limit sang Redis).

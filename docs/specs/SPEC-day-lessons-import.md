# Spec: Nhập bài học từ JSON và Học theo buổi

Status: draft, chờ chủ dự án duyệt (đã chốt 3 câu hỏi mở ngày 16/12/2026)
Ngày: 16/12/2026

## Mục tiêu

Chủ dự án học tiếng Anh với gia sư AI trên Mistral theo **lộ trình 90 buổi**. Mỗi buổi có 2 chủ đề từ vựng (khoảng 20 từ/chủ đề từ Buổi 15) và 2 điểm ngữ pháp; Buổi 8, 15, 22, 29… là buổi kiểm tra tổng hợp nhưng vẫn có bài mới. Một buổi có thể kéo dài nhiều ngày (Buổi 23: 09/12 → 16/12/2026). Chủ dự án muốn:

1. **Nhập bài học**: sau mỗi buổi, dán JSON do Mistral xuất vào Voca Smart, không phải gõ tay từng từ và từng cấu trúc.
2. **Học theo buổi**: xem lại một buổi đã nhập thành một bài học đầy đủ (từ mới theo chủ đề + toàn bộ lý thuyết ngữ pháp), ôn riêng từ của buổi đó, và biết mình đang ở buổi nào của lộ trình.

Người dùng: người học dùng desktop ≥ 1280px. Nguồn dữ liệu chính là Mistral, nhưng định dạng không phụ thuộc Mistral (AI khác hoặc tự viết tay đều nhập được).

**Ngoài phạm vi:** xuất dữ liệu, nhập CSV/Excel, gọi AI từ Voca Smart để sinh bài, chia sẻ bài học, nhập điểm quiz/bài tập về nhà/bảng lỗi của sổ theo dõi.

## Quyết định của chủ dự án (16/12/2026)

| # | Câu hỏi | Quyết định |
|---|---|---|
| 1 | Danh mục theo ngày hay theo chủ đề? | Theo lộ trình thật: **mỗi chủ đề từ vựng là một danh mục** (tên = tên chủ đề, ví dụ "Máy tính & Internet"). Một buổi có 2 chủ đề ⇒ 2 danh mục. Từ vẫn gắn với buổi qua `word.lesson_id`. |
| 2 | Bài học có liên kết tới 12 thì hệ thống không? | **Có.** File có trường `tenses` (tên tiếng Anh của thì); màn chi tiết buổi hiện thẻ liên kết tới trang thì đó. |
| 3 | Có hiện "Hôm nay: Ngày N" không? | **Có, nhưng theo buổi, không theo ngày lịch.** Lộ trình không học mỗi ngày (Buổi 23 bắt đầu ngày 09/12, tức ngày lịch thứ 66 kể từ 05/10), nên đếm theo ngày bắt đầu sẽ sai. Ứng dụng hiện "Đang học: Buổi 23 / 90 · Tiếp theo: Buổi 24", tính từ các buổi đã nhập. |

## Thay đổi tài liệu cần làm trước khi code

- PRD mục 9, câu Q9 ("Có nhập/xuất từ vựng bằng CSV? Không có ở v1"): đổi thành "Có nhập bài học bằng JSON (`vocasmart-import` v1), không có xuất và không có CSV", và thêm mục PRD 4.x *Nhập bài học* + *Học theo buổi*.
- `TECH_ARCHITECTURE.md`: bảng `lesson`, `lesson_tense`, `import_batch`, cột mới (mục 4), endpoint (mục 5), domain `ImportValidator` (mục 7), route FE (mục 9.2), cấu hình `vocasmart.lessons.roadmap-sessions` (mặc định 90), quyết định `Q60`.
- `API_DESCRIPTION.md`: các endpoint ở mục *API* bên dưới, cùng PR với code backend.

## Định dạng file `vocasmart-import` v1

Một file là **một buổi học**. Mistral thường bọc JSON trong khối ` ```json … ``` `: backend tự bỏ khung này và mọi chữ ngoài cặp `{ … }` ngoài cùng trước khi parse.

```json
{
  "format": "vocasmart-import",
  "version": 1,
  "source": "mistral",
  "session": 20,
  "studiedFrom": "2026-11-26",
  "studiedTo": "2026-11-27",
  "topics": [
    {
      "name": "Máy tính & Internet",
      "words": [
        { "term": "log in", "partOfSpeech": "PHRASAL_VERB", "meaning": "đăng nhập",
          "example": "Log in with your username.", "exampleMeaning": "Đăng nhập bằng tên đăng nhập." }
      ]
    },
    { "name": "Bưu điện & gửi hàng", "words": [ … ] }
  ],
  "tenses": [],
  "grammar": [
    { "title": "Động từ sai khiến (Causative Verbs)", "formula": "make/let/help + someone + V",
      "description": "…", "example": "She made me rewrite it.\n(Cô ấy bắt tôi viết lại.)",
      "details": "## Công thức\n| make + someone + V\n## Ví dụ\n> She made me rewrite it.\n= Cô ấy bắt tôi viết lại." }
  ]
}
```

| Trường | Bắt buộc | Quy tắc (khớp schema hiện có) |
|---|---|---|
| `format` | có | Đúng `vocasmart-import`. Sai ⇒ lỗi cả file |
| `version` | có | Hiện chỉ nhận `1`. Số khác ⇒ lỗi cả file "Phiên bản file chưa hỗ trợ" |
| `source` | không | Tối đa 30 ký tự, chỉ để hiển thị trong lịch sử |
| `session` | có | Số buổi, nguyên 1–365. Nhận cả tên cũ `day` (bản thử đầu tiên với Mistral) |
| `studiedFrom`, `studiedTo` | không | Ngày `YYYY-MM-DD`; `studiedTo` ≥ `studiedFrom`. Thiếu ⇒ để trống, không báo lỗi |
| `topics[]` | không (≤ 4) | Mỗi chủ đề thành một danh mục. Được rỗng (phần TIẾP của bài dài chỉ có ngữ pháp), nhưng file phải có ít nhất một chủ đề, một cấu trúc hoặc một thì |
| `topics[].name` | có | 1–60 ký tự (như `category.name`) |
| `topics[].description` | không | ≤ 200 ký tự |
| `topics[].words[].term` | có | 1–80 ký tự |
| `…words[].partOfSpeech` | không | `VERB`, `NOUN`, `ADJECTIVE`, `ADVERB`, `PHRASAL_VERB`, `PHRASE`, hoặc null. Chấp nhận chữ thường và ký hiệu của sổ học (`n.` ⇒ `NOUN`, `v.` ⇒ `VERB`, `adj.`, `adv.`, `phr. v.` ⇒ `PHRASAL_VERB`, `expr.` ⇒ `PHRASE`); từ có nhiều từ loại (`n./v.`) lấy từ loại đầu; giá trị lạ ⇒ null + cảnh báo |
| `…words[].meaning` | có | 1–200 ký tự |
| `…words[].example`, `exampleMeaning` | không | ≤ 300 ký tự |
| `tenses[]` | không | Tên tiếng Anh của thì hệ thống, so không phân biệt hoa thường với `grammar_topic.title_en` của 12 thì (ví dụ `"Present Simple"`, `"Past Perfect"`). Tên không khớp ⇒ cảnh báo, bỏ qua |
| `grammar[].title` | có | 1–120 ký tự, mẫu "Tên tiếng Việt (English name)", tách bằng `GrammarTitleParser` |
| `grammar[].formula` | có | 1–200 ký tự |
| `grammar[].description`, `example` | có | Không giới hạn (V4) |
| `grammar[].details` | không | Không giới hạn; cú pháp dòng của V3 (`## - 1. \| > =`) |

- **Tương thích bản thử đầu tiên:** file có `category` + `words` ở cấp ngoài (như 4 file Mistral thử ngày 16/12/2026) được đọc như một chủ đề duy nhất, kèm cảnh báo "Nên tách từ theo chủ đề (`topics`)".
- Trường lạ được bỏ qua (Mistral thêm trường cũng không hỏng). Mỗi file tối đa 300 từ và 30 cấu trúc; body tối đa 512 KB.
- Trường thêm `exercises[]` (bài tập kiểu TOEIC soạn sẵn, tối đa 30 câu) được lưu cho màn Luyện tập: định dạng và cách kiểm tra ở `SPEC-lesson-practice.md` (giai đoạn 2). Câu lỗi bị bỏ qua, không làm lỗi cả file; file không có trường này nhập như cũ.

### Chuẩn hóa và cảnh báo (rút ra khi thử với Mistral ngày 16/12/2026)

Mỗi dòng có một trong 4 trạng thái: **Mới**, **Trùng** (bỏ qua hoặc cập nhật), **Cảnh báo** (vẫn nhập được), **Lỗi** (không nhập).

| Tình huống | Xử lý |
|---|---|
| Khối ` ```json ` hoặc chữ thừa quanh JSON | Tự bỏ, không báo |
| `meaning` lặp nghĩa (`"trực tuyến, trực tuyến"`) | Tự gộp, không báo |
| `meaning` có phần trong ngoặc (`"giới thiệu (bản thân ai đó)"`) | **Cảnh báo**: phần trong ngoặc làm `AnswerGrader` chấm sai khi gõ một phần. Tùy chọn *Bỏ phần trong ngoặc* (mặc định bật) |
| `partOfSpeech` lạ | Đặt null, **Cảnh báo** |
| Tên thì trong `tenses` không khớp 12 thì | **Cảnh báo**, bỏ qua tên đó |
| Tiêu đề ngữ pháp không có tên tiếng Anh trong ngoặc **ở cuối** (kể cả tiêu đề dạng công thức như "… + (not) to V") | **Cảnh báo** |
| `details` có nội dung nhưng không có dòng `> ` nào | **Cảnh báo** "Bài học chưa có câu ví dụ theo ký hiệu > / =" |
| Dòng `> ` không có dòng `= ` ngay sau | **Cảnh báo** |
| Trường bắt buộc rỗng hoặc quá dài | **Lỗi** dòng đó, các dòng khác vẫn nhập |
| Cùng `term` xuất hiện hai lần trong một chủ đề | Dòng sau là **Trùng** |
| Tiêu đề trùng một trong 12 thì hệ thống | **Trùng**, bỏ qua, và tự thêm thì đó vào `tenses` của buổi |
| Dòng `- ` chứa câu tiếng Anh (ví dụ "Sai: … → Đúng: …") | Không báo |

Toàn bộ phần kiểm tra và chuẩn hóa là hàm thuần `com.vocasmart.domain.importing.ImportValidator` (chỉ JDK, có unit test), service chỉ gọi nó rồi tra trùng trong DB.

## Mô hình dữ liệu

Migration `V9__lessons_and_import.sql`:

```sql
create table lesson (
    id             uuid         primary key default gen_random_uuid(),
    user_id        uuid         not null references app_user (id) on delete cascade,
    session_number integer      not null check (session_number between 1 and 365),
    title          varchar(120) not null,         -- tên các chủ đề nối bằng " · "
    studied_from   date,
    studied_to     date,
    status         varchar(12)  not null default 'NOT_STARTED'
                   check (status in ('NOT_STARTED', 'IN_PROGRESS', 'DONE')),
    created_at     timestamptz  not null default now(),
    updated_at     timestamptz  not null default now(),
    constraint lesson_user_session_uq unique (user_id, session_number),
    constraint lesson_id_user_uq unique (id, user_id),
    constraint lesson_dates_valid check (studied_to is null or studied_from is null or studied_to >= studied_from)
);

create table lesson_tense (                       -- liên kết buổi với 12 thì hệ thống
    lesson_id uuid not null references lesson (id) on delete cascade,
    topic_id  uuid not null references grammar_topic (id) on delete cascade,
    primary key (lesson_id, topic_id)
);

create table import_batch (
    id              uuid        primary key default gen_random_uuid(),
    user_id         uuid        not null references app_user (id) on delete cascade,
    lesson_id       uuid,
    source          varchar(30),
    content_hash    char(64)    not null,         -- SHA-256 của JSON đã chuẩn hóa
    words_created   integer     not null,
    words_updated   integer     not null,
    grammar_created integer     not null,
    skipped         integer     not null,
    created_at      timestamptz not null default now(),
    constraint import_batch_lesson_fk foreign key (lesson_id, user_id)
        references lesson (id, user_id) on delete set null (lesson_id)
);
create index import_batch_user_created_idx on import_batch (user_id, created_at desc);

alter table word          add column lesson_id uuid, add column import_batch_id uuid;
alter table grammar_topic add column lesson_id uuid, add column import_batch_id uuid;
-- FK (lesson_id) → lesson on delete set null; (import_batch_id) → import_batch on delete set null; index theo lesson_id
```

Quyết định:

- **Mỗi chủ đề là một danh mục** (quyết định 1). Đã có danh mục cùng tên (không phân biệt hoa thường) thì dùng luôn. Ở bước xem trước, người học đổi được danh mục cho từng chủ đề.
- **Buổi gắn với từ qua `word.lesson_id`, không qua danh mục.** Dù chủ đề được nhập vào danh mục có sẵn, màn *Học theo buổi* vẫn hiện đủ, nhóm theo danh mục.
- **Một buổi một bài** (`unique (user_id, session_number)`). Nhập lại cùng buổi (ví dụ lần sau Mistral xuất đủ hơn) thì gộp vào bài cũ; `studied_from`/`studied_to` mở rộng theo file mới.
- **Từ và cấu trúc vẫn là dữ liệu bình thường**: sửa, xóa, ôn, tìm kiếm như từ thêm tay. Xóa bài học không xóa từ (chỉ đặt `lesson_id = null`); muốn xóa sạch thì dùng *Hoàn tác* lần nhập.
- `grammar_topic` từ file nhập luôn là `CUSTOM` của người dùng; `details` lưu nguyên văn để không mất nội dung lý thuyết.
- **Tiến độ lộ trình suy ra, không lưu cột riêng** (theo kiến trúc mục 4.5): *Đang học* = buổi có số lớn nhất mà trạng thái khác *Đã học*, nếu không có thì buổi lớn nhất đã nhập; *Tiếp theo* = số buổi lớn nhất đã nhập + 1; tổng số buổi lấy từ cấu hình `vocasmart.lessons.roadmap-sessions` (90).

## Hành vi

### A. Nhập bài học (`/import`)

1. **Nguồn**: ô *Dán nội dung JSON* (chính) và nút *Chọn file .json*. Nút *Kiểm tra* gửi xem trước.
2. **Xem trước** (không ghi DB): tóm tắt "Buổi 20 · 26/11 – 27/11 · 2 chủ đề · 44 từ mới · 2 cấu trúc · 3 cảnh báo · 0 lỗi", rồi bảng Từ vựng nhóm theo chủ đề, bảng Ngữ pháp, danh sách thì liên kết, với nhãn trạng thái từng dòng và lý do. Tùy chọn:
   - *Danh mục cho từng chủ đề*: mặc định tạo mới theo tên chủ đề (hoặc dùng danh mục cùng tên đã có); đổi được sang danh mục có sẵn.
   - *Từ đã có trong danh mục*: **Bỏ qua** (mặc định) hoặc **Cập nhật nghĩa và ví dụ** (không đổi lịch ôn, PRD 4.3).
   - *Bỏ phần trong ngoặc ở nghĩa* (mặc định bật).
   - File đã nhập trước đó (trùng `content_hash`): hiện "File này đã nhập lúc …", vẫn cho nhập lại.
3. **Nhập**: nút *Nhập N mục* bị tắt khi không có dòng hợp lệ. Ghi trong một transaction, rồi toast "Đã nhập 44 từ, 2 cấu trúc, bỏ qua 0" và chuyển tới `/lessons/20`.
4. **Lịch sử nhập** (cùng trang, bên dưới): mỗi lần nhập có thời điểm, buổi, nguồn, số đếm, nút *Hoàn tác*. Hoàn tác xóa các từ và cấu trúc **do lần nhập đó tạo**, không trả lại nội dung cũ cho các từ bị cập nhật (ghi rõ trong hộp thoại xác nhận); bài học không còn mục nào thì xóa bài.

### B. Học theo buổi (`/lessons`, `/lessons/:session`)

**Danh sách buổi học (`/lessons`)**
- Đầu trang là khối **Lộ trình**: "Đang học: Buổi 23 / 90", thanh tiến độ (số buổi *Đã học* / 90), nút *Xem lại Buổi 23* và *Nhập Buổi 24*.
- Lưới thẻ theo thứ tự buổi tăng dần: "Buổi 20", ngày học (26/11 – 27/11), tên các chủ đề, "44 từ · 2 cấu trúc", thanh tiến độ % từ *Đã thuộc*, nhãn trạng thái buổi (*Chưa học* / *Đang học* / *Đã học*). Buổi còn thiếu giữa hai buổi đã nhập hiện thẻ mờ "Buổi 19 · Chưa nhập".
- Chip lọc *Tất cả*, *Chưa học*, *Đang học*, *Đã học*. Nút *Nhập bài học* mở `/import`.
- Trạng thái trống: "Chưa có buổi học nào. Dán JSON buổi học đầu tiên để bắt đầu." kèm nút *Nhập bài học*.

**Chi tiết buổi học (`/lessons/:session`)**
- Đầu trang: "Buổi 20 · Máy tính & Internet · Bưu điện & gửi hàng", ngày học, số từ, số cấu trúc, ba nút trạng thái buổi *Chưa học* / *Đang học* / *Đã học* (giống màn Chi tiết ngữ pháp), nút *Buổi trước* / *Buổi sau* (nhảy tới buổi đã nhập gần nhất).
- **Phần 1 – Từ mới**: mỗi chủ đề một khối có tên chủ đề và link tới danh mục. Trong khối là danh sách đầy đủ (không phân trang): nút loa, từ, từ loại, nghĩa, câu ví dụ + nghĩa, huy hiệu trạng thái từ (theo hộp Leitner như danh sách từ hiện có). Nút *Ôn từ của buổi này* (Flashcard hoặc Gõ nghĩa) mở phiên ôn với phạm vi `LESSON`.
- **Phần 2 – Ngữ pháp**: mỗi cấu trúc hiện đầy đủ tiêu đề, công thức, mô tả, ví dụ và **toàn bộ bài học chi tiết**, dựng lại bằng `GrammarLesson` (cùng cách hiển thị màn Chi tiết ngữ pháp), kèm trạng thái học và link *Mở trang ngữ pháp*.
- **Phần 3 – Thì đã học trong buổi** (quyết định 2, chỉ hiện khi có): thẻ của từng thì hệ thống (tên, công thức, trạng thái học), bấm vào mở `/grammar/:id`.
- Mục lục bên phải (sticky): từng chủ đề từ vựng, từng cấu trúc ngữ pháp, các thì, để nhảy nhanh trong bài dài.
- Buổi chưa nhập ⇒ 404 "Chưa có bài học Buổi N" kèm nút *Nhập bài học*.

**Ôn theo buổi**: thêm `LESSON` vào `ReviewScope` (`POST /review-sessions` nhận `lessonId`), chọn từ có `lesson_id` = buổi đó, dùng chung `LeitnerScheduler`. Ô *Phạm vi* ở màn Kiểm tra có thêm "Theo buổi học".

**Tổng quan và menu**
- Menu trái thêm mục *Bài học* (icon `menu_book`).
- Tổng quan thêm thẻ **Lộ trình** (quyết định 3): "Đang học: Buổi 23 / 90", tên chủ đề của buổi đó, số từ cần ôn hôm nay của buổi đó, nút *Xem lại buổi học*. Chưa nhập buổi nào thì thẻ hiện "Nhập buổi học đầu tiên" và nút *Nhập bài học*.

## API

| Method & đường dẫn | Mô tả |
|---|---|
| `POST /imports/preview` | Body: `{ content: string, options }` (chuỗi JSON thô, để backend tự bỏ khung ` ``` `; `options` gồm danh mục cho từng chủ đề, cách xử lý từ trùng, bỏ ngoặc). Trả `session`, ngày học, `alreadyImportedAt?`, `topics[]` (mỗi từ có `status`, `messages[]`, giá trị đã chuẩn hóa), `grammar[]`, `tenses[]` và tổng số. Không ghi DB |
| `POST /imports` | Cùng body. Kiểm tra lại từ đầu rồi ghi; trả `importId`, `session`, số đếm. File lỗi cả file ⇒ `400 IMPORT_INVALID` |
| `GET /imports?page=&size=` | Lịch sử nhập, mới nhất trước |
| `DELETE /imports/{id}` | Hoàn tác; trả số mục đã xóa |
| `GET /lessons?status=` | Danh sách buổi + `counts` cho chip + `roadmap { current, next, done, total }` |
| `GET /lessons/{session}` | Chi tiết: buổi, `topics[]` (danh mục + từ), `grammar[]` (có `details`), `tenses[]`, `prevSession`, `nextSession` |
| `PUT /lessons/{session}/status` | `status` |
| `DELETE /lessons/{session}` | Xóa buổi, giữ từ và cấu trúc |
| `GET /lessons` (thẻ Tổng quan) | Thẻ *Lộ trình* ở Tổng quan dùng `roadmap` và `dueCount` của buổi đang học từ `GET /lessons`, không đổi `GET /dashboard` |

Mọi endpoint lọc theo `@CurrentUser`, repository kế thừa `UserOwnedRepository`, có test A/B (người dùng A dùng `importId`/`session` của B ⇒ 404).

## Tiêu chí hoàn thành

- Dán nguyên văn 4 file Mistral thử ngày 16/12/2026 (ở `backend/src/test/resources/import/`, dạng cũ `day` + `category` + `words`, bản cuối có khối ` ```json `) đều xem trước được như một chủ đề, kèm cảnh báo "Nên tách từ theo chủ đề"; ngày 1 lần đầu hiện cảnh báo ngoặc ở `introduce`, `meet`, `live`; bật *Bỏ phần trong ngoặc* thì gõ "giới thiệu", "gặp", "ở" được chấm đúng.
- File Buổi 20 dạng mới (2 chủ đề): tạo 2 danh mục "Máy tính & Internet", "Bưu điện & gửi hàng", 1 buổi, 2 cấu trúc; `details` lưu trong DB khớp từng ký tự với file (unit test so chuỗi).
- File có `"tenses": ["Present Simple"]` ⇒ Buổi 1 hiện thẻ liên kết tới thì Hiện tại đơn; `partOfSpeech: "n./v."` ⇒ `NOUN`.
- Nhập lại cùng file: mọi từ là *Trùng*, không tạo bản sao, không đổi `next_review_at`.
- Hoàn tác xóa đúng các từ do lần nhập tạo, không đụng từ thêm tay trong cùng danh mục.
- `/lessons/20` hiện đủ từ nhóm theo 2 chủ đề và 2 cấu trúc, phần ngữ pháp hiển thị giống màn Chi tiết ngữ pháp; *Ôn từ của buổi này* tạo phiên chỉ gồm từ của Buổi 20.
- Khối Lộ trình: đã nhập Buổi 1, 20, 23 với Buổi 23 *Đang học* ⇒ "Đang học: Buổi 23 / 90 · Tiếp theo: Buổi 24"; Buổi 2–19, 21–22 hiện thẻ "Chưa nhập".
- `ImportValidator` có unit test cho mọi dòng của bảng *Chuẩn hóa và cảnh báo*. Integration test A/B cho mọi endpoint mới.
- Các màn mới có trạng thái trống, đang tải, lỗi; dùng được bằng bàn phím; chạy axe không lỗi.
- **Không đổi**: logic chấm bài, lịch Leitner, streak; toàn bộ test hiện có vẫn xanh.

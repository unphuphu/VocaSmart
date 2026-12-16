# Spec: Nhập bài học từ JSON và Học theo ngày

Status: draft, chờ chủ dự án duyệt
Ngày: 16/12/2026

## Mục tiêu

Chủ dự án học tiếng Anh theo lộ trình 90 ngày trên Mistral (từ vựng + ngữ pháp mỗi ngày) và muốn:

1. **Nhập bài học**: mỗi ngày dán JSON do Mistral xuất vào Voca Smart, không phải gõ tay từng từ và từng cấu trúc.
2. **Học theo ngày**: xem lại một ngày đã nhập thành một bài học đầy đủ (từ mới + ngữ pháp của ngày đó), rồi ôn riêng từ của ngày đó.

Người dùng: người học dùng desktop ≥ 1280px. Nguồn dữ liệu chính là Mistral, nhưng định dạng không phụ thuộc Mistral (AI khác hoặc tự viết tay đều nhập được).

**Ngoài phạm vi:** xuất dữ liệu, nhập CSV/Excel, gọi AI từ Voca Smart để sinh bài, chia sẻ bài học giữa người dùng.

## Thay đổi tài liệu cần làm trước khi code

- PRD mục 9, câu Q9 ("Có nhập/xuất từ vựng bằng CSV? Không có ở v1"): đổi thành "Có nhập bài học bằng JSON (`vocasmart-import` v1), không có xuất và không có CSV", và thêm mục PRD 4.x *Nhập bài học* + *Học theo ngày*.
- `TECH_ARCHITECTURE.md`: bảng `lesson`, `import_batch`, cột mới (mục 4), endpoint (mục 5), domain `ImportValidator` (mục 7), route FE (mục 9.2), quyết định `Q60`.
- `API_DESCRIPTION.md`: các endpoint ở mục *API* bên dưới, cùng PR với code backend.

## Định dạng file `vocasmart-import` v1

Một file là **một ngày học**. Mistral thường bọc JSON trong khối ` ```json … ``` `: backend tự bỏ khung này và mọi chữ ngoài cặp `{ … }` ngoài cùng trước khi parse.

```json
{
  "format": "vocasmart-import",
  "version": 1,
  "source": "mistral",
  "day": 20,
  "category": { "name": "Ngày 20 - Máy tính & Internet", "description": "Máy tính & Internet" },
  "words": [
    { "term": "log in", "partOfSpeech": "PHRASAL_VERB", "meaning": "đăng nhập",
      "example": "Log in with your username.", "exampleMeaning": "Đăng nhập bằng tên đăng nhập." }
  ],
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
| `day` | có | Số nguyên 1–365 |
| `category.name` | có | 1–60 ký tự (như `category.name`) |
| `category.description` | không | ≤ 200 ký tự |
| `words[].term` | có | 1–80 ký tự |
| `words[].partOfSpeech` | không | `VERB`, `NOUN`, `ADJECTIVE`, `ADVERB`, `PHRASAL_VERB`, `PHRASE`, hoặc null. Chấp nhận chữ thường (`noun` ⇒ `NOUN`); giá trị lạ ⇒ null + cảnh báo |
| `words[].meaning` | có | 1–200 ký tự |
| `words[].example`, `exampleMeaning` | không | ≤ 300 ký tự |
| `grammar[].title` | có | 1–120 ký tự, mẫu "Tên tiếng Việt (English name)", tách bằng `GrammarTitleParser` |
| `grammar[].formula` | có | 1–200 ký tự |
| `grammar[].description`, `example` | có | Không giới hạn (V4) |
| `grammar[].details` | không | Không giới hạn; cú pháp dòng của V3 (`## - 1. \| > =`) |

Trường lạ được bỏ qua (để Mistral thêm trường cũng không hỏng). Mỗi file tối đa 300 từ và 30 cấu trúc; body tối đa 512 KB.

### Chuẩn hóa và cảnh báo (rút ra khi thử với Mistral ngày 16/12/2026)

Mỗi dòng có một trong 4 trạng thái: **Mới**, **Trùng** (bỏ qua hoặc cập nhật), **Cảnh báo** (vẫn nhập được), **Lỗi** (không nhập).

| Tình huống | Xử lý |
|---|---|
| Khối ` ```json ` hoặc chữ thừa quanh JSON | Tự bỏ, không báo |
| `meaning` lặp nghĩa (`"trực tuyến, trực tuyến"`) | Tự gộp, không báo |
| `meaning` có phần trong ngoặc (`"giới thiệu (bản thân ai đó)"`) | **Cảnh báo**: phần trong ngoặc làm `AnswerGrader` chấm sai khi gõ một phần. Tùy chọn *Bỏ phần trong ngoặc* (mặc định bật) |
| `partOfSpeech` lạ | Đặt null, **Cảnh báo** |
| Tiêu đề ngữ pháp không có tên tiếng Anh trong ngoặc cuối | **Cảnh báo** |
| `details` có nội dung nhưng không có dòng `> ` nào | **Cảnh báo** "Bài học chưa có câu ví dụ theo ký hiệu > / =" |
| Dòng `> ` không có dòng `= ` ngay sau | **Cảnh báo** |
| Trường bắt buộc rỗng hoặc quá dài | **Lỗi** dòng đó, các dòng khác vẫn nhập |
| Tiêu đề trùng một trong 12 thì hệ thống | **Trùng**, bỏ qua |
| Dòng `- ` chứa câu tiếng Anh (ví dụ "Sai: … → Đúng: …") | Không báo |

Toàn bộ phần kiểm tra và chuẩn hóa là hàm thuần `com.vocasmart.domain.importing.ImportValidator` (chỉ JDK, có unit test), service chỉ gọi nó rồi tra trùng trong DB.

## Mô hình dữ liệu

Migration `V9__lessons_and_import.sql`:

```sql
create table lesson (
    id          uuid         primary key default gen_random_uuid(),
    user_id     uuid         not null references app_user (id) on delete cascade,
    day_number  integer      not null check (day_number between 1 and 365),
    title       varchar(60)  not null,           -- lấy từ category.name
    category_id uuid,                            -- danh mục mặc định của ngày
    status      varchar(12)  not null default 'NOT_STARTED'
                check (status in ('NOT_STARTED', 'IN_PROGRESS', 'DONE')),
    created_at  timestamptz  not null default now(),
    updated_at  timestamptz  not null default now(),
    constraint lesson_user_day_uq unique (user_id, day_number),
    constraint lesson_id_user_uq unique (id, user_id),
    constraint lesson_category_fk foreign key (category_id, user_id)
        references category (id, user_id) on delete set null (category_id)
);

create table import_batch (
    id             uuid        primary key default gen_random_uuid(),
    user_id        uuid        not null references app_user (id) on delete cascade,
    lesson_id      uuid,
    source         varchar(30),
    content_hash   char(64)    not null,          -- SHA-256 của JSON đã chuẩn hóa
    words_created  integer     not null,
    words_updated  integer     not null,
    grammar_created integer    not null,
    skipped        integer     not null,
    created_at     timestamptz not null default now(),
    constraint import_batch_lesson_fk foreign key (lesson_id, user_id)
        references lesson (id, user_id) on delete set null (lesson_id)
);
create index import_batch_user_created_idx on import_batch (user_id, created_at desc);

alter table word          add column lesson_id uuid, add column import_batch_id uuid;
alter table grammar_topic add column lesson_id uuid, add column import_batch_id uuid;
-- FK (lesson_id) → lesson on delete set null; (import_batch_id) → import_batch on delete set null; index theo lesson_id
```

Quyết định:

- **Bài học gắn với từ qua `word.lesson_id`, không qua danh mục.** Người học có thể nhập từ của ngày 20 vào một danh mục có sẵn ("Công nghệ"), nhưng màn *Học theo ngày* vẫn phải hiện đủ. `lesson.category_id` chỉ là danh mục mặc định.
- **Một ngày một bài** (`unique (user_id, day_number)`). Nhập lại cùng ngày (ví dụ lần sau Mistral xuất đủ hơn) thì gộp vào bài cũ, không tạo bài thứ hai.
- **Từ và cấu trúc vẫn là dữ liệu bình thường**: sửa, xóa, ôn, tìm kiếm như từ thêm tay. Xóa bài học không xóa từ (chỉ đặt `lesson_id = null`); muốn xóa sạch thì dùng *Hoàn tác* lần nhập.
- `grammar_topic` từ file nhập luôn là `CUSTOM` của người dùng; `details` lưu nguyên văn để không mất nội dung lý thuyết.

## Hành vi

### A. Nhập bài học (`/import`)

1. **Nguồn**: ô *Dán nội dung JSON* (chính) và nút *Chọn file .json*. Nút *Kiểm tra* gửi xem trước.
2. **Xem trước** (không ghi DB): tóm tắt "Ngày 20 · 44 từ mới · 2 cấu trúc · 3 cảnh báo · 0 lỗi", rồi hai bảng Từ vựng và Ngữ pháp với nhãn trạng thái từng dòng và lý do. Tùy chọn:
   - *Danh mục*: tạo mới theo tên trong file (mặc định; nếu đã có danh mục cùng tên thì dùng luôn) hoặc chọn danh mục có sẵn.
   - *Từ đã có trong danh mục*: **Bỏ qua** (mặc định) hoặc **Cập nhật nghĩa và ví dụ** (không đổi lịch ôn, PRD 4.3).
   - *Bỏ phần trong ngoặc ở nghĩa* (mặc định bật).
   - File đã nhập trước đó (trùng `content_hash`): hiện "File này đã nhập lúc …", vẫn cho nhập lại.
3. **Nhập**: nút *Nhập N mục* bị tắt khi không có dòng hợp lệ. Ghi trong một transaction, rồi toast "Đã nhập 44 từ, 2 cấu trúc, bỏ qua 0" và chuyển tới `/lessons/20`.
4. **Lịch sử nhập** (cùng trang, bên dưới): mỗi lần nhập có ngày, nguồn, số đếm, nút *Hoàn tác*. Hoàn tác xóa các từ và cấu trúc **do lần nhập đó tạo**, trả lại nội dung cũ cho các từ bị cập nhật thì không (ghi rõ trong hộp thoại xác nhận); bài học không còn mục nào thì xóa bài.

### B. Học theo ngày (`/lessons`, `/lessons/:day`)

**Danh sách bài học (`/lessons`)**
- Lưới thẻ theo thứ tự ngày tăng dần: "Ngày 20", tiêu đề, "44 từ · 2 cấu trúc", thanh tiến độ % từ *Đã thuộc*, nhãn trạng thái bài (*Chưa học* / *Đang học* / *Đã học*).
- Chip lọc *Tất cả*, *Chưa học*, *Đang học*, *Đã học*. Nút *Nhập bài học* mở `/import`.
- Trạng thái trống: "Chưa có bài học nào. Dán JSON bài học đầu tiên để bắt đầu." kèm nút *Nhập bài học*.

**Chi tiết bài học (`/lessons/:day`)**
- Đầu trang: "Ngày 20 · Máy tính & Internet", số từ, số cấu trúc, ba nút trạng thái bài *Chưa học* / *Đang học* / *Đã học* (giống màn Chi tiết ngữ pháp), nút *Ngày trước* / *Ngày sau* (nhảy tới ngày đã nhập gần nhất).
- **Phần 1 – Từ mới**: danh sách đầy đủ (không phân trang) gồm nút loa, từ, từ loại, nghĩa, câu ví dụ + nghĩa, huy hiệu trạng thái từ (theo hộp Leitner như danh sách từ hiện có). Nút *Ôn từ của bài này* (Flashcard hoặc Gõ nghĩa) mở phiên ôn với phạm vi `LESSON`.
- **Phần 2 – Ngữ pháp**: mỗi cấu trúc hiện đầy đủ tiêu đề, công thức, mô tả, ví dụ và **toàn bộ bài học chi tiết**, dựng lại bằng `GrammarLesson` (cùng cách hiển thị màn Chi tiết ngữ pháp), kèm trạng thái học và link *Mở trang ngữ pháp*.
- Mục lục bên phải (sticky): *Từ mới*, từng cấu trúc ngữ pháp, để nhảy nhanh trong bài dài.
- Ngày chưa nhập ⇒ 404 "Chưa có bài học ngày N".

**Ôn theo bài**: thêm `LESSON` vào `ReviewScope` (`POST /review-sessions` nhận `lessonId`), chọn từ có `lesson_id` = bài đó, dùng chung `LeitnerScheduler`. Ô *Phạm vi* ở màn Kiểm tra có thêm "Theo bài học".

**Tổng quan và menu**: thêm mục menu trái *Bài học* (icon `menu_book`). Thẻ "Bài học gần nhất" ở Tổng quan để sau, không thuộc spec này.

## API

| Method & đường dẫn | Mô tả |
|---|---|
| `POST /imports/preview` | Body: `{ content: string, options }` (chuỗi JSON thô, để backend tự bỏ khung ` ``` `). Trả `day`, `alreadyImportedAt?`, `words[]`, `grammar[]` (mỗi dòng có `status`, `messages[]`, giá trị đã chuẩn hóa) và tổng số. Không ghi DB |
| `POST /imports` | Cùng body. Kiểm tra lại từ đầu rồi ghi; trả `importId`, `lessonDay`, số đếm. File lỗi cả file ⇒ `400 IMPORT_INVALID` |
| `GET /imports?page=&size=` | Lịch sử nhập, mới nhất trước |
| `DELETE /imports/{id}` | Hoàn tác; trả số mục đã xóa |
| `GET /lessons?status=` | Danh sách bài + `counts` cho chip |
| `GET /lessons/{day}` | Chi tiết: bài, `words[]`, `grammar[]` (có `details`), `prevDay`, `nextDay` |
| `PUT /lessons/{day}/status` | `status` |
| `DELETE /lessons/{day}` | Xóa bài, giữ từ và cấu trúc |

Mọi endpoint lọc theo `@CurrentUser`, repository kế thừa `UserOwnedRepository`, có test A/B (người dùng A dùng `importId`/`day` của B ⇒ 404).

## Tiêu chí hoàn thành

- Dán nguyên văn 4 file Mistral thử ngày 16/12/2026 (lưu ở `backend/src/test/resources/import/`: ngày 1 hai lần, ngày 20 hai lần, bản cuối có khối ` ```json `) đều xem trước được; ngày 1 lần đầu hiện cảnh báo ngoặc ở `introduce`, `meet`, `live`; bật *Bỏ phần trong ngoặc* thì gõ "giới thiệu", "gặp", "ở" được chấm đúng.
- Ngày 20: nhập được 44 từ, 2 cấu trúc; `details` lưu trong DB khớp từng ký tự với file (unit test so chuỗi).
- Nhập lại cùng file: mọi từ là *Trùng*, không tạo bản sao, không đổi `next_review_at`.
- Hoàn tác xóa đúng các từ do lần nhập tạo, không đụng từ thêm tay trong cùng danh mục.
- `/lessons/20` hiện đủ 44 từ và 2 cấu trúc, phần ngữ pháp hiển thị giống màn Chi tiết ngữ pháp; *Ôn từ của bài này* tạo phiên chỉ gồm từ của ngày 20.
- `ImportValidator` có unit test cho mọi dòng của bảng *Chuẩn hóa và cảnh báo*. Integration test A/B cho mọi endpoint mới.
- Hai màn mới có trạng thái trống, đang tải, lỗi; dùng được bằng bàn phím; chạy axe không lỗi.
- **Không đổi**: logic chấm bài, lịch Leitner, streak; toàn bộ test hiện có vẫn xanh.

## Câu hỏi mở

1. **Danh mục mặc định**: mỗi ngày một danh mục "Ngày NN - …" (90 danh mục sau 90 ngày) hay gom theo chủ đề? Spec mặc định theo file (mỗi ngày một danh mục), người dùng đổi được ở bước xem trước.
2. **12 thì trong lộ trình**: khi bài của ngày dạy một thì hệ thống (Mistral đang bỏ qua theo quy tắc), màn *Học theo ngày* có nên liên kết tới thì đó không? Cần thêm trường `tenses: ["PRESENT_SIMPLE"]` trong file (v1 bỏ qua trường lạ nên thêm sau không phá file cũ).
3. **Ngày học trong tương lai**: số ngày có cần khớp với lịch học thật (ngày bắt đầu lộ trình) để hiện "Hôm nay: Ngày 21" không? Spec này chưa làm.

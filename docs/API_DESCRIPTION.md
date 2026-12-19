# Mô tả API Voca Smart

Tài liệu này mô tả từng API backend: dùng để làm gì, màn hình nào gọi, dữ liệu gửi lên và trả về, và các lỗi có thể gặp. Kiến trúc tổng thể nằm ở `TECH_ARCHITECTURE.md` mục 5. Khi thêm hoặc sửa API, cập nhật tài liệu này trong cùng PR.

## Quy ước chung

- **Đường dẫn gốc:** `/api/v1`. Frontend gọi qua tên miền Vercel, Vercel chuyển tiếp sang Render (một origin duy nhất).
- **Định dạng:** JSON UTF-8. Thời điểm dạng ISO-8601 UTC (`2026-12-05T02:00:00Z`), ngày dạng `YYYY-MM-DD` theo múi giờ người dùng.
- **Xác thực:** cookie phiên `SESSION` (HttpOnly). Ngoài nhóm `auth` công khai, mọi API cần đăng nhập. Thiếu phiên thì trả `401 UNAUTHENTICATED`.
- **CSRF:** mọi request `POST`/`PUT`/`PATCH`/`DELETE` phải gửi header `X-XSRF-TOKEN` bằng giá trị cookie `XSRF-TOKEN`. Sai hoặc thiếu thì trả `403 CSRF_INVALID`. Cookie này được cấp qua `GET /auth/csrf` và đổi sau khi đăng nhập.
- **Cache:** mọi response có `Cache-Control: no-store`.
- **Dữ liệu người dùng:** chỉ đọc và sửa được dữ liệu của chính mình. Tài nguyên của người khác trả `404 NOT_FOUND` như không tồn tại. ID sai định dạng UUID trên đường dẫn cũng trả 404.

### Định dạng lỗi

Mọi lỗi trả theo RFC 9457 (`application/problem+json`):

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "code": "VALIDATION_ERROR",
  "errors": { "name": "NotBlank" }
}
```

- `code` là mã máy đọc. Frontend chọn câu tiếng Việt theo mã này (`frontend/src/lib/errors.ts`).
- `errors` chỉ có ở lỗi dữ liệu: khóa là tên trường hoặc tham số query, giá trị là loại ràng buộc bị vi phạm (`NotBlank`, `Size`, `Pattern`, `NotNull`, `Min`, `Max`, `TypeMismatch`, `IanaTimezone`). Riêng `Incorrect` nghĩa là mật khẩu nhập lại không đúng (mục 8).
- Một số lỗi có thêm trường riêng, ví dụ `limit` ở `LIMIT_EXCEEDED`.

| Mã | HTTP | Ý nghĩa |
| --- | --- | --- |
| `VALIDATION_ERROR` | 400 | Dữ liệu gửi lên sai hoặc thiếu, JSON hỏng, tham số query sai giá trị |
| `IMPORT_INVALID` | 400 | File nhập bài học lỗi cả file (mục 12.2), kèm `issues[]` |
| `UNAUTHENTICATED` | 401 | Chưa đăng nhập hoặc phiên đã hết hạn |
| `INVALID_CREDENTIALS` | 401 | Sai tên đăng nhập hoặc mật khẩu |
| `INVITE_CODE_INVALID` | 403 | Mã mời sai khi hệ thống yêu cầu mã mời |
| `CSRF_INVALID` | 403 | Thiếu hoặc sai token CSRF |
| `GRAMMAR_READONLY` | 403 | Sửa hoặc xóa một trong 12 thì của hệ thống |
| `NOT_FOUND` | 404 | Không tồn tại, thuộc người khác, hoặc tính năng v1.1 đang tắt |
| `USERNAME_TAKEN` | 409 | Tên đăng nhập đã có người dùng |
| `CATEGORY_NAME_DUPLICATED` | 409 | Đã có danh mục cùng tên (không phân biệt hoa thường) |
| `WORD_DUPLICATED` | 409 | Danh mục đã có từ này (không phân biệt hoa thường) |
| `LIMIT_EXCEEDED` | 422 | Vượt hạn mức số lượng, kèm `limit` |
| `TOO_MANY_ATTEMPTS` | 429 | Đăng nhập sai quá nhiều lần, kèm header `Retry-After` (giây) |
| `AI_QUOTA_EXCEEDED` | 429 | Người dùng hết lượt chat hoặc dịch trong ngày (mục 10, 11) |
| `AI_UNAVAILABLE` | 502 | AI lỗi hoặc trả dữ liệu không dùng được (mục 10, 11); lượt đã được hoàn |
| `AI_CAPACITY_EXHAUSTED` | 503 | Mọi nhà cung cấp AI free tạm hết lượt (mục 10, 11); lượt đã được hoàn |
| `AI_DISABLED` | 503 | Vượt trần chi phí AI trong ngày, hoặc không có cổng AI (mục 10, 11) |

---

## 1. Xác thực (`/auth`)

### 1.1. `GET /api/v1/auth/csrf`: lấy token CSRF

- **Mục đích:** cấp cookie `XSRF-TOKEN` trước request thay đổi dữ liệu đầu tiên. Đồng thời cho biết hệ thống có yêu cầu mã mời khi đăng ký hay không.
- **Màn hình:** Đăng nhập (`login.html`), Đăng ký (`register.html`). Frontend gọi khi mở ứng dụng và khi gặp `CSRF_INVALID` (rồi thử lại một lần).
- **Cần đăng nhập:** không.
- **Input:** không có.
- **Output `200`:** đặt cookie `XSRF-TOKEN` (không HttpOnly, `Path=/`), body:

```json
{ "inviteRequired": false }
```

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `inviteRequired` | boolean | `true` thì màn Đăng ký hiện ô Mã mời |

### 1.2. `POST /api/v1/auth/register`: đăng ký

- **Mục đích:** tạo tài khoản mới và đăng nhập luôn.
- **Màn hình:** Đăng ký (`register.html`). Thành công thì chuyển về Tổng quan.
- **Cần đăng nhập:** không. Cần CSRF.
- **Input:**

```json
{
  "displayName": "Nguyễn Văn An",
  "username": "an.nguyen",
  "password": "matkhau123",
  "inviteCode": "moi-ban-hoc"
}
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `displayName` | có | 1–60 ký tự sau khi cắt khoảng trắng |
| `username` | có | 3–30 ký tự `a-z 0-9 . _`. Server cắt khoảng trắng và đổi chữ thường |
| `password` | có | 8–128 ký tự |
| `inviteCode` | khi `inviteRequired` | tối đa 100 ký tự |

- **Output `201`:** đặt cookie `SESSION`, body giống `GET /auth/me` (mục 1.5).
- **Lỗi:** `400 VALIDATION_ERROR`, `403 INVITE_CODE_INVALID`, `409 USERNAME_TAKEN`, `403 CSRF_INVALID`.

### 1.3. `POST /api/v1/auth/login`: đăng nhập

- **Mục đích:** đăng nhập bằng tên đăng nhập và mật khẩu.
- **Màn hình:** Đăng nhập (`login.html`). Thành công thì chuyển về trang trong tham số `next` (chỉ đường dẫn nội bộ) hoặc Tổng quan.
- **Cần đăng nhập:** không. Cần CSRF.
- **Input:**

```json
{ "username": "an.nguyen", "password": "matkhau123" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `username` | có | tối đa 128 ký tự, không phân biệt hoa thường |
| `password` | có | tối đa 128 ký tự |

- **Output `200`:** đặt cookie `SESSION` mới (đổi ID phiên), body giống `GET /auth/me`.
- **Lỗi:**
  - `401 INVALID_CREDENTIALS`: sai tên hoặc mật khẩu. Không tiết lộ tên có tồn tại hay không.
  - `429 TOO_MANY_ATTEMPTS`: sai 5 lần trong 15 phút (tính theo tên đăng nhập, sau lần đăng nhập đúng gần nhất). Header `Retry-After` là số giây phải chờ. Frontend hiện "Vui lòng thử lại sau N phút".
  - `400 VALIDATION_ERROR`, `403 CSRF_INVALID`.

### 1.4. `POST /api/v1/auth/logout`: đăng xuất

- **Mục đích:** hủy phiên hiện tại.
- **Màn hình:** nút Đăng xuất ở thanh bên (Sidebar) của mọi màn sau đăng nhập. Frontend xóa toàn bộ cache truy vấn rồi về màn Đăng nhập.
- **Cần đăng nhập:** không bắt buộc (gọi khi đã hết phiên vẫn thành công). Cần CSRF.
- **Input:** không có body.
- **Output `204`:** không có body, phiên bị hủy.
- **Lỗi:** `403 CSRF_INVALID`.

### 1.5. `GET /api/v1/auth/me`: thông tin người dùng hiện tại

- **Mục đích:** kiểm tra còn đăng nhập không, lấy tên hiển thị, mục tiêu ngày, múi giờ, giao diện, streak, cờ tính năng.
- **Màn hình:** mọi màn sau đăng nhập. Dùng cho Sidebar (tên, chữ viết tắt), `StreakBadge` trên Topbar, lời chào ở Tổng quan, ẩn hoặc hiện mục v1.1 theo `features`, chọn sáng/tối theo `theme`.
- **Cần đăng nhập:** có.
- **Input:** không có.
- **Output `200`:**

```json
{
  "displayName": "Nguyễn Văn An",
  "initials": "NA",
  "dailyGoal": 25,
  "timezone": "Asia/Ho_Chi_Minh",
  "theme": "SYSTEM",
  "streak": 3,
  "today": "2026-12-05",
  "features": { "translation": false, "chat": false, "shadowing": false },
  "inviteRequired": false
}
```

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `displayName` | string | Tên hiển thị |
| `initials` | string | Tối đa 2 chữ cái cho ảnh đại diện |
| `dailyGoal` | number | Số từ mục tiêu mỗi ngày |
| `timezone` | string | Múi giờ IANA, mặc định `Asia/Ho_Chi_Minh`, đổi ở Cài đặt (mục 8.1) |
| `theme` | `LIGHT` \| `DARK` \| `SYSTEM` | Giao diện đã chọn |
| `streak` | number | Số ngày học liên tiếp tính đến `today`, hoặc đến hôm qua nếu hôm nay chưa học; 0 nếu cả hôm nay và hôm qua đều chưa học (kiến trúc mục 7.3). Ngày học là ngày có thêm hoặc ôn ít nhất một từ, hoặc nộp một lượt luyện Shadowing (Q54). Tính từ tối đa 400 ngày học gần nhất |
| `today` | date | "Hôm nay" theo múi giờ người dùng (`timezone`), không theo giờ server |
| `features` | object | Cờ bật/tắt tính năng v1.1 |
| `inviteRequired` | boolean | Như ở `GET /auth/csrf` |

- **Lỗi:** `401 UNAUTHENTICATED`. Frontend chuyển về Đăng nhập kèm `next`.
- **Ghi chú:** frontend làm mới query `me` sau khi thêm từ và sau khi trả lời câu ôn để streak cập nhật.

---

## 2. Danh mục (`/categories`)

Các số liệu đều tính ở backend theo dữ liệu thật (kiến trúc mục 4.5). "Hôm nay" theo múi giờ người dùng.

- **Cần ôn hôm nay** (`dueCount`): số từ có `next_review_at` trước đầu ngày mai.
- **Đã thuộc** của một từ: hộp Leitner ≥ 3. `masteredPercent = floor(masteredCount × 100 / wordCount)`, bằng 0 khi chưa có từ.
- **Danh mục đã thuộc** (`mastered`): có ít nhất 1 từ và mọi từ đều đã thuộc.
- **Đã hoàn thành hôm nay** (`completedToday`): hôm nay đã ôn ít nhất 1 từ và không còn từ nào cần ôn.

Mỗi danh mục có các trường sau (gọi là `CategorySummary`):

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | uuid | Mã danh mục |
| `name` | string | Tên, 1–60 ký tự |
| `description` | string \| null | Mô tả, tối đa 200 ký tự |
| `wordCount` | number | Tổng số từ |
| `dueCount` | number | Số từ cần ôn hôm nay |
| `masteredCount` | number | Số từ đã thuộc |
| `masteredPercent` | number | 0–100, làm tròn xuống |
| `mastered` | boolean | Danh mục đã thuộc |
| `completedToday` | boolean | Đã hoàn thành hôm nay |

### 2.1. `GET /api/v1/categories`: danh sách danh mục

- **Mục đích:** hiện danh sách danh mục với tiến độ, và số đếm cho 3 chip lọc.
- **Màn hình:** Quản lý danh mục (`categories.html`, đường dẫn `/categories`), cột trái. Chip "Tất cả / Cần ôn hôm nay / Đã thuộc".
- **Cần đăng nhập:** có.
- **Input (query):**

| Tham số | Bắt buộc | Giá trị |
| --- | --- | --- |
| `filter` | không | `ALL` (mặc định), `DUE_TODAY` (có `dueCount > 0`), `MASTERED` (`mastered = true`) |

- **Output `200`:** `items` sắp mới tạo trước. `counts` luôn đếm trên toàn bộ danh mục, không phụ thuộc `filter`.

```json
{
  "items": [
    {
      "id": "6f1c…",
      "name": "Du lịch",
      "description": "Từ vựng khi đi du lịch",
      "wordCount": 3,
      "dueCount": 1,
      "masteredCount": 1,
      "masteredPercent": 33,
      "mastered": false,
      "completedToday": false
    }
  ],
  "counts": { "all": 3, "dueToday": 1, "mastered": 1 }
}
```

| Trường | Mô tả |
| --- | --- |
| `counts.all` | Tổng số danh mục |
| `counts.dueToday` | Số danh mục có từ cần ôn hôm nay |
| `counts.mastered` | Số danh mục đã thuộc |

- **Lỗi:** `400 VALIDATION_ERROR` khi `filter` sai giá trị (`errors.filter = "TypeMismatch"`), `401 UNAUTHENTICATED`.

### 2.2. `GET /api/v1/categories/options`: danh mục cho ô chọn

- **Mục đích:** danh sách gọn để chọn danh mục.
- **Màn hình:** Thêm từ (`word-create.html`, ô "Danh mục"), Ôn theo danh mục (`review-by-category.html`).
- **Cần đăng nhập:** có.
- **Input:** không có.
- **Output `200`:** sắp theo tên, không phân biệt hoa thường.

```json
[
  { "id": "6f1c…", "name": "Du lịch", "wordCount": 3, "dueCount": 1 }
]
```

- **Lỗi:** `401 UNAUTHENTICATED`.

### 2.3. `POST /api/v1/categories`: tạo danh mục

- **Mục đích:** tạo danh mục mới.
- **Màn hình:** Quản lý danh mục, hộp thoại Tạo danh mục (nút *Tạo danh mục mới* hoặc đường dẫn `/categories/new`).
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:**

```json
{ "name": "Du lịch", "description": "Từ vựng khi đi du lịch" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `name` | có | 1–60 ký tự sau khi cắt khoảng trắng. Không trùng tên danh mục khác của mình (không phân biệt hoa thường) |
| `description` | không | tối đa 200 ký tự. Chuỗi rỗng hoặc toàn khoảng trắng được lưu là `null` |

- **Output `201`:** `CategorySummary` của danh mục vừa tạo (mọi số đếm bằng 0).
- **Lỗi:**
  - `400 VALIDATION_ERROR` (`errors.name`: `NotBlank`/`Size`; `errors.description`: `Size`).
  - `409 CATEGORY_NAME_DUPLICATED`.
  - `422 LIMIT_EXCEEDED` khi đã có 100 danh mục, body có `"limit": 100`. Kiểm tra trong cùng giao dịch có khóa, nên hai request song song cũng không vượt.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 2.4. `GET /api/v1/categories/{id}`: chi tiết danh mục

- **Mục đích:** lấy thông tin và tiến độ của một danh mục. Frontend cũng dùng `wordCount` để hiện số từ sẽ bị xóa trong hộp thoại xác nhận xóa.
- **Màn hình:** Quản lý danh mục (`categories.html`, đường dẫn `/categories/:id`), cột phải; form sửa danh mục.
- **Cần đăng nhập:** có.
- **Input:** `id` (uuid) trên đường dẫn.
- **Output `200`:** `CategorySummary`.
- **Lỗi:** `404 NOT_FOUND` (không tồn tại, của người khác, hoặc `id` không phải UUID), `401 UNAUTHENTICATED`.

### 2.5. `PUT /api/v1/categories/{id}`: sửa danh mục

- **Mục đích:** đổi tên và mô tả.
- **Màn hình:** Quản lý danh mục, nút Sửa (cùng hộp thoại với Tạo danh mục).
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `id` trên đường dẫn, body giống `POST /categories`. Gửi đủ cả hai trường; bỏ `description` nghĩa là xóa mô tả. Đổi hoa thường tên của chính danh mục đó vẫn hợp lệ.
- **Output `200`:** `CategorySummary` sau khi sửa.
- **Lỗi:** `400 VALIDATION_ERROR`, `404 NOT_FOUND`, `409 CATEGORY_NAME_DUPLICATED`, `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 2.6. `DELETE /api/v1/categories/{id}`: xóa danh mục

- **Mục đích:** xóa danh mục và **toàn bộ từ bên trong** (PRD 4.3, Q17). Không hoàn tác được, nên frontend phải hỏi xác nhận trước, kèm số từ sẽ bị xóa.
- **Màn hình:** Quản lý danh mục, nút Xóa và hộp thoại xác nhận.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `id` trên đường dẫn.
- **Output `200`:**

```json
{ "deletedWords": 12 }
```

- **Lỗi:** `404 NOT_FOUND`, `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

---

## 3. Từ vựng (`/words`)

"Hôm nay" theo múi giờ người dùng. Từ mới vào hộp Leitner 0 và đến hạn ngay (ôn được trong hôm nay). Sửa từ không đổi lịch ôn.

Mỗi từ có các trường sau (gọi là `WordResponse`):

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | uuid | Mã từ |
| `categoryId` | uuid | Danh mục chứa từ |
| `categoryName` | string | Tên danh mục |
| `term` | string | Từ tiếng Anh, 1–80 ký tự |
| `partOfSpeech` | `VERB` \| `NOUN` \| `ADJECTIVE` \| `ADVERB` \| `PHRASAL_VERB` \| `PHRASE` \| null | Từ loại |
| `meaning` | string | Nghĩa tiếng Việt, 1–200 ký tự |
| `example` | string \| null | Câu ví dụ, tối đa 300 ký tự |
| `exampleMeaning` | string \| null | Nghĩa câu ví dụ, tối đa 300 ký tự |
| `box` | number | Hộp Leitner 0–5 |
| `mastered` | boolean | Hộp ≥ 3: huy hiệu "Đã thuộc"; ngược lại "Cần ôn" |
| `dueToday` | boolean | Đến hạn ôn trong hôm nay |
| `nextReviewAt` | thời điểm | Lần ôn kế tiếp |
| `lastReviewedAt` | thời điểm \| null | Lần ôn gần nhất |
| `createdAt` | thời điểm | Lúc thêm |

Body thêm / sửa từ (gọi là `WordRequest`):

```json
{
  "categoryId": "6f1c…",
  "term": "airport",
  "partOfSpeech": "NOUN",
  "meaning": "sân bay",
  "example": "Meet me at the airport.",
  "exampleMeaning": "Gặp tôi ở sân bay nhé."
}
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `categoryId` | có | Danh mục của chính mình. Của người khác hoặc không tồn tại ⇒ 404 |
| `term` | có | 1–80 ký tự sau khi cắt khoảng trắng. Không trùng từ khác trong cùng danh mục (không phân biệt hoa thường); khác danh mục thì được |
| `partOfSpeech` | không | Một trong các giá trị ở bảng trên |
| `meaning` | có | 1–200 ký tự sau khi cắt khoảng trắng |
| `example` | không | Tối đa 300 ký tự. Rỗng ⇒ `null` |
| `exampleMeaning` | không | Tối đa 300 ký tự. Rỗng ⇒ `null` |

### 3.1. `GET /api/v1/categories/{categoryId}/words`: từ trong danh mục

- **Mục đích:** danh sách từ của một danh mục, có phân trang và ô lọc.
- **Màn hình:** Quản lý danh mục (`categories.html`), cột phải: danh sách từ, ô tìm ở Topbar khi đang ở trang danh mục, phân trang "Hiển thị 1–10 trên N từ".
- **Cần đăng nhập:** có.
- **Input:** `categoryId` trên đường dẫn và query:

| Tham số | Bắt buộc | Giá trị |
| --- | --- | --- |
| `page` | không | Số trang, đếm từ 0. Mặc định 0 |
| `size` | không | 1–50, mặc định 10 |
| `q` | không | Tối đa 50 ký tự. Khớp một phần từ hoặc nghĩa, không phân biệt hoa thường và dấu (`ca phe` khớp "Cà phê") |

- **Output `200`:** sắp mới thêm trước.

```json
{
  "items": [ { "id": "…", "term": "airport", "meaning": "sân bay", "box": 0, "mastered": false, "dueToday": true, "…": "…" } ],
  "page": 0,
  "size": 10,
  "totalItems": 12,
  "totalPages": 2
}
```

- **Lỗi:** `404 NOT_FOUND` (danh mục không tồn tại hoặc của người khác), `400 VALIDATION_ERROR` (`errors.size = "Max"`, `errors.page = "Min"`, `errors.q = "Size"`), `401 UNAUTHENTICATED`.

### 3.2. `GET /api/v1/words/recent`: từ vừa thêm

- **Mục đích:** khối "Vừa thêm gần đây".
- **Màn hình:** Thêm từ mới (`word-create.html`, cột phải), Tổng quan.
- **Cần đăng nhập:** có.
- **Input (query):** `limit` 1–20, mặc định 5.
- **Output `200`:** mảng `WordResponse`, mới nhất trước, thuộc mọi danh mục của mình.
- **Lỗi:** `400 VALIDATION_ERROR`, `401 UNAUTHENTICATED`.

### 3.3. `POST /api/v1/words`: thêm từ

- **Mục đích:** thêm từ vào danh mục. Đồng thời ghi ngày học hôm nay (`study_day.words_added + 1`) trong cùng giao dịch, để tính chuỗi ngày học.
- **Màn hình:** Thêm từ mới (`word-create.html`, đường dẫn `/words/new?categoryId=`, mở từ nút *Thêm từ mới* ở Topbar), hộp thoại *Lưu vào danh mục* ở màn Dịch.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `WordRequest`.
- **Output `201`:** `WordResponse` (`box = 0`, `dueToday = true`).
- **Lỗi:**
  - `400 VALIDATION_ERROR` (theo trường; `partOfSpeech` sai giá trị thì không có `errors`).
  - `404 NOT_FOUND`: danh mục không tồn tại hoặc của người khác.
  - `409 WORD_DUPLICATED`.
  - `422 LIMIT_EXCEEDED` khi đã có 5.000 từ, body có `"limit": 5000`.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 3.4. `GET /api/v1/words/{id}`: chi tiết từ

- **Mục đích:** lấy một từ để điền form sửa.
- **Màn hình:** form sửa từ (nút bút chì ở danh sách từ).
- **Cần đăng nhập:** có.
- **Output `200`:** `WordResponse`.
- **Lỗi:** `404 NOT_FOUND`, `401 UNAUTHENTICATED`.

### 3.5. `PUT /api/v1/words/{id}`: sửa từ

- **Mục đích:** sửa nội dung từ, có thể chuyển sang danh mục khác của mình. Không đổi hộp và lịch ôn.
- **Màn hình:** form sửa từ.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `WordRequest` (gửi đủ trường; bỏ trường không bắt buộc nghĩa là xóa giá trị đó).
- **Output `200`:** `WordResponse` sau khi sửa.
- **Lỗi:** `400 VALIDATION_ERROR`, `404 NOT_FOUND` (từ hoặc danh mục đích không phải của mình), `409 WORD_DUPLICATED`, `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 3.6. `DELETE /api/v1/words/{id}`: xóa từ

- **Mục đích:** xóa một từ. Không hoàn tác được; frontend hỏi xác nhận trước.
- **Màn hình:** form sửa từ, danh sách từ.
- **Cần đăng nhập:** có. Cần CSRF.
- **Output `204`:** không có body.
- **Lỗi:** `404 NOT_FOUND`, `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

## 4. Ôn tập (`/review-sessions`)

Màn hình: Kiểm tra (`review-daily.html`, `review-by-category.html`, `review-answer-correct.html`, `review-answer-wrong.html`), Flashcard (`review-flashcard.html`) và Tổng hợp kết quả (`review-summary.html`).

Một phiên chứa tối đa 50 từ. Danh sách từ được chốt (lưu vào `review_session_item`) ngay lúc tạo, nên tải lại trang không mất tiến độ. Mỗi người chỉ có một phiên đang làm (`IN_PROGRESS`); tạo phiên mới thì phiên đang làm cũ chuyển sang `ABANDONED`. "Hôm nay" theo múi giờ người dùng: một từ "đến hạn hôm nay" khi `nextReviewAt` trước 00:00 ngày mai.

**Chế độ và phạm vi** (kiến trúc mục 7.7):

| `mode` | `scope` hợp lệ | `categoryId` | Tập từ | Thứ tự |
| --- | --- | --- | --- | --- |
| `FLASHCARD` | `DUE_TODAY` | tùy chọn | Đến hạn hôm nay | Hạn ôn sớm nhất trước |
| `DAILY` | `LEARNED_TODAY` | không | Thêm hoặc ôn trong hôm nay | Ngẫu nhiên |
| `DAILY` | `DUE_TODAY` | tùy chọn | Đến hạn hôm nay | Ngẫu nhiên |
| `WEEKLY` | `ALL` | không | Thêm hoặc trả lời sai trong 7 ngày gần nhất (hôm nay và 6 ngày trước) | Ngẫu nhiên |
| `RANDOM` | `ALL` | không | Toàn bộ kho, lấy 10 từ | Ngẫu nhiên |
| `CATEGORY` | `CATEGORY` | bắt buộc | Mọi từ của danh mục | Ngẫu nhiên |

Trạng thái một phiên (gọi là `ReviewSessionView`):

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | uuid \| null | Mã phiên. `null` khi phạm vi rỗng (không tạo phiên) |
| `mode`, `scope` | string | Như bảng trên |
| `categoryId`, `categoryName` | uuid, string \| null | Danh mục đã chọn, nếu có |
| `lessonId`, `lessonSession` | uuid, int \| null | Buổi học của phạm vi `LESSON` (Phase 9), null với phạm vi khác hoặc khi buổi đã bị xóa |
| `status` | `IN_PROGRESS` \| `COMPLETED` \| `ABANDONED` \| null | `null` khi phạm vi rỗng |
| `total` | number | Số từ trong phiên (N) |
| `answered` | number | Số từ đã trả lời |
| `position` | number | Số thứ tự của từ hiện tại, đếm từ 1 (k trong "k / N") |
| `current` | object \| null | Từ đang hỏi; `null` khi đã trả lời hết |
| `current.itemId` | uuid | Gửi kèm khi trả lời |
| `current.term`, `current.partOfSpeech`, `current.categoryName` | string | Mặt trước thẻ |
| `current.example` | string \| null | Câu ví dụ, dùng cho nút *Gợi ý* |
| `current.meaning`, `current.exampleMeaning` | string | **Chỉ có ở `FLASHCARD`** (mặt sau thẻ). Chế độ gõ nghĩa không trả nghĩa trước khi trả lời |
| `upcoming` | string[] | Tối đa 3 từ tiếp theo chưa trả lời (hàng "Từ tiếp theo") |
| `items` | array | Mọi từ trong phiên theo thứ tự: `itemId`, `position` (từ 0), `term`, `answered`, `correct` (null khi chưa trả lời). Không có nghĩa |
| `stats` | object | `answered`, `correct`, `percentCorrect` (đúng / đã trả lời, làm tròn xuống), `mastered`, `needsReview`, `notRemembered` (đếm theo hộp sau khi chấm: 3–5, 1–2, 0) |

### 4.1. `GET /api/v1/review-sessions/scopes?mode=`: lựa chọn phạm vi

- **Mục đích:** điền ô "Phạm vi" kèm số từ của mỗi lựa chọn, để biết trước phạm vi nào rỗng.
- **Màn hình:** Kiểm tra và Flashcard, phần chọn chế độ / phạm vi.
- **Cần đăng nhập:** có.
- **Input:** query `mode` (bắt buộc, một trong các chế độ ở bảng trên).
- **Output `200`:** mảng lựa chọn. `count` là số từ phiên sẽ có (đã áp trần 50, hoặc 10 với `RANDOM`). `categoryId` null nghĩa là mọi danh mục.
  - `FLASHCARD`: `DUE_TODAY` mọi danh mục, rồi `DUE_TODAY` từng danh mục.
  - `DAILY`: `LEARNED_TODAY`, rồi các lựa chọn `DUE_TODAY` như trên.
  - `WEEKLY`, `RANDOM`: một lựa chọn `ALL`.
  - `CATEGORY`: mỗi danh mục một lựa chọn, `count` là số từ của danh mục.
  - Danh mục sắp theo thứ tự ở màn Quản lý danh mục (mới tạo trước).

```json
[
  { "scope": "DUE_TODAY", "categoryId": null, "categoryName": null, "count": 12 },
  { "scope": "DUE_TODAY", "categoryId": "6f1c…", "categoryName": "Du lịch", "count": 5 }
]
```

- **Lỗi:** `400 VALIDATION_ERROR` (thiếu hoặc sai `mode`), `401 UNAUTHENTICATED`.

### 4.2. `POST /api/v1/review-sessions`: tạo phiên

- **Mục đích:** bắt đầu một phiên ôn theo chế độ và phạm vi đã chọn.
- **Màn hình:** Kiểm tra / Flashcard, nút bắt đầu; nút *Bắt đầu lượt mới* ở Tổng hợp.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:**

```json
{ "mode": "FLASHCARD", "scope": "DUE_TODAY", "categoryId": null }
```

- **Phạm vi `LESSON` (Phase 9, PRD 4.12):** `{ "mode": "FLASHCARD" | "DAILY", "scope": "LESSON", "lessonId": "<id buổi>" }` ⇒ mọi từ của buổi (tối đa 50); Flashcard theo `next_review_at` tăng dần, Gõ nghĩa ngẫu nhiên. Không kèm `categoryId`. Ô *Phạm vi* không liệt kê buổi học: màn Học theo buổi gửi `lessonId` trực tiếp.

- **Output `200`:** `ReviewSessionView` của phiên mới, đứng ở từ đầu tiên.
  - **Phạm vi rỗng:** vẫn trả `200` với `id: null`, `status: null`, `total: 0`, `items: []`, `current: null`. Không tạo phiên và không bỏ dở phiên đang làm. Frontend hiện "Thêm từ mới" / "Chọn phạm vi khác".
- **Lỗi:**
  - `400 VALIDATION_ERROR`: thiếu `mode` hoặc `scope` (`errors.mode = "NotNull"`); tổ hợp sai (`errors.scope = "InvalidForMode"`); `CATEGORY` thiếu `categoryId` (`errors.categoryId = "NotNull"`); `LESSON` thiếu `lessonId` (`errors.lessonId = "NotNull"`).
  - `404 NOT_FOUND`: `categoryId` hoặc `lessonId` không tồn tại hoặc của người khác.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 4.3. `GET /api/v1/review-sessions/active`: phiên đang làm

- **Mục đích:** tiếp tục phiên dở khi mở lại màn Kiểm tra / Flashcard.
- **Màn hình:** Kiểm tra, Flashcard.
- **Cần đăng nhập:** có.
- **Output:** `200` với `ReviewSessionView`, hoặc `204` (không body) khi không có phiên đang làm.
- **Lỗi:** `401 UNAUTHENTICATED`.

### 4.4. `GET /api/v1/review-sessions/{id}`: trạng thái phiên

- **Mục đích:** từ hiện tại, "k / N", thống kê và 3 từ tiếp theo của một phiên (kể cả phiên đã xong hoặc đã bỏ dở).
- **Màn hình:** Kiểm tra, Flashcard (tải lại trang).
- **Cần đăng nhập:** có.
- **Output `200`:** `ReviewSessionView`.
- **Lỗi:** `404 NOT_FOUND` (không tồn tại hoặc của người khác), `401 UNAUTHENTICATED`.

### 4.5. `POST /api/v1/review-sessions/{id}/answers`: trả lời từ hiện tại

- **Mục đích:** chấm từ đang hỏi, cập nhật hộp Leitner và lịch ôn, ghi tiến độ ngày, rồi trả về từ tiếp theo.
- **Màn hình:** Kiểm tra (nút *Kiểm tra*, phản hồi "Chính xác" / "Sai rồi! Nghĩa của từ là: ..."), Flashcard (3 nút *Chưa nhớ*, *Cần ôn thêm*, *Đã thuộc*).
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:**

```json
{ "itemId": "…", "answerText": "sân bay" }
```

```json
{ "itemId": "…", "flashcardRating": "MASTERED" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `itemId` | có | Phải là `current.itemId` của phiên |
| `answerText` | chế độ gõ nghĩa | Tối đa 500 ký tự. Rỗng hoặc thiếu ⇒ sai |
| `flashcardRating` | `FLASHCARD` | `NOT_REMEMBERED` \| `NEED_REVIEW` \| `MASTERED`. Chế độ gõ nghĩa không được gửi |

- **Xử lý:**
  - Chấm gõ nghĩa theo quy tắc PRD 4.4 (bỏ dấu, chứa trọn nghĩa, ngoại lệ phủ định).
  - Flashcard: chỉ `MASTERED` tính là đúng.
  - Hộp mới theo kiến trúc mục 7.2. Từ chưa đến hạn mà trả lời đúng hoặc "Cần ôn thêm" thì giữ hộp và lịch; trả lời sai hoặc "Chưa nhớ" luôn về hộp 0, đến hạn ngay hôm nay.
  - Lần ôn gần nhất của từ luôn cập nhật.
  - Tiến độ ngày (`words_reviewed`) chỉ tăng nếu từ chưa được ôn trong hôm nay.
  - Trả lời từ cuối cùng thì phiên chuyển sang `COMPLETED`.
- **Output `200`:**

```json
{
  "correct": false,
  "meaning": "sân bay, phi trường",
  "example": "The airport is busy.",
  "exampleMeaning": "Sân bay đông đúc.",
  "boxBefore": 3,
  "boxAfter": 0,
  "wordStatus": "NOT_REMEMBERED",
  "session": { "…": "ReviewSessionView sau câu này" }
}
```

`wordStatus` theo hộp sau khi chấm: `NOT_REMEMBERED` (0), `NEEDS_REVIEW` (1–2), `MASTERED` (3–5).

- **Lỗi:**
  - `400 VALIDATION_ERROR`: thiếu `itemId` (`errors.itemId = "NotNull"`); Flashcard thiếu `flashcardRating` (`errors.flashcardRating = "NotNull"`); gõ nghĩa mà gửi `flashcardRating` (`errors.flashcardRating = "Null"`); `flashcardRating` sai giá trị.
  - `404 NOT_FOUND`: phiên hoặc item không tồn tại, của người khác, hoặc item không thuộc phiên này.
  - `409 ITEM_ALREADY_ANSWERED`: item đã trả lời, không phải item hiện tại, hoặc phiên không còn `IN_PROGRESS`.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 4.6. `GET /api/v1/review-sessions/{id}/summary`: tổng hợp kết quả

- **Mục đích:** bảng tổng hợp sau phiên: từ, nghĩa, nghĩa đã điền, đúng / sai, phần trăm đúng.
- **Màn hình:** Tổng hợp kết quả (`review-summary.html`).
- **Cần đăng nhập:** có.
- **Output `200`:**

```json
{
  "id": "…", "mode": "DAILY", "scope": "DUE_TODAY", "categoryId": null, "categoryName": null,
  "status": "COMPLETED", "total": 3, "wrongCount": 2,
  "stats": { "answered": 3, "correct": 1, "percentCorrect": 33, "mastered": 0, "needsReview": 2, "notRemembered": 1 },
  "rows": [
    { "itemId": "…", "position": 0, "term": "airport", "meaning": "sân bay", "answered": true,
      "answerText": "sân bay", "flashcardRating": null, "correct": true, "wordStatus": "NEEDS_REVIEW" }
  ]
}
```

- Item chưa trả lời có `answered: false`, còn `meaning`, `answerText`, `correct` và `wordStatus` đều `null`, để không lộ nghĩa của từ chưa làm.
- `wrongCount` là N của nút *Ôn lại N từ sai*.
- **Lỗi:** `404 NOT_FOUND`, `401 UNAUTHENTICATED`.

### 4.7. `POST /api/v1/review-sessions/{id}/retry-wrong`: ôn lại từ sai

- **Mục đích:** mở phiên mới cùng chế độ, chỉ gồm các từ trả lời sai của phiên này, giữ thứ tự cũ.
- **Màn hình:** Tổng hợp kết quả, nút *Ôn lại N từ sai*.
- **Cần đăng nhập:** có. Cần CSRF. Không có body.
- **Output `200`:** `ReviewSessionView` của phiên mới. Phiên đang làm khác (nếu có) chuyển sang `ABANDONED`. Không có từ sai ⇒ `id: null`, `items: []`, không tạo phiên.
- **Lỗi:** `404 NOT_FOUND`, `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

---

## 5. Ngữ pháp (`/grammar`)

Gồm **12 thì hệ thống** (`kind = TENSE`, mọi người đều thấy, chỉ xem) và **cấu trúc cá nhân** (`kind = CUSTOM`, mỗi người chỉ thấy của mình, tối đa 200). **Trạng thái học** riêng từng người, áp dụng cho cả thì và cấu trúc: `NOT_STARTED` (Chưa học), `REVIEWING` (Đang ôn), `LEARNED` (Đã học). Chưa từng đặt trạng thái thì là `NOT_STARTED`.

Mỗi mục có các trường sau (gọi là `GrammarTopicResponse`):

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | uuid | Mã thì/cấu trúc. 12 thì có id cố định `00000000-0000-4000-a000-0000000000NN` (NN = 01–12 theo thứ tự hiển thị) |
| `kind` | `TENSE` \| `CUSTOM` | Thì hệ thống hay cấu trúc cá nhân. Chỉ `CUSTOM` có nút *Sửa* / *Xóa* |
| `title` | string | Tiêu đề đầy đủ. Cấu trúc cá nhân: đúng chuỗi người dùng đã nhập (điền sẵn ở màn Sửa). Thì: `"titleVi (titleEn)"` |
| `titleVi` | string | Tên tiếng Việt |
| `titleEn` | string \| null | Tên tiếng Anh: phần trong cặp ngoặc cuối của tiêu đề (`GrammarTitleParser`, kiến trúc mục 7.4). Không có ngoặc ⇒ `null` |
| `formula` | string | Công thức (hiển thị font mono) |
| `description` | string | Mô tả |
| `example` | string | Ví dụ nguyên văn (có thể nhiều dòng) |
| `exampleEn` | string | Dòng đầu của ví dụ (câu tiếng Anh) |
| `exampleVi` | string \| null | Nghĩa tiếng Việt trong ngoặc đơn ở dòng sau (`GrammarExampleParser`). Không tách được ⇒ `null` |
| `details` | string \| null | Bài học chi tiết, văn bản thuần theo ký hiệu đầu dòng (kiến trúc mục 7.4), không giới hạn độ dài. 12 thì đều có; cấu trúc cá nhân có khi người dùng soạn (Q48). Chỉ `GET /grammar/{id}` và kết quả thêm/sửa trả nội dung; danh sách luôn `null` |
| `status` | `NOT_STARTED` \| `REVIEWING` \| `LEARNED` | Trạng thái học của người gọi |

### 5.1. `GET /api/v1/grammar?kind=`: danh sách một tab

- **Mục đích:** thẻ của tab đang mở kèm trạng thái học, và số mục của cả hai tab ("Các thì tiếng Anh (12)", "Các cấu trúc ngữ pháp (N)"). Lọc theo ô tìm kiếm làm ở frontend (kiến trúc mục 5.6), không gọi lại API.
- **Màn hình:** Danh sách ngữ pháp (`grammar-list.html`, đường dẫn `/grammar?tab=tenses|structures`).
- **Cần đăng nhập:** có.
- **Input (query):**

| Tham số | Bắt buộc | Giá trị |
| --- | --- | --- |
| `kind` | không | `TENSE` (mặc định): 12 thì theo thứ tự cố định. `CUSTOM`: cấu trúc của mình, mới tạo trước |

- **Output `200`:** `counts` luôn đếm cả hai tab, không phụ thuộc `kind`.

```json
{
  "items": [
    {
      "id": "00000000-0000-4000-a000-000000000001", "kind": "TENSE",
      "title": "Hiện tại đơn (Present Simple)", "titleVi": "Hiện tại đơn", "titleEn": "Present Simple",
      "formula": "S + V(s/es) + O", "description": "Diễn tả thói quen…",
      "example": "She reviews new words every morning.\n(Cô ấy ôn từ mới mỗi buổi sáng.)",
      "exampleEn": "She reviews new words every morning.", "exampleVi": "Cô ấy ôn từ mới mỗi buổi sáng.",
      "status": "NOT_STARTED"
    }
  ],
  "counts": { "tenses": 12, "structures": 0 }
}
```

- **Lỗi:** `400 VALIDATION_ERROR` khi `kind` sai giá trị (`errors.kind = "TypeMismatch"`), `401 UNAUTHENTICATED`.

### 5.2. `GET /api/v1/grammar/{id}`: chi tiết

- **Mục đích:** mọi trường của một thì/cấu trúc theo id (không truyền dữ liệu qua địa chỉ trang). Cũng dùng để điền sẵn form Sửa (trường `title`).
- **Màn hình:** Chi tiết ngữ pháp (`grammar-detail.html`, đường dẫn `/grammar/:id`); Sửa cấu trúc (`/grammar/:id/edit`).
- **Cần đăng nhập:** có.
- **Input:** `id` (uuid) trên đường dẫn.
- **Output `200`:** `GrammarTopicResponse`, có `details` (bài học chi tiết) nếu thì/cấu trúc có bài học.
- **Lỗi:** `404 NOT_FOUND` (không tồn tại, cấu trúc của người khác, hoặc `id` không phải UUID), `401 UNAUTHENTICATED`.

### 5.3. `POST /api/v1/grammar`: thêm cấu trúc cá nhân

- **Mục đích:** thêm cấu trúc vào bộ cá nhân (luôn là `CUSTOM`; không thêm được thì).
- **Màn hình:** Thêm cấu trúc ngữ pháp (`grammar-create.html`, đường dẫn `/grammar/new`). Lưu xong frontend về `/grammar?tab=structures`.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:**

```json
{
  "title": "Câu điều kiện loại 2 (Second Conditional)",
  "formula": "If + S + V2/ed, S + would/could + V-inf",
  "description": "Giả định trái với hiện tại.",
  "example": "If I were you, I would study harder.\n(Nếu tôi là bạn, tôi sẽ học chăm hơn.)",
  "status": "NOT_STARTED"
}
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `title` | có | 1–120 ký tự sau khi cắt khoảng trắng hai đầu. Mẫu "Tên tiếng Việt (Tên tiếng Anh)"; lưu nguyên chuỗi, tách khi đọc |
| `formula` | có | 1–200 ký tự sau khi cắt khoảng trắng |
| `description` | có | Không trống sau khi cắt khoảng trắng, không giới hạn độ dài (Q47) |
| `example` | có | Không trống sau khi cắt khoảng trắng hai đầu, không giới hạn độ dài (Q47). Xuống dòng bên trong được giữ |
| `details` | không | Bài học chi tiết (Q48), không giới hạn độ dài, cùng ký hiệu đầu dòng với 12 thì. Cắt khoảng trắng hai đầu; bỏ trống, chuỗi trống hoặc chỉ có khoảng trắng ⇒ không có bài học (`null`). Khi sửa, không gửi trường này cũng xóa bài học |
| `status` | không | `NOT_STARTED` (mặc định), `REVIEWING`, `LEARNED` |

- **Output `201`:** `GrammarTopicResponse` của cấu trúc vừa thêm.
- **Lỗi:**
  - `400 VALIDATION_ERROR` (`errors.<trường>`: `NotBlank`/`Size`; `status` sai giá trị hoặc JSON hỏng thì không có `errors`).
  - `422 LIMIT_EXCEEDED` khi đã có 200 cấu trúc, body có `"limit": 200`. Kiểm tra trong cùng giao dịch có khóa, nên hai request song song cũng không vượt.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 5.4. `PUT /api/v1/grammar/{id}`: sửa cấu trúc cá nhân

- **Mục đích:** sửa tiêu đề, công thức, mô tả, ví dụ (và trạng thái học nếu gửi) của cấu trúc của mình.
- **Màn hình:** Sửa cấu trúc (`grammar-create.html` dùng lại, đường dẫn `/grammar/:id/edit`), mở từ nút *Sửa* ở Chi tiết.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `id` trên đường dẫn, body giống `POST /grammar`. Bỏ `status` ⇒ giữ trạng thái học hiện tại.
- **Output `200`:** `GrammarTopicResponse` sau khi sửa.
- **Lỗi:** `400 VALIDATION_ERROR`, `403 GRAMMAR_READONLY` (id là một trong 12 thì), `404 NOT_FOUND` (không tồn tại hoặc của người khác), `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 5.5. `DELETE /api/v1/grammar/{id}`: xóa cấu trúc cá nhân

- **Mục đích:** xóa cấu trúc của mình, kèm trạng thái học của nó. Không hoàn tác được, frontend hỏi xác nhận trước.
- **Màn hình:** Chi tiết ngữ pháp, nút *Xóa* và hộp thoại xác nhận.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `id` trên đường dẫn.
- **Output `204`:** không có body.
- **Lỗi:** `403 GRAMMAR_READONLY` (id là một trong 12 thì), `404 NOT_FOUND`, `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 5.6. `PUT /api/v1/grammar/{id}/progress`: đổi trạng thái học

- **Mục đích:** lưu ngay trạng thái học của người gọi với một thì hoặc cấu trúc của mình. Không ảnh hưởng người khác.
- **Màn hình:** Chi tiết ngữ pháp, ba nút *Chưa học* / *Đang ôn* / *Đã học*.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `id` trên đường dẫn và body:

```json
{ "status": "REVIEWING" }
```

- **Output `200`:** `GrammarTopicResponse` với `status` mới.
- **Lỗi:** `400 VALIDATION_ERROR` (`errors.status = "NotNull"` khi thiếu; giá trị lạ thì không có `errors`), `404 NOT_FOUND` (không tồn tại hoặc cấu trúc của người khác), `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

---

## 6. Tổng quan (`/dashboard`)

Số liệu của màn Tổng quan (kiến trúc mục 7.6, PRD 4.2). Mọi số tính ở backend từ dữ liệu thật của người gọi, không có số mẫu. "Hôm nay" theo múi giờ người dùng (`app_user.timezone`), không theo giờ server. Chỉ đọc, không cần CSRF.

### 6.1. `GET /api/v1/dashboard`: số liệu Tổng quan

- **Mục đích:** lời chào, tiến độ ngày, thẻ flashcard mẫu, thẻ Ngữ pháp và 3 danh mục nhiều từ cần ôn nhất, trong một lần gọi. Streak lấy ở `GET /auth/me`; lịch học lấy ở `GET /dashboard/calendar`.
- **Màn hình:** Tổng quan (`dashboard.html`, đường dẫn `/`).
- **Cần đăng nhập:** có.
- **Input:** không có.
- **Output `200`:**

```json
{
  "displayName": "Nguyễn Văn An",
  "today": "2026-12-05",
  "dueToday": 18,
  "reviewedToday": 4,
  "dailyGoal": 25,
  "totalWords": 120,
  "categoryCount": 5,
  "sampleCard": {
    "wordId": "4f1c…", "term": "resilient", "partOfSpeech": "ADJECTIVE", "meaning": "kiên cường, mau phục hồi",
    "example": "Teams need to stay resilient.", "exampleMeaning": "Các nhóm cần giữ vững tinh thần.",
    "categoryId": "9a2e…", "categoryName": "IELTS Writing"
  },
  "categories": [
    { "id": "9a2e…", "name": "IELTS Writing", "dueCount": 8, "wordCount": 98 },
    { "id": "1b7d…", "name": "Giao tiếp công sở", "dueCount": 6, "wordCount": 142 },
    { "id": "c3f0…", "name": "Công nghệ & IT", "dueCount": 4, "wordCount": 76 }
  ],
  "grammar": {
    "tenseCount": 12, "structureCount": 3, "learnedTenses": 8,
    "currentTense": { "id": "00000000-0000-4000-a000-000000000003", "titleVi": "Hiện tại hoàn thành", "titleEn": "Present Perfect" }
  }
}
```

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `displayName` | string | Tên hiển thị, cho lời chào "Chào {tên}, hôm nay có {dueToday} từ cần ôn" |
| `today` | date | Ngày hiện tại theo múi giờ người dùng (dòng ngày dưới lời chào) |
| `dueToday` | number | Số từ đến hạn hôm nay: `next_review_at` trước 00:00 ngày mai theo múi giờ người dùng |
| `reviewedToday` | number | Số **từ khác nhau** đã ôn hôm nay (`study_day.words_reviewed`, kiến trúc mục 7.5). Một từ ôn nhiều lần chỉ tính 1. Sang ngày mới (theo múi giờ người dùng) về 0 |
| `dailyGoal` | number | Mục tiêu ngày. Tiến độ ngày = "{reviewedToday} / {dailyGoal} từ hôm nay" |
| `totalWords` | number | Tổng số từ. `0` ⇒ người dùng mới, frontend hiện "Bạn chưa có từ nào, hãy tạo danh mục đầu tiên" (PRD 3.2) |
| `categoryCount` | number | Tổng số danh mục (để biết đã có danh mục mà chưa có từ) |
| `sampleCard` | object \| null | Từ đến hạn sớm nhất (thứ tự `next_review_at` tăng dần, như phiên Flashcard). Không có từ đến hạn ⇒ `null`, frontend hiện trạng thái trống |
| `sampleCard.partOfSpeech` | `VERB` \| `NOUN` \| `ADJECTIVE` \| `ADVERB` \| `PHRASAL_VERB` \| `PHRASE` \| null | Từ loại |
| `sampleCard.example`, `sampleCard.exampleMeaning` | string \| null | Câu ví dụ và nghĩa câu ví dụ |
| `categories` | array | Tối đa 3 danh mục, xếp theo `dueCount` giảm dần, hòa thì `wordCount` giảm dần, rồi theo tên. Danh mục không có từ đến hạn vẫn có thể xuất hiện (khi chưa đủ 3). Chưa có danh mục ⇒ `[]` |
| `grammar.tenseCount` | number | Số thì hệ thống (12) |
| `grammar.structureCount` | number | Số cấu trúc cá nhân của người gọi. Dòng "12 thì cơ bản & {structureCount} cấu trúc của bạn" |
| `grammar.learnedTenses` | number | Số thì có trạng thái `LEARNED`. Cấu trúc cá nhân không tính (PRD 4.5) |
| `grammar.currentTense` | object \| null | Thì "Đang học": thì `REVIEWING` cập nhật gần nhất; không có thì lấy thì `NOT_STARTED` đầu tiên theo thứ tự hiển thị. Mọi thì đã `LEARNED` ⇒ `null`. Dòng "Đang học: {titleVi} · {learnedTenses}/{tenseCount} thì" |

- **Nút trên Tổng quan:** *Bắt đầu ôn Flashcard* ⇒ `/review?mode=flashcard`; *Làm bài kiểm tra* ⇒ `/review?mode=daily` (Q20). Thẻ Dịch, Shadowing, Chat AI ở v1.0 hiện "Sắp ra mắt", không có dữ liệu từ API này.
- **Lỗi:** `401 UNAUTHENTICATED`.
- **Ghi chú:** frontend làm mới query `dashboard` sau khi thêm/sửa/xóa từ hoặc danh mục, sau khi trả lời câu ôn và sau khi đổi trạng thái học ngữ pháp.

### 6.2. `GET /api/v1/dashboard/calendar?month=`: lịch học tháng

- **Mục đích:** đánh dấu các ngày đã học trong một tháng và dòng "Ngày đã vào học X / Y ngày". Ngày học là ngày có thêm hoặc ôn ít nhất một từ (PRD 4.10), tính theo múi giờ người dùng.
- **Màn hình:** khối Lịch học tập (`StudyCalendar`) ở Tổng quan; nút chuyển tháng gọi lại với `month` khác.
- **Cần đăng nhập:** có.
- **Input (query):**

| Tham số | Bắt buộc | Giá trị |
| --- | --- | --- |
| `month` | không | `YYYY-MM`, tháng `01`–`12` (ví dụ `2026-12`). Bỏ trống ⇒ tháng hiện tại theo múi giờ người dùng |

- **Output `200`:**

```json
{
  "month": "2026-12",
  "today": "2026-12-05",
  "studiedDates": ["2026-12-01", "2026-12-03", "2026-12-05"],
  "studiedDays": 3,
  "totalDays": 31
}
```

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `month` | string | Tháng đã trả, dạng `YYYY-MM` |
| `today` | date | Ngày hiện tại theo múi giờ người dùng, để đánh dấu "hôm nay" trên lịch |
| `studiedDates` | date[] | Các ngày đã học trong tháng, tăng dần |
| `studiedDays` | number | X: số ngày đã học trong tháng |
| `totalDays` | number | Y: số ngày của tháng (28–31) |

- **Lỗi:** `400 VALIDATION_ERROR` khi `month` sai định dạng, ví dụ `2026-13`, `2026-1`, `2026-12-01` (`errors.month = "Pattern"`); `401 UNAUTHENTICATED`.

---

## 7. Tìm kiếm toàn cục (`/search`)

Gợi ý cho ô tìm kiếm ở Topbar (PRD 4.9, kiến trúc mục 5.6). Tìm trong từ vựng của chính người gọi và nội dung ngữ pháp nhìn thấy được (12 thì hệ thống + cấu trúc cá nhân). Không phân biệt hoa thường và dấu tiếng Việt. Chỉ đọc, không cần CSRF.

Hành vi ô tìm đổi theo trang: trang **Ngữ pháp** lọc thẻ trong tab đang mở ở frontend (không gọi API này); trang **Quản lý danh mục** lọc từ của danh mục đang chọn qua `?q=`; các trang khác gọi API này sau khi người dùng ngừng gõ 250 ms.

### 7.1. `GET /api/v1/search?q=`: gợi ý từ vựng và ngữ pháp

- **Mục đích:** trả tối đa 10 gợi ý dạng "từ tiếng Anh - nghĩa tiếng Việt" hoặc "tên tiếng Anh - tên tiếng Việt". Khớp đầu chuỗi xếp trước, sau đó theo độ tương đồng; hòa thì theo tiêu đề.
- **Màn hình:** Topbar của Tổng quan, Ôn tập, biểu mẫu từ/danh mục/ngữ pháp và các trang còn lại.
- **Cần đăng nhập:** có.
- **Input (query):**

| Tham số | Bắt buộc | Giá trị |
| --- | --- | --- |
| `q` | có | Từ khóa 2–50 ký tự. Tối thiểu tính sau khi cắt khoảng trắng hai đầu; tối đa tính trên chuỗi gửi lên. Thiếu ⇒ `errors.q = "Missing"`; ngắn hơn 2 hoặc dài hơn 50 ⇒ `errors.q = "Size"` |

- **Output `200`:**

```json
{
  "items": [
    { "type": "WORD", "id": "4f1c…", "title": "Kiên cường", "subtitle": "resilient", "categoryId": "9a2e…" },
    { "type": "TENSE", "id": "00000000-0000-4000-a000-000000000003", "title": "Present Perfect", "subtitle": "Hiện tại hoàn thành", "categoryId": null },
    { "type": "STRUCTURE", "id": "7d31…", "title": "Second Conditional", "subtitle": "Câu điều kiện loại 2", "categoryId": null }
  ]
}
```

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `items` | array | Tối đa 10 gợi ý. Không có kết quả ⇒ `[]` |
| `items[].type` | `WORD` \| `TENSE` \| `STRUCTURE` | Loại gợi ý |
| `items[].id` | uuid | ID từ vựng hoặc chủ đề ngữ pháp, dùng để mở chi tiết |
| `items[].title` | string | Phần chính: từ tiếng Anh, tên tiếng Anh của thì/cấu trúc; cấu trúc không có tên tiếng Anh thì là tiêu đề người dùng nhập |
| `items[].subtitle` | string | Nghĩa tiếng Việt, hoặc tên tiếng Việt của thì/cấu trúc; cấu trúc không tách được tên tiếng Anh thì là "Cấu trúc ngữ pháp" |
| `items[].categoryId` | uuid \| null | Danh mục chứa từ (chỉ `WORD`). Frontend mở `/categories/{categoryId}?q={title}` để lọc đúng từ; ngữ pháp ⇒ `null`, mở `/grammar/{id}` |

- **Lỗi:** `400 VALIDATION_ERROR` khi thiếu `q` hoặc `q` ngoài 2–50 ký tự; `401 UNAUTHENTICATED`.
- **Ghi chú:** chỉ trả từ của người gọi và cấu trúc cá nhân của người gọi; cấu trúc của người khác không bao giờ xuất hiện. Ký tự `%`, `_` trong `q` được hiểu là ký tự thường, không phải ký tự đại diện.

---

## 8. Cài đặt tài khoản (`/users/me`)

Màn **Cài đặt** (`/settings`, chưa có thiết kế Stitch; PRD 4.10, kiến trúc mục 5.2 và 6.1). Cả ba API cần đăng nhập và CSRF. Mật khẩu không bao giờ được ghi log.

### 8.1. `PATCH /api/v1/users/me/settings`: đổi cài đặt

- **Mục đích:** đổi tên hiển thị, mục tiêu ngày, múi giờ, giao diện sáng/tối. Chỉ đổi trường được gửi; trường vắng mặt hoặc `null` giữ nguyên.
- **Màn hình:** Cài đặt. Đổi giao diện thì frontend áp dụng ngay và lưu bản sao `theme` vào `localStorage` (kiến trúc mục 9.3).
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** mọi trường tùy chọn, ví dụ:

```json
{ "displayName": "Trần Thị Bình", "dailyGoal": 40, "timezone": "America/New_York", "theme": "DARK" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `displayName` | không | 1–60 ký tự sau khi cắt khoảng trắng hai đầu (`"   "` ⇒ `Size`) |
| `dailyGoal` | không | số nguyên 1–200 (`Min` / `Max`) |
| `timezone` | không | ID múi giờ IANA, ví dụ `Asia/Ho_Chi_Minh`, `Europe/London`, `UTC`. Không nhận độ lệch như `+07:00`, `GMT+7` (`IanaTimezone`) |
| `theme` | không | `LIGHT` \| `DARK` \| `SYSTEM` (giá trị khác ⇒ `400 VALIDATION_ERROR`, không có `errors`) |

- **Output `200`:** hồ sơ sau khi đổi, giống hệt `GET /auth/me` (mục 1.5). Đổi múi giờ thì `today` và `streak` tính lại theo múi giờ mới. Body `{}` hợp lệ, trả hồ sơ hiện tại.
- **Lỗi:** `400 VALIDATION_ERROR` (một trường sai thì không đổi trường nào), `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 8.2. `POST /api/v1/users/me/password`: đổi mật khẩu

- **Mục đích:** đổi mật khẩu khi đã đăng nhập (v1 không có "Quên mật khẩu"). Phiên hiện tại vẫn dùng được; mọi phiên khác của người dùng (thiết bị, trình duyệt khác) bị đăng xuất.
- **Màn hình:** Cài đặt, mục Đổi mật khẩu.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:**

```json
{ "currentPassword": "matkhau123", "newPassword": "matkhaumoi456" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `currentPassword` | có | tối đa 128 ký tự, phải đúng mật khẩu hiện tại |
| `newPassword` | có | 8–128 ký tự |

- **Output `204`:** không có body. Cookie `SESSION` và `XSRF-TOKEN` không đổi.
- **Lỗi:**
  - `400 VALIDATION_ERROR` với `errors.currentPassword = "Incorrect"`: mật khẩu hiện tại sai, không đổi gì, không hủy phiên nào.
  - `400 VALIDATION_ERROR` với `errors.newPassword = "Size"` hoặc `"NotNull"`.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 8.3. `DELETE /api/v1/users/me`: xóa tài khoản

- **Mục đích:** xóa tài khoản và toàn bộ dữ liệu: danh mục, từ vựng, phiên ôn và câu trả lời, ngày học, cấu trúc ngữ pháp cá nhân, tiến độ ngữ pháp, lượt luyện Shadowing, lịch sử đăng nhập theo tên đăng nhập, và mọi phiên đăng nhập. Không hoàn tác được.
- **Màn hình:** Cài đặt, nút Xóa tài khoản trong hộp thoại xác nhận có ô nhập lại mật khẩu. Thành công thì frontend xóa cache truy vấn, gọi lại `GET /auth/csrf` và chuyển về Đăng nhập.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input (body JSON của request `DELETE`):**

```json
{ "password": "matkhau123" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `password` | có | tối đa 128 ký tự, phải đúng mật khẩu hiện tại |

- **Output `204`:** không có body. Response xóa cookie `SESSION` và `XSRF-TOKEN` (`Max-Age=0`), giống đăng xuất. Các phiên khác của người dùng cũng bị hủy. Tên đăng nhập được giải phóng, có thể đăng ký lại.
- **Lỗi:**
  - `400 VALIDATION_ERROR` với `errors.password = "Incorrect"`: sai mật khẩu, không xóa gì, phiên còn nguyên.
  - `400 VALIDATION_ERROR` với `errors.password = "NotNull"`: thiếu mật khẩu.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

---

## 9. Shadowing (`/shadowing`, v1.1)

Luyện nghe và nhại lại theo từng câu (PRD 4.8, kiến trúc mục 9.5). **Bài** và **câu** là dữ liệu chung, seed bằng migration (9 bài: 3 chủ đề × 3 bài, mỗi bài 4–8 câu; Q33, Q50); người dùng không thêm hay sửa bài. **Lượt luyện** thuộc từng người: điểm từng câu do frontend chấm (`scoring.ts`), backend tính điểm bài = trung bình các câu đã luyện và lưu (Q34). Không lưu âm thanh. Nộp lượt luyện ghi hôm nay (theo múi giờ người dùng) là ngày học nên giữ được streak, nhưng không đổi số từ đã ôn/thêm, tức không cộng vào tiến độ ngày (PRD 4.10, Q54).

**Cờ tính năng:** khi `vocasmart.features.shadowing=false` (mặc định ở v1.0, `GET /auth/me` trả `features.shadowing = false`) cả 3 endpoint trả `404 NOT_FOUND`, kể cả khi tham số hay body sai. Kiểm tra cờ chạy sau xác thực và CSRF, nên chưa đăng nhập vẫn là `401`, thiếu CSRF vẫn là `403`.

Chủ đề (`topic`): `OFFICE` (Giao tiếp công sở), `IELTS` (IELTS Speaking), `DAILY` (Hội thoại hàng ngày). Thứ tự hiển thị là thứ tự này, không theo chữ cái.

Lượt luyện (gọi là `ShadowingAttemptResponse`):

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | uuid | Mã lượt luyện |
| `lessonId` | uuid | Bài đã luyện |
| `pronunciationScore` | number | Điểm Phát âm của bài, 0–100: trung bình điểm Phát âm các câu đã luyện, làm tròn nửa lên (82,5 ⇒ 83) |
| `speedScore` | number | Điểm Tốc độ của bài, 0–100, cách tính như trên |
| `totalScore` | number | Điểm Tổng của bài, 0–100: trung bình điểm Tổng của các câu (không tính lại từ hai điểm kia) |
| `sentencesPracticed` | number | Số câu đã luyện trong lượt này |
| `createdAt` | instant | Thời điểm nộp (UTC) |

### 9.1. `GET /api/v1/shadowing/lessons?topic=`: danh sách bài

- **Mục đích:** các bài để chọn chủ đề và danh sách *Bài luyện khác*, kèm số câu, tổng thời lượng và lượt gần nhất **của chính người gọi**. Số câu và thời lượng đếm bằng một truy vấn cho mọi bài (không N+1).
- **Màn hình:** Shadowing (`shadowing.html`, đường dẫn `/shadowing`): 3 chip chủ đề, khung *Bài luyện khác* ("3 bài", thời lượng từng bài).
- **Cần đăng nhập:** có.
- **Input (query):**

| Tham số | Bắt buộc | Giá trị |
| --- | --- | --- |
| `topic` | không | `OFFICE`, `IELTS`, `DAILY`. Bỏ trống ⇒ mọi chủ đề |

- **Output `200`:** `items` theo thứ tự chủ đề (`OFFICE`, `IELTS`, `DAILY`) rồi thứ tự bài trong chủ đề.

```json
{
  "items": [
    {
      "id": "3f0c2a1e-5b7d-4c1a-9a63-2d4f8b9e7c10", "topic": "OFFICE", "title": "Daily Stand-up Meeting",
      "accent": "en-US", "sentenceCount": 6, "durationMs": 29064,
      "lastAttempt": {
        "id": "a1b2c3d4-0000-4000-8000-000000000001", "lessonId": "3f0c2a1e-5b7d-4c1a-9a63-2d4f8b9e7c10",
        "pronunciationScore": 88, "speedScore": 73, "totalScore": 82, "sentencesPracticed": 2,
        "createdAt": "2026-12-08T02:15:30.123456Z"
      }
    },
    {
      "id": "7d9e4b2a-1c3f-4e5d-8a6b-0f1e2d3c4b5a", "topic": "OFFICE", "title": "Asking for a Deadline Extension",
      "accent": "en-US", "sentenceCount": 6, "durationMs": 28128, "lastAttempt": null
    }
  ]
}
```

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | uuid | Mã bài |
| `topic` | `OFFICE` \| `IELTS` \| `DAILY` | Chủ đề |
| `title` | string | Tên bài (tiếng Anh) |
| `accent` | string | Giọng mẫu, hiện luôn `en-US` (hiển thị "Giọng Mỹ") |
| `sentenceCount` | number | Số câu ("4 câu") |
| `durationMs` | number | Tổng độ dài các câu ở tốc độ 1.0x (ms). Ở tốc độ khác frontend chia cho tốc độ |
| `lastAttempt` | `ShadowingAttemptResponse` \| null | Lượt gần nhất của người gọi ở bài này; chưa luyện ⇒ `null`. Không bao giờ là lượt của người khác |

- **Lỗi:** `400 VALIDATION_ERROR` khi `topic` sai giá trị (`errors.topic = "TypeMismatch"`), `401 UNAUTHENTICATED`, `404 NOT_FOUND` khi tính năng đang tắt.

### 9.2. `GET /api/v1/shadowing/lessons/{id}`: chi tiết bài

- **Mục đích:** nội dung trình phát và bản chép lời: các câu theo thứ tự, nghĩa tiếng Việt, độ dài và file âm thanh mẫu từng câu, kèm lượt gần nhất của người gọi.
- **Màn hình:** Shadowing, khi chọn một bài (trình phát, *Bản chép lời*, khối *Đánh giá phát âm*).
- **Cần đăng nhập:** có.
- **Input:** `id` (uuid) của bài trên đường dẫn.
- **Output `200`:**

```json
{
  "id": "3f0c2a1e-5b7d-4c1a-9a63-2d4f8b9e7c10", "topic": "OFFICE", "title": "Daily Stand-up Meeting",
  "accent": "en-US", "sentenceCount": 6, "durationMs": 29064,
  "sentences": [
    {
      "position": 1,
      "textEn": "Good morning, everyone. Let's keep today's stand-up short and focused.",
      "textVi": "Chào buổi sáng mọi người. Hôm nay mình họp nhanh và đi thẳng vào trọng tâm nhé.",
      "durationMs": 5208, "audioUrl": "/audio/shadowing/office-1/01.mp3"
    },
    {
      "position": 2,
      "textEn": "Yesterday I finished the first draft of the report for the sales team.",
      "textVi": "Hôm qua tôi đã hoàn thành bản nháp đầu tiên của báo cáo cho nhóm kinh doanh.",
      "durationMs": 4848, "audioUrl": "/audio/shadowing/office-1/02.mp3"
    }
  ],
  "lastAttempt": null
}
```

| Trường của `sentences[]` | Kiểu | Mô tả |
| --- | --- | --- |
| `position` | number | Thứ tự câu trong bài, từ 1, liên tiếp. Dùng làm khóa khi nộp điểm |
| `textEn` / `textVi` | string | Câu tiếng Anh / nghĩa tiếng Việt (hiển thị dạng văn bản thuần) |
| `durationMs` | number | Độ dài câu ở tốc độ 1.0x, đo từ file mp3; dùng cho điểm Tốc độ |
| `audioUrl` | string \| null | Đường dẫn mp3 trên frontend (`frontend/public`). `null` hoặc tải lỗi ⇒ dùng giọng trình duyệt (kiến trúc mục 9.5) |

Các trường còn lại như ở danh sách (mục 9.1).

- **Lỗi:** `404 NOT_FOUND` (bài không tồn tại, `id` không phải UUID, hoặc tính năng đang tắt), `401 UNAUTHENTICATED`.

### 9.3. `POST /api/v1/shadowing/lessons/{id}/attempts`: nộp điểm bài

- **Mục đích:** lưu một lượt luyện khi bấm *Hoàn thành bài*. Frontend gửi điểm các câu **đã luyện** (không cần đủ mọi câu); backend tính điểm bài và lưu với người dùng của phiên. Mỗi lần nộp tạo một lượt mới; danh sách và chi tiết hiện lượt mới nhất. Trong cùng giao dịch, ghi hôm nay là ngày học (không đổi số từ) nên frontend cần làm mới `me` để cập nhật streak (Q54).
- **Màn hình:** Shadowing, nút *Hoàn thành bài*.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:** `id` của bài trên đường dẫn và body:

```json
{
  "sentences": [
    { "position": 1, "pronunciationScore": 90, "speedScore": 70, "totalScore": 82 },
    { "position": 3, "pronunciationScore": 85, "speedScore": 75, "totalScore": 81 }
  ]
}
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `sentences` | có | Từ 1 tới số câu của bài phần tử |
| `sentences[].position` | có | Số nguyên ≥ 1, là `position` của một câu trong bài, không trùng trong cùng request |
| `sentences[].pronunciationScore` | có | Số nguyên 0–100 |
| `sentences[].speedScore` | có | Số nguyên 0–100 |
| `sentences[].totalScore` | có | Số nguyên 0–100 |

- **Output `201`:** `ShadowingAttemptResponse` của lượt vừa lưu. Với body trên: Phát âm (90 + 85) / 2 = 87,5 ⇒ `88`; Tốc độ 72,5 ⇒ `73`; Tổng 81,5 ⇒ `82`.

```json
{
  "id": "a1b2c3d4-0000-4000-8000-000000000001", "lessonId": "3f0c2a1e-5b7d-4c1a-9a63-2d4f8b9e7c10",
  "pronunciationScore": 88, "speedScore": 73, "totalScore": 82, "sentencesPracticed": 2,
  "createdAt": "2026-12-08T02:15:30.123456Z"
}
```

- **Lỗi:**
  - `400 VALIDATION_ERROR`, không lưu gì. `errors` có một khóa:
    - `sentences`: `NotEmpty` (thiếu hoặc rỗng), `Size` (nhiều phần tử hơn số câu của bài).
    - `sentences[i]`: `NotNull` (phần tử `null`).
    - `sentences[i].position`: `NotNull`, `Min` (< 1), `NotInLesson` (bài không có câu này), `Duplicate` (trùng câu trước đó).
    - `sentences[i].pronunciationScore` / `speedScore` / `totalScore`: `NotNull`, `Min` (< 0), `Max` (> 100).
    - JSON hỏng hoặc sai kiểu: không có `errors`.
  - `404 NOT_FOUND`: bài không tồn tại, `id` không phải UUID, hoặc tính năng đang tắt.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

## 10. Dịch (`/translations`, v1.1)

Dịch văn bản ngắn Anh ⇄ Việt bằng AI qua chuỗi `translation` (PRD 4.7, kiến trúc 5.5 và 8.5). Không lưu lịch sử dịch. Mỗi lần dịch thành công tốn 1 lượt dịch (mặc định 100 lượt/ngày theo múi giờ người dùng, tách với lượt chat). Chỉ văn bản và chiều dịch được gửi tới AI; không gửi `username`, `displayName` hay `userId` (Q51).

**Cờ tính năng:** khi `vocasmart.features.translation=false` (mặc định ở v1.0, `GET /auth/me` trả `features.translation = false`) endpoint trả `404 NOT_FOUND`, kể cả khi body sai và không tốn lượt. Kiểm tra cờ chạy sau xác thực và CSRF, nên chưa đăng nhập vẫn là `401`, thiếu CSRF vẫn là `403`.

### 10.1. `POST /api/v1/translations`: dịch văn bản

- **Mục đích:** dịch `text` theo chiều `direction` và trả bản dịch cùng vài từ/cụm từ nổi bật để lưu vào danh mục.
- **Màn hình:** Dịch (`translation.html`, `/translate`), nút *Dịch ngay*. Nút *Lưu vào danh mục* ở từng từ nổi bật mở `QuickAddWordDialog` rồi lưu qua `POST /words` (mục 3.2).
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:**

```json
{ "text": "I look forward to hearing from you.", "direction": "EN_VI" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `text` | có | Không rỗng sau khi bỏ khoảng trắng đầu cuối, tối đa 500 ký tự (đếm `length()` của chuỗi, khớp bộ đếm "x / 500"). Backend `strip()` rồi mới gửi tới AI |
| `direction` | có | `EN_VI` (Anh sang Việt) hoặc `VI_EN` (Việt sang Anh) |

- **Output `200`:**

```json
{
  "translation": "Tôi mong nhận được phản hồi từ bạn.",
  "highlights": [
    { "term": "look forward to", "meaning": "mong chờ", "partOfSpeech": "PHRASAL_VERB" },
    { "term": "hear from", "meaning": "nhận tin từ" }
  ],
  "remainingToday": 99
}
```

| Trường | Kiểu | Ý nghĩa |
| --- | --- | --- |
| `translation` | string | Bản dịch đã bỏ khoảng trắng đầu cuối. Hiển thị dạng văn bản thuần |
| `highlights` | array | Tối đa 10 phần tử (phần dư bị cắt); có thể rỗng. Phần tử thiếu `term` hoặc `meaning` bị bỏ |
| `highlights[].term` | string | Từ/cụm từ nổi bật (tối đa 100 ký tự), thường là tiếng Anh |
| `highlights[].meaning` | string | Nghĩa tiếng Việt (tối đa 200 ký tự) |
| `highlights[].partOfSpeech` | string | Một trong `VERB`, `NOUN`, `ADJECTIVE`, `ADVERB`, `PHRASAL_VERB`, `PHRASE`. AI trả từ loại khác (ví dụ "verb phrase") hoặc không trả ⇒ **bỏ hẳn trường**, không lỗi |
| `remainingToday` | number | Số lượt dịch còn lại hôm nay sau lượt này (`limit - used`) |

- **Lỗi:**
  - `400 VALIDATION_ERROR`, không tốn lượt, không gọi AI. `errors`: `text` (`NotBlank`, `Size`), `direction` (`NotNull`). `direction` ngoài hai giá trị hoặc JSON hỏng: không có `errors`.
  - `429 AI_QUOTA_EXCEEDED`: hết lượt dịch hôm nay. FE: "Bạn đã dùng hết lượt hôm nay, quay lại vào ngày mai".
  - `502 AI_UNAVAILABLE`: AI lỗi hoặc trả kết quả không dùng được (bản dịch rỗng, sai định dạng ở mọi mục của chuỗi). Lượt đã được hoàn.
  - `503 AI_CAPACITY_EXHAUSTED`: mọi nhà cung cấp trong chuỗi `translation` đang hết hạn mức free. Lượt đã được hoàn. FE: "Tạm hết lượt, quay lại sau" (Q49).
  - `503 AI_DISABLED`: chi phí AI hôm nay (UTC) đã chạm trần, hoặc chưa cấu hình nhà cung cấp AI. Kiểm tra trước khi giữ lượt nên không tốn lượt.
  - `404 NOT_FOUND`: tính năng Dịch đang tắt.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

---

## 11. Chat AI (`/chat`, `/conversations`, v1.1)

Luyện hội thoại tiếng Anh theo chủ đề và đóng vai (PRD 4.6, kiến trúc mục 8.4). Người dùng nhập hoặc chọn chủ đề, AI chọn nhân vật, chuẩn hóa chủ đề, chào và gợi ý 3 câu trả lời. Gửi tin nhắn (SSE) ở mục 11.6.

**Cờ tính năng:** khi `vocasmart.features.chat=false` (mặc định ở v1.0, `GET /auth/me` trả `features.chat = false`) mọi endpoint ở mục này trả `404 NOT_FOUND`, kể cả khi body sai. Kiểm tra cờ chạy sau xác thực và CSRF, nên chưa đăng nhập vẫn là `401`, thiếu CSRF vẫn là `403`.

**Lượt chat:** mỗi lần bắt đầu hội thoại mới tính 1 lượt trong hạn mức 100 lượt/ngày/người (theo múi giờ người dùng, dùng chung với tin nhắn). AI lỗi hoặc hết mọi nhà cung cấp thì lượt được hoàn lại. Mỗi tin gửi đi (mục 11.6) cũng tính 1 lượt. Không có giới hạn số hội thoại của mỗi người; mỗi hội thoại tối đa 100 tin (Q32), lời chào đầu tiên của AI đã là tin thứ 1.

Tin nhắn (`ChatMessageResponse`):

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `id` | uuid | Mã tin |
| `role` | `USER` \| `ASSISTANT` | Người nói |
| `content` | string | Nội dung, chỉ hiển thị dạng văn bản thuần |
| `suggestions` | `[{ "en", "vi" }]` | Gợi ý trả lời đi kèm tin `ASSISTANT` (tối đa 3); mảng rỗng với tin `USER` hoặc khi không có gợi ý |
| `correction` | `{ "corrected", "explanation" }` \| `null` | Lời sửa câu của tin `USER` có lỗi (kiến trúc 8.4, Q57): `corrected` là câu tiếng Anh đã sửa (≤ 600 ký tự), `explanation` giải thích tiếng Việt (≤ 300 ký tự, có thể rỗng). `null` khi câu đúng, với tin `ASSISTANT` và với tin cũ. Văn bản thuần |
| `createdAt` | instant | Thời điểm lưu (UTC) |

Ghi nhớ hội thoại (`memo`, Q58) chỉ lưu ở backend để gửi lại cho AI, không có trong response.

Hội thoại (`ConversationDetail`): `id`, `topicEn`, `topicVi` (chủ đề đã chuẩn hóa, hiển thị "Chủ đề: ..."), `characterName` (hiển thị "Nhân vật: ..."), `messageCount` (đếm cả `USER` và `ASSISTANT`), `createdAt`, `updatedAt`, `messages[]` (`ChatMessageResponse`, cũ trước). Bản tóm tắt (`ConversationSummary`) có các trường trên trừ `messages`.

### 11.1. `GET /api/v1/chat/suggested-topics`: chủ đề gợi ý

- **Mục đích:** 3 chủ đề bấm chọn nhanh ở màn bắt đầu. Cố định, lấy từ cấu hình `vocasmart.chat.suggested-topics` (mặc định là 3 chủ đề của thiết kế Stitch).
- **Màn hình:** Chat AI, màn bắt đầu (`chat-start.html`).
- **Cần đăng nhập:** có.
- **Output `200`:**

```json
{
  "items": [
    { "en": "Ordering coffee at a cafe", "vi": "Đặt đồ uống tại quán cà phê" },
    { "en": "Job interview for a marketing role", "vi": "Phỏng vấn xin việc vị trí Marketing" },
    { "en": "Checking in at an airport hotel", "vi": "Làm thủ tục nhận phòng khách sạn" }
  ]
}
```

- **Lỗi:** `401 UNAUTHENTICATED`, `404 NOT_FOUND` khi tính năng đang tắt.

### 11.2. `GET /api/v1/conversations?page=&size=`: danh sách hội thoại

- **Mục đích:** lịch sử hội thoại của người gọi, mới cập nhật trước.
- **Màn hình:** Chat AI, danh sách lịch sử.
- **Cần đăng nhập:** có.
- **Input (query):** `page` (từ 0, mặc định 0), `size` (1–50, mặc định 20).
- **Output `200`:**

```json
{
  "items": [
    {
      "id": "5b1d7c52-8f0e-4d2a-9c61-3a7e4f1b2d90", "topicEn": "Ordering coffee at a cafe",
      "topicVi": "Đặt đồ uống tại quán cà phê", "characterName": "Emma", "messageCount": 1,
      "createdAt": "2026-12-08T02:15:30.123456Z", "updatedAt": "2026-12-08T02:15:30.123456Z"
    }
  ],
  "page": 0, "size": 20, "totalItems": 1, "totalPages": 1
}
```

- **Lỗi:** `400 VALIDATION_ERROR` khi `page` hoặc `size` sai (`errors.size = "Max"`...), `401 UNAUTHENTICATED`, `404 NOT_FOUND` khi tính năng đang tắt.

### 11.3. `GET /api/v1/conversations/{id}`: chi tiết hội thoại

- **Mục đích:** mở lại một hội thoại: thông tin và toàn bộ tin nhắn theo thứ tự, gợi ý đã tách thành mảng.
- **Màn hình:** Chat AI, màn hội thoại (`chat-conversation.html`, `/chat/:conversationId`).
- **Cần đăng nhập:** có.
- **Output `200`:** `ConversationDetail`.

```json
{
  "id": "5b1d7c52-8f0e-4d2a-9c61-3a7e4f1b2d90", "topicEn": "Ordering coffee at a cafe",
  "topicVi": "Đặt đồ uống tại quán cà phê", "characterName": "Emma", "messageCount": 3,
  "createdAt": "2026-12-08T02:15:30.123456Z", "updatedAt": "2026-12-08T02:16:02.000002Z",
  "messages": [
    {
      "id": "c4f8a1d2-6e3b-4b7a-8d15-9e0f2a3b4c5d", "role": "ASSISTANT",
      "content": "Hi! I'm Emma. What would you like to order today?",
      "suggestions": [
        { "en": "A latte, please.", "vi": "Cho tôi một ly latte." },
        { "en": "What do you recommend?", "vi": "Bạn gợi ý món nào?" },
        { "en": "Just a glass of water.", "vi": "Chỉ cần một ly nước." }
      ],
      "correction": null,
      "createdAt": "2026-12-08T02:15:30.123456Z"
    },
    {
      "id": "0a6b2c1e-3d4f-4a5b-9c8d-7e6f5a4b3c2d", "role": "USER",
      "content": "I wants a latte.", "suggestions": [],
      "correction": { "corrected": "I want a latte.", "explanation": "Chủ ngữ I đi với động từ nguyên mẫu want." },
      "createdAt": "2026-12-08T02:16:02.000001Z"
    }
  ]
}
```

- **Lỗi:** `404 NOT_FOUND` (không tồn tại, của người khác, `id` không phải UUID, hoặc tính năng đang tắt), `401 UNAUTHENTICATED`.

### 11.4. `POST /api/v1/conversations`: bắt đầu hội thoại

- **Mục đích:** tạo hội thoại từ chủ đề người dùng nhập hoặc bấm chọn. Backend giữ 1 lượt chat, gọi AI (chuỗi `chat-opening`, không stream), rồi lưu hội thoại cùng lời chào (tin `ASSISTANT` đầu tiên, kèm 3 gợi ý). Không gửi tên đăng nhập, tên hiển thị hay ID người dùng cho AI.
- **Màn hình:** Chat AI, màn bắt đầu: gửi ô nhập chủ đề hoặc bấm một chủ đề gợi ý; xong chuyển sang `/chat/:conversationId`.
- **Cần đăng nhập:** có. Cần CSRF.
- **Input:**

```json
{ "topicInput": "Quán cà phê" }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `topicInput` | có | 1–100 ký tự, không toàn khoảng trắng; backend bỏ khoảng trắng hai đầu |

- **Output `201`:** `ConversationDetail` của hội thoại vừa tạo: `characterName`, `topicEn`, `topicVi`, `messageCount = 1`, và `messages[0]` là lời chào (`greeting`) kèm 3 gợi ý (ví dụ ở mục 11.3).
- **Lỗi:**
  - `400 VALIDATION_ERROR`: `errors.topicInput` là `NotBlank` (thiếu, rỗng hoặc toàn khoảng trắng) hoặc `Size` (> 100 ký tự); JSON hỏng thì không có `errors`. Không trừ lượt.
  - `429 AI_QUOTA_EXCEEDED`: đã dùng đủ 100 lượt chat hôm nay (lượt 101).
  - `503 AI_DISABLED`: tổng chi phí AI hôm nay đã chạm trần, hoặc AI không được cấu hình. Không trừ lượt.
  - `502 AI_UNAVAILABLE`: AI lỗi hoặc trả dữ liệu không dùng được (thiếu lời chào/nhân vật/chủ đề). Lượt đã được hoàn, không lưu gì.
  - `503 AI_CAPACITY_EXHAUSTED`: mọi nhà cung cấp free tạm hết lượt. Lượt đã được hoàn, không lưu gì. Frontend hiện "Tạm hết lượt, quay lại sau".
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`, `404 NOT_FOUND` khi tính năng đang tắt.

### 11.5. `DELETE /api/v1/conversations/{id}`: xóa hội thoại

- **Mục đích:** xóa một hội thoại cùng toàn bộ tin nhắn (Q32). Không hoàn lượt chat đã dùng.
- **Màn hình:** Chat AI, danh sách lịch sử, sau hộp thoại xác nhận.
- **Cần đăng nhập:** có. Cần CSRF.
- **Output `204`:** không có body.
- **Lỗi:** `404 NOT_FOUND` (không tồn tại, của người khác, `id` không phải UUID, hoặc tính năng đang tắt), `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.

### 11.6. `POST /api/v1/conversations/{id}/messages`: gửi tin (SSE)

- **Mục đích:** gửi một tin của người dùng và nhận câu trả lời của AI dạng stream (PRD 4.6, kiến trúc 8.4). Backend gửi cho AI: system prompt (nhân vật, chủ đề, lời chào đầu của AI, ghi nhớ hội thoại mới nhất; không có tên đăng nhập, tên hiển thị hay ID người dùng) + tối đa 6 tin gần nhất bắt đầu bằng tin `USER` (không kèm khối ẩn cũ) + tin mới; `max-output-tokens` 600. AI trả câu trả lời kèm các khối ẩn `<correction>` (chỉ khi câu có lỗi), `<memo>`, `<suggestions>` (kiến trúc 8.4, Q57, Q58). Chỉ lưu khi hoàn tất: tin `USER` (kèm `correction`) và tin `ASSISTANT` (đã bỏ các khối ẩn; gợi ý và memo lưu riêng) trong một transaction ngắn; `messageCount` tăng 2. Mỗi tin gửi đi tốn 1 lượt chat (dùng chung 100 lượt/ngày với bắt đầu hội thoại).
- **Màn hình:** Chat AI, màn hội thoại (`chat-conversation.html`): ô nhập, nút gửi, bấm gợi ý chỉ điền ô nhập. Frontend đọc bằng `fetch` + `ReadableStream` (`lib/api/sse.ts`), không dùng `EventSource` vì cần POST và header CSRF.
- **Cần đăng nhập:** có. Cần CSRF. Nên gửi `Accept: text/event-stream` (lỗi trước stream vẫn trả JSON `application/problem+json`).
- **Input:**

```json
{ "content": "I go usually hiking on weekends." }
```

| Trường | Bắt buộc | Ràng buộc |
| --- | --- | --- |
| `content` | có | 1–500 ký tự, không toàn khoảng trắng; backend bỏ khoảng trắng hai đầu |

- **Lỗi trước khi mở stream** (HTTP lỗi bình thường, JSON `ProblemDetail`, chưa trừ lượt hoặc đã hoàn):
  - `400 VALIDATION_ERROR`: `errors.content` là `NotBlank` hoặc `Size` (> 500 ký tự); JSON hỏng thì không có `errors`.
  - `404 NOT_FOUND`: hội thoại không tồn tại, của người khác, `id` không phải UUID, hoặc tính năng Chat đang tắt.
  - `422 CONVERSATION_FULL`: hội thoại không còn chỗ cho cặp tin mới (`messageCount + 2 > 100`, Q32). FE: "Hội thoại đã đủ 100 tin, hãy bắt đầu hội thoại mới."
  - `503 AI_DISABLED`: chi phí AI hôm nay đã chạm trần, hoặc AI không được cấu hình. Chưa trừ lượt.
  - `503 AI_CAPACITY_EXHAUSTED`: máy chủ đang chạy đủ số stream cùng lúc tối đa (`vocasmart.chat.max-concurrent-streams`, mặc định 20). Chưa trừ lượt. FE: "Tạm hết lượt, quay lại sau".
  - `429 AI_QUOTA_EXCEEDED`: đã dùng đủ 100 lượt chat hôm nay.
  - `401 UNAUTHENTICATED`, `403 CSRF_INVALID`.
- **Output `200`** (`Content-Type: text/event-stream;charset=UTF-8`, `Cache-Control: no-store`, `X-Accel-Buffering: no`, không có `Content-Length`): các event, mỗi event có `event:` và một dòng `data:` là JSON. Thứ tự: `ready` → `delta`… → `correction` (chỉ khi câu có lỗi) → `suggestions` → `done`, hoặc dừng ở `error`.

| Event | `data` | Ý nghĩa |
| --- | --- | --- |
| `ready` | `{}` | Gửi ngay khi qua kiểm tra (trước khi gọi AI), để request có byte đầu tiên sớm, tránh timeout 120 giây chờ byte đầu của Vercel rewrite |
| `delta` | `{"text":"..."}` | Một đoạn chữ của câu trả lời, nhiều lần. Không bao giờ chứa khối `<suggestions>`, `<correction>`, `<memo>` hay một phần của thẻ (backend giữ phần đuôi có thể là đầu thẻ cho tới khi chắc chắn). Hiển thị dạng văn bản thuần |
| `correction` | `{"correction":{"corrected":"...","explanation":"..."}}` | Chỉ gửi khi câu tiếng Anh của người dùng có lỗi ngữ pháp, chính tả hay dùng từ (Q57); không gửi khi câu đúng hoặc khối của AI hỏng. Gửi sau khi đã lưu, trước `suggestions`. Cùng dạng với `ChatMessageResponse.correction` của tin `USER` vừa lưu. FE hiện ô *Sửa lỗi câu* dưới tin của người dùng |
| `suggestions` | `{"suggestions":[{"en":"...","vi":"..."}]}` | Tối đa 3 gợi ý; mảng rỗng khi AI không trả hoặc khối bị hỏng (câu trả lời vẫn được lưu). Gửi sau khi đã lưu |
| `done` | `{"remainingToday":97}` | Kết thúc thành công, đã lưu. `remainingToday` là số lượt chat còn lại hôm nay (`limit - used`) |
| `error` | `{"code":"AI_UNAVAILABLE","message":"..."}` | Kết thúc lỗi, KHÔNG lưu gì và đã hoàn lượt (hoàn xong rồi mới gửi event này, nên Gửi lại ngay không bị tính hai lần). `code` là `AI_UNAVAILABLE` (nhà cung cấp lỗi, timeout, câu trả lời rỗng, lưu lỗi), `AI_CAPACITY_EXHAUSTED` (mọi nhà cung cấp tạm hết lượt), `AI_DISABLED`, `CONVERSATION_FULL` (hội thoại đầy giữa lúc đang stream) hoặc `NOT_FOUND` (hội thoại bị xóa giữa lúc đang stream). `message` là câu tiếng Việt tham khảo, FE chọn câu theo `code` |

Ví dụ luồng:

```
event:ready
data:{}

event:delta
data:{"text":"That sounds "}

event:delta
data:{"text":"great! What do you do?\n"}

event:correction
data:{"correction":{"corrected":"I usually go hiking on weekends.","explanation":"Usually đứng trước động từ thường."}}

event:suggestions
data:{"suggestions":[{"en":"I read books.","vi":"Tôi đọc sách."},{"en":"I go hiking.","vi":"Tôi đi leo núi."}]}

event:done
data:{"remainingToday":97}
```

- **Hủy và timeout:** người dùng rời trang (client đóng kết nối) thì lời gọi tới nhà cung cấp bị hủy, không lưu gì và lượt được hoàn. Việc ngắt kết nối chỉ phát hiện được khi server ghi: sau `ready`, nếu AI chưa trả chữ nào thì lời gọi chạy tiếp tới khi có `delta` đầu tiên (tối đa 10 giây mỗi mục của chuỗi, 30 giây cả chuỗi) hoặc hết giờ stream. Một stream tối đa 60 giây (`vocasmart.chat.stream-timeout`); hết giờ ⇒ `error` `AI_UNAVAILABLE`, hủy lời gọi, hoàn lượt.
- **Lỗi của nhà cung cấp:** vì stream đã mở (HTTP 200), mọi lỗi từ lúc có `ready` đều đi qua event `error`, kể cả khi hết chuỗi nhà cung cấp trước `delta` đầu. Chỉ chuyển nhà cung cấp trước `delta` đầu tiên (kiến trúc 8.6). Chi phí (token) vẫn được ghi khi AI trả lời xong nhưng không lưu được.
- **Thứ tự `error` và `done`:** FE coi stream kết thúc đúng khi nhận `done`; stream đóng mà không có `done` hay `error` (mất kết nối) là lỗi, tin chưa chắc đã lưu: tải lại hội thoại (mục 11.3) để biết.

---

## 12. Nhập bài học (`/imports`, Phase 9)

Nhập một buổi học do gia sư AI (Mistral) xuất ra, định dạng `vocasmart-import` v1 (PRD 4.11, kiến trúc mục 5.3a, 7.8, Q60; đặc tả file: `docs/specs/SPEC-day-lessons-import.md`). Mỗi chủ đề từ vựng thành một danh mục (dùng danh mục cùng tên nếu đã có); từ và cấu trúc gắn với buổi học (`lesson`) và lần nhập (`import_batch`).

Body chung của 12.1 và 12.2 (`ImportRequest`):

| Trường | Kiểu | Mô tả |
| --- | --- | --- |
| `content` | string, bắt buộc, ≤ 524.288 ký tự | Nội dung dán nguyên văn; backend tự bỏ khung ```` ```json ```` và chữ ngoài cặp `{ … }` |
| `options.stripMeaningParentheses` | boolean, mặc định `true` | Bỏ phần trong ngoặc ở nghĩa (phần này làm chấm gõ nghĩa sai) |
| `options.updateExistingWords` | boolean, mặc định `false` | Từ đã có trong danh mục: cập nhật nghĩa và ví dụ (không đổi lịch ôn) thay vì bỏ qua |
| `options.topicCategories` | object `{ "<tên chủ đề>": "<categoryId>" }` | Nhập chủ đề vào danh mục có sẵn thay cho danh mục cùng tên. Danh mục của người khác ⇒ `404` |

Trạng thái mỗi dòng (`status`): `NEW` (sẽ tạo), `WARNING` (sẽ tạo, có lưu ý), `DUPLICATE` (đã có: bỏ qua, hoặc cập nhật nếu `updateExistingWords`; cấu trúc trùng một trong 12 thì thì liên kết buổi với thì đó), `ERROR` (không nhập). `issues[]` là `{ code, field }`; mã (`ImportIssueCode`) do frontend đổi thành câu tiếng Việt: lỗi cả file `NOT_JSON`, `FORMAT_INVALID`, `VERSION_UNSUPPORTED`, `SESSION_REQUIRED`, `SESSION_OUT_OF_RANGE`, `EMPTY_FILE`, `TOO_MANY_TOPICS`, `TOO_MANY_WORDS`, `TOO_MANY_GRAMMAR`; cảnh báo file `LEGACY_FORMAT`, `DATE_INVALID`, `DATE_RANGE_INVALID`, `SOURCE_TRUNCATED`, `TENSE_UNKNOWN`; chủ đề `TOPIC_NAME_REQUIRED`, `TOPIC_NAME_TOO_LONG`, `TOPIC_DESCRIPTION_TOO_LONG`; dòng `REQUIRED`, `TOO_LONG`, `TOPIC_INVALID`, `DUPLICATE_IN_FILE`, `DUPLICATE_EXISTING`, `DUPLICATE_SYSTEM_TENSE`, `MEANING_HAS_PARENTHESES`, `MEANING_PARENTHESES_REMOVED`, `PART_OF_SPEECH_UNKNOWN`, `TITLE_MISSING_ENGLISH`, `DETAILS_NO_EXAMPLES`, `DETAILS_EXAMPLE_WITHOUT_MEANING`.

### 12.1. `POST /api/v1/imports/preview`: xem trước

- **Mục đích:** kiểm tra, chuẩn hóa và đánh dấu trùng; **không ghi gì**.
- **Màn hình:** Nhập bài học (`/import`), nút *Kiểm tra* và mỗi lần đổi tùy chọn.
- **Cần đăng nhập:** có. Cần CSRF.
- **Output `200`:** `{ fileValid, fileIssues[], session, studiedFrom, studiedTo, source, alreadyImportedAt, lessonExists, topics[], grammar[], tenses[], summary }`.
  - `topics[]`: `{ name, description, issues[], categoryId, categoryName, words[] }`; `categoryId = null` ⇒ sẽ tạo danh mục mới tên `categoryName`.
  - `words[]`: `{ index, status, issues[], term, partOfSpeech, meaning, example, exampleMeaning }` (giá trị đã chuẩn hóa).
  - `grammar[]`: `{ index, status, issues[], title, formula, description, example, details, matchedTense }`.
  - `tenses[]`: tên tiếng Anh các thì hệ thống sẽ liên kết.
  - `summary`: `{ words, grammar, newRows, warningRows, duplicateRows, errorRows, importable, newCategories }`.
  - `alreadyImportedAt`: thời điểm đã nhập đúng file này (so SHA-256 của JSON đã chuẩn hóa), `null` nếu chưa.
  - `fileValid = false` vẫn trả `200`, lý do ở `fileIssues`.
- **Lỗi:** `400 VALIDATION_ERROR` (`content` trống hoặc quá dài), `404 NOT_FOUND` (`topicCategories` trỏ danh mục không có hoặc của người khác), `401`, `403 CSRF_INVALID`.

### 12.2. `POST /api/v1/imports`: nhập

- **Mục đích:** kiểm tra lại từ đầu rồi ghi trong một transaction: tạo hoặc gộp buổi học (`session`), tạo danh mục cho chủ đề chưa có, tạo từ (hộp 0, đến hạn ngay, tính vào ngày học), cập nhật hoặc bỏ qua từ đã có (vẫn gắn vào buổi nếu từ chưa thuộc buổi nào), tạo cấu trúc cá nhân, liên kết thì.
- **Output `201`:** `{ importId, session, wordsCreated, wordsUpdated, grammarCreated, skipped, tensesLinked, exercisesCreated }`. `exercisesCreated`: số bài tập soạn sẵn (trường `exercises`, xem mục 14 và spec Luyện tập) đã thêm vào buổi; câu lỗi bị bỏ qua, câu đã có trong buổi không thêm lại.
- **Lỗi:** `400 IMPORT_INVALID` (lỗi cả file, kèm `issues[]`), `400 VALIDATION_ERROR`, `404 NOT_FOUND`, `422 LIMIT_EXCEEDED` (vượt 5.000 từ, 300 danh mục hoặc 200 cấu trúc; không ghi gì), `401`, `403 CSRF_INVALID`.

### 12.3. `GET /api/v1/imports?page=&size=`: lịch sử nhập

- **Output `200`:** `{ items[], page, size, totalItems, totalPages }`, mới nhất trước; mỗi mục `{ id, session, source, wordsCreated, wordsUpdated, grammarCreated, skipped, createdAt }` (`session = null` khi buổi đã bị xóa). `size` 1–50, mặc định 10.

### 12.4. `DELETE /api/v1/imports/{id}`: hoàn tác

- **Mục đích:** xóa các từ, cấu trúc và bài tập soạn sẵn **do lần nhập này tạo** (từ chỉ được cập nhật thì giữ nguyên nội dung mới), xóa bản ghi lần nhập, và xóa buổi học nếu buổi không còn từ hay cấu trúc nào.
- **Output `200`:** `{ deletedWords, deletedGrammar, lessonDeleted }`.
- **Lỗi:** `404 NOT_FOUND` (không có hoặc của người khác), `401`, `403 CSRF_INVALID`.

---

## 13. Học theo buổi (`/lessons`, Phase 9)

Buổi học tạo khi nhập bài (mục 12), xem lại thành một bài đầy đủ (PRD 4.12, kiến trúc mục 4.5, 5.3a, Q60). Buổi được gọi bằng **số buổi** (`session`, 1–365) trong lộ trình của chính người gọi; số buổi người khác có mà người gọi không có ⇒ `404`.

`LessonSummary`: `{ session, title, studiedFrom, studiedTo, status, wordCount, masteredCount, masteredPercent, dueCount, grammarCount, tenseCount, practiceBestPercent, lastPracticedOn }`. `status`: `NOT_STARTED` (*Chưa học*), `IN_PROGRESS` (*Đang học*), `DONE` (*Đã học*). `masteredPercent` = từ hộp ≥ 3 / tổng số từ, làm tròn xuống; `dueCount` = số từ của buổi đến hạn hôm nay. `practiceBestPercent`: điểm luyện tập cao nhất 0–100 (`null` ⇒ chưa làm xong bộ nào); `lastPracticedOn`: ngày làm xong bộ luyện tập gần nhất `YYYY-MM-DD` theo múi giờ người dùng, `null` nếu chưa có (Q63).

Trạng thái tự đổi (Q63): tạo bộ luyện tập (14.1) hoặc phiên ôn phạm vi `LESSON` có từ (4.2) ⇒ buổi *Chưa học* thành *Đang học*; nộp bộ từ 20 câu đúng từ 80% (14.3) ⇒ *Đã học*. Người học vẫn đổi tay được (13.3).

### 13.1. `GET /api/v1/lessons?status=`: danh sách buổi

- **Màn hình:** Bài học (`/lessons`), thẻ *Lộ trình* và thẻ *Hôm nay học gì* ở Tổng quan.
- **Output `200`:** `{ items[], counts: { all, notStarted, inProgress, done }, roadmap: { current, currentTitle, next, done, imported, total, resume, resumeTitle } }`. `items` theo số buổi tăng dần, lọc theo `status` nếu có; `counts` luôn tính trên mọi buổi. `roadmap.current`: buổi lớn nhất chưa *Đã học* (mọi buổi đã học ⇒ buổi lớn nhất; chưa nhập buổi nào ⇒ `null`); `roadmap.next`: buổi lớn nhất đã nhập + 1 (`1` khi chưa có buổi nào, `null` khi đã tới buổi cuối); `roadmap.total`: cấu hình `vocasmart.lessons.roadmap-sessions` (90); `roadmap.resume`: buổi cho nút *Học tiếp* ở thẻ *Hôm nay học gì* (Q63), là buổi nhỏ nhất *Đang học*, không có thì buổi nhỏ nhất *Chưa học*, `null` khi mọi buổi đã học hoặc chưa nhập buổi nào.
- **Lỗi:** `400 VALIDATION_ERROR` (`status` sai giá trị), `401`.

### 13.2. `GET /api/v1/lessons/{session}`: chi tiết buổi

- **Output `200`:** `{ lessonId, lesson: LessonSummary, prevSession, nextSession, topics[], grammar[], tenses[] }`. `lessonId` dùng cho phạm vi ôn `LESSON` (mục 4.2).
  - `topics[]`: `{ categoryId, categoryName, words[] }`, mỗi danh mục một khối theo thứ tự từ được nhập; `words[]` là `WordResponse` (mục 3).
  - `grammar[]`: cấu trúc cá nhân của buổi, dạng `GrammarTopicResponse` **có** `details`.
  - `tenses[]`: thì hệ thống liên kết với buổi, dạng `GrammarTopicResponse` (không có `details`, mở `/grammar/{id}` để xem bài).
  - `prevSession`, `nextSession`: buổi đã nhập gần nhất trước/sau, `null` nếu không có.
- **Lỗi:** `404 NOT_FOUND` (chưa nhập buổi này), `400 VALIDATION_ERROR` (`session` ngoài 1–365), `401`.

### 13.3. `PUT /api/v1/lessons/{session}/status`: đổi trạng thái buổi

- **Input:** `{ "status": "IN_PROGRESS" }`. **Output `200`:** `LessonSummary`.
- **Lỗi:** `400 VALIDATION_ERROR`, `404 NOT_FOUND`, `401`, `403 CSRF_INVALID`.

### 13.4. `DELETE /api/v1/lessons/{session}`: xóa buổi

- **Mục đích:** xóa buổi khỏi lộ trình; **từ và cấu trúc giữ nguyên** (vẫn ôn, tìm kiếm được), liên kết thì bị xóa theo. Muốn xóa cả từ thì hoàn tác lần nhập (mục 12.4).
- **Output:** `204`. **Lỗi:** `404 NOT_FOUND`, `401`, `403 CSRF_INVALID`.

## 14. Luyện tập theo buổi (`/lessons/{session}/practice`)

Bộ câu luyện tập trên nội dung của **một buổi** (spec `docs/specs/SPEC-lesson-practice.md`): từ của buổi, câu ví dụ ngữ pháp và bài tập soạn sẵn (trường `exercises` của file nhập). Không lưu phiên: bộ câu sinh lại được từ `seed` và dữ liệu của buổi (thứ tự cố định), nên server chấm mà không cần bảng phiên. Luyện tập **không** đổi hộp Leitner, `next_review_at`, streak hay mục tiêu ngày; chỉ đổi trạng thái buổi và điểm luyện tập của buổi (Q63, mục 13).

Chín dạng câu (`type`), xếp từ dễ tới khó trong bộ:

- Trắc nghiệm theo từ (cần ít nhất 4 từ khác nhau): `MEANING` (cho từ, chọn nghĩa), `LISTEN` (nghe từ, chọn nghĩa; `prompt` là từ, giao diện ẩn tới khi trả lời), `TERM` (cho nghĩa, chọn từ), `CLOZE` (câu ví dụ có chỗ trống `___`, chọn từ).
- Bài soạn sẵn: `PART5` (`prompt` là câu có chỗ trống), `PART2` (`prompt` là câu hỏi để giọng đọc trình duyệt đọc, giao diện ẩn tới khi trả lời). 2–4 phương án.
- Gõ: `SPELL` (`prompt` là nghĩa, gõ từ), `DICTATION` (`prompt` là từ để đọc, giao diện ẩn; gõ lại từ). `hint` là chữ cái đầu và số chữ cái (`c________`).
- Xếp câu: `ORDER` (`prompt` là nghĩa câu, có thể `null`; `tokens` là các mảnh đã xáo).

### 14.1. `POST /api/v1/lessons/{session}/practice`: tạo bộ câu

- **Màn hình:** Luyện tập buổi học (`/lessons/:session/practice`).
- **Input:** `{ "count": 50 }` (1–120, thiếu ⇒ 20; body có thể rỗng).
- **Tác dụng phụ:** buổi *Chưa học* thành *Đang học* (Q63).
- **Output `200`:** `{ session, seed, count, wordCount, exerciseCount, questions[] }`, mỗi câu `{ index, type, wordId, prompt, hint, options[], tokens[] }` (**không có đáp án**). `wordId` là từ của câu, `null` với `ORDER`, `PART5`, `PART2`; `options` rỗng với dạng gõ và xếp câu; `tokens` chỉ có ở `ORDER`. Buổi ít dữ liệu ⇒ bộ ngắn hơn `count`; buổi không có từ, câu ví dụ hay bài tập ⇒ `questions` rỗng.
- **Lỗi:** `400 VALIDATION_ERROR` (`count` ngoài 1–120, `session` ngoài 1–365), `404 NOT_FOUND` (chưa nhập buổi này hoặc buổi của người khác), `401`, `403 CSRF_INVALID`.

### 14.2. `POST /api/v1/lessons/{session}/practice/check`: chấm một câu

- **Input:** `{ "seed": 123456, "count": 50, "index": 3, "choice": 1 }` cho dạng trắc nghiệm, hoặc `{ "seed": 123456, "count": 50, "index": 40, "answer": "deduction" }` cho dạng gõ và xếp câu (`answer` tối đa 500 ký tự; câu đã xếp nối các mảnh bằng dấu cách). `seed`, `count` lấy từ 14.1; `index` 0–119; `choice` 0–3. Không gửi `choice` lẫn `answer` (bỏ qua) ⇒ chấm sai.
- **Chấm gõ:** không phân biệt hoa thường, khoảng trắng thừa, dấu gạch nối, nháy cong. `SPELL` nhận cả từ cùng nghĩa trong buổi.
- **Output `200`:** `{ index, correct, answer, answerText, term, meaning, example, exampleMeaning, explanation }`: `answer` là chỉ số phương án đúng (`null` với dạng gõ, xếp câu), `answerText` là đáp án dạng chữ. Câu theo từ có `term`, `meaning`, `example`, `exampleMeaning` của từ (`explanation` `null`); `ORDER` có `meaning` là nghĩa câu; `PART5`, `PART2` có `explanation` (lời giải trong file, có thể `null`). Trường không áp dụng là `null`.
- **Lỗi:** `404 NOT_FOUND` (buổi không có, của người khác, hoặc `index` không còn trong bộ vì dữ liệu của buổi đã thay đổi: client tạo bộ mới), `400 VALIDATION_ERROR`, `401`, `403 CSRF_INVALID`.

### 14.3. `POST /api/v1/lessons/{session}/practice/finish`: nộp bộ câu đã làm xong (Q63)

- **Màn hình:** màn kết quả của Luyện tập buổi học (gọi một lần khi tới màn kết quả; lỗi thì có nút *Lưu lại*).
- **Input:** `{ "seed": 123456, "count": 50, "answers": [ { "index": 0, "choice": 1 }, { "index": 40, "answer": "deduction" } ] }`. Mỗi câu trả lời theo quy ước của 14.2; câu không có trong `answers` hoặc không có `choice` lẫn `answer` là bỏ qua (sai). `answers` tối đa 120 phần tử; `index` trùng thì lấy phần tử sau; `index` ngoài bộ bị bỏ qua.
- **Xử lý:** server sinh lại bộ câu, chấm lại mọi câu (không tin điểm của client), ghi `practiceBestPercent` (giữ điểm cao nhất) và ngày luyện tập. Bộ có **từ 20 câu** và đúng **từ 80%** ⇒ buổi thành *Đã học*. Điểm thấp hơn không hạ trạng thái.
- **Output `200`:** `{ correct, total, percent, passed, status, statusChanged }`: `total` là số câu thật của bộ (có thể ít hơn `count`), `percent` = `correct * 100 / total` làm tròn xuống, `passed` đạt ngưỡng trên, `status` trạng thái buổi sau khi ghi, `statusChanged` `true` nếu lần nộp này chuyển buổi sang *Đã học*.
- **Lỗi:** `400 VALIDATION_ERROR` (`count` ngoài 1–120, `answers` thiếu hoặc quá 120 phần tử, `index` ngoài 0–119, `choice` ngoài 0–3), `404 NOT_FOUND` (buổi không có hoặc của người khác), `401`, `403 CSRF_INVALID`.

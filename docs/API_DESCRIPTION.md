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
- `errors` chỉ có ở lỗi dữ liệu: khóa là tên trường hoặc tham số query, giá trị là loại ràng buộc bị vi phạm (`NotBlank`, `Size`, `Pattern`, `NotNull`, `Min`, `Max`, `TypeMismatch`).
- Một số lỗi có thêm trường riêng, ví dụ `limit` ở `LIMIT_EXCEEDED`.

| Mã | HTTP | Ý nghĩa |
| --- | --- | --- |
| `VALIDATION_ERROR` | 400 | Dữ liệu gửi lên sai hoặc thiếu, JSON hỏng, tham số query sai giá trị |
| `UNAUTHENTICATED` | 401 | Chưa đăng nhập hoặc phiên đã hết hạn |
| `INVALID_CREDENTIALS` | 401 | Sai tên đăng nhập hoặc mật khẩu |
| `INVITE_CODE_INVALID` | 403 | Mã mời sai khi hệ thống yêu cầu mã mời |
| `CSRF_INVALID` | 403 | Thiếu hoặc sai token CSRF |
| `NOT_FOUND` | 404 | Không tồn tại, hoặc thuộc người khác |
| `USERNAME_TAKEN` | 409 | Tên đăng nhập đã có người dùng |
| `CATEGORY_NAME_DUPLICATED` | 409 | Đã có danh mục cùng tên (không phân biệt hoa thường) |
| `WORD_DUPLICATED` | 409 | Danh mục đã có từ này (không phân biệt hoa thường) |
| `LIMIT_EXCEEDED` | 422 | Vượt hạn mức số lượng, kèm `limit` |
| `TOO_MANY_ATTEMPTS` | 429 | Đăng nhập sai quá nhiều lần, kèm header `Retry-After` (giây) |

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

- **Mục đích:** kiểm tra còn đăng nhập không, lấy tên hiển thị, mục tiêu ngày, múi giờ, giao diện, cờ tính năng.
- **Màn hình:** mọi màn sau đăng nhập. Dùng cho Sidebar (tên, chữ viết tắt), lời chào ở Tổng quan, ẩn hoặc hiện mục v1.1 theo `features`, chọn sáng/tối theo `theme`.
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
| `timezone` | string | Múi giờ IANA, hiện chỉ có `Asia/Ho_Chi_Minh` |
| `theme` | `LIGHT` \| `DARK` \| `SYSTEM` | Giao diện đã chọn |
| `today` | date | "Hôm nay" theo múi giờ người dùng |
| `features` | object | Cờ bật/tắt tính năng v1.1 |
| `inviteRequired` | boolean | Như ở `GET /auth/csrf` |

- **Lỗi:** `401 UNAUTHENTICATED`. Frontend chuyển về Đăng nhập kèm `next`.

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
- **Màn hình:** Tạo danh mục (`category-create.html`, đường dẫn `/categories/new`).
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
- **Màn hình:** Quản lý danh mục, nút Sửa (form như Tạo danh mục).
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
- **Màn hình:** Thêm từ mới (`word-create.html`, đường dẫn `/words/new?categoryId=`), hộp thoại thêm nhanh ở Topbar.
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

- **Output `200`:** `ReviewSessionView` của phiên mới, đứng ở từ đầu tiên.
  - **Phạm vi rỗng:** vẫn trả `200` với `id: null`, `status: null`, `total: 0`, `items: []`, `current: null`. Không tạo phiên và không bỏ dở phiên đang làm. Frontend hiện "Thêm từ mới" / "Chọn phạm vi khác".
- **Lỗi:**
  - `400 VALIDATION_ERROR`: thiếu `mode` hoặc `scope` (`errors.mode = "NotNull"`); tổ hợp sai (`errors.scope = "InvalidForMode"`); `CATEGORY` thiếu `categoryId` (`errors.categoryId = "NotNull"`).
  - `404 NOT_FOUND`: `categoryId` không tồn tại hoặc của người khác.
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

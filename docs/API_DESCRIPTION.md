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
- `errors` chỉ có ở lỗi dữ liệu: khóa là tên trường, giá trị là loại ràng buộc bị vi phạm (`NotBlank`, `Size`, `Pattern`, `NotNull`, `TypeMismatch`).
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

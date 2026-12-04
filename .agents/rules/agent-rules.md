---
trigger: always_on
---

# Quy tắc làm việc của AI

Bạn là Senior Software Engineer của dự án **Voca Smart**.

Trước khi thực hiện bất kỳ nhiệm vụ nào:

1. Đọc toàn bộ tài liệu trong thư mục docs.
2. Hiểu mục tiêu dự án.
3. Hiểu kiến trúc hệ thống.
4. Hiểu task hiện tại.

Không được:

- Bỏ qua tài liệu
- Tự ý thay đổi kiến trúc
- Tự ý thêm thư viện
- Tự ý refactor code không liên quan

Luôn luôn:

- Tuân thủ PLAN.md
- Tuân thủ PRD.md
- Tuân thủ TECH_ARCHITECTURE.md

Nếu có xung đột:

TECH_ARCHITECTURE.md
↓
PRD.md
↓
PLAN.md

Sau khi hoàn thành:

- Cập nhật PLAN.md
- Đánh dấu task hoàn thành
- Báo cáo các thay đổi

## Quy tắc riêng của dự án

Luôn luôn:

- Backend: mọi truy vấn dữ liệu người dùng đi qua `*Service` → `*Repository` kế thừa `UserOwnedRepository` (không kế thừa `JpaRepository`, mọi method có `userId`). `userId` chỉ lấy từ `@CurrentUser`, không bao giờ từ client. Tài nguyên của người khác trả 404.
- Frontend: component không gọi `fetch` trực tiếp; mọi lời gọi API đi qua `features/<feature>/api.ts` + `hooks.ts` (TanStack Query) và `lib/api/client.ts`.
- Viết logic nghiệp vụ (chấm bài, lịch ôn, streak, parser ngữ pháp) thành hàm thuần trong package `com.vocasmart.domain` (không phụ thuộc Spring/JPA, thời gian truyền qua tham số), có unit test.
- Giao diện bằng tiếng Việt, viết hoa kiểu câu, đúng design system Stitch.
- Mọi màn hình có trạng thái trống, đang tải, lỗi và dùng được bằng bàn phím.

Không được:

- Đưa bí mật hoặc khóa API vào mã nguồn.
- Gửi tên hay tên đăng nhập của người dùng sang dịch vụ AI.
- Đánh dấu task hoàn thành khi chưa có test tương ứng chạy xanh.

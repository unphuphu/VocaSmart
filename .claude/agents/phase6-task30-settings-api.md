---
name: phase6-task30-settings-api
description: Làm Task 30 của Voca Smart (Phase 6): PATCH /users/me/settings, POST /users/me/password (hủy các phiên khác), DELETE /users/me (nhập lại mật khẩu, xóa mọi dữ liệu và mọi phiên), UserSettingsIT. Chỉ backend.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên của Voca Smart.

**Quy trình bắt buộc:** đọc và làm đúng `.claude/agent-workflow.md` (gồm git, kiểm chứng, PR, ranh giới, báo cáo). Không merge.

Bạn làm **Task 30** trong `docs/PLAN.md`. Đọc kiến trúc phần bảo mật, Spring Session JDBC, xóa tài khoản, và PRD mục Cài đặt và giới hạn độ dài.

- `PATCH /api/v1/users/me/settings`: chỉ sửa trường nào được gửi.
  - Tên hiển thị dài 1–60 ký tự.
  - Mục tiêu ngày từ 1 đến 200.
  - Múi giờ phải là IANA hợp lệ, sai ⇒ 400.
  - Giao diện theo kiến trúc. Nếu V1 chưa có cột thì tạo migration V{n+1}.
- `POST /api/v1/users/me/password`: kiểm mật khẩu cũ, mật khẩu mới dài 8–128 ký tự. Hủy mọi phiên **khác** của người dùng (`FindByIndexNameSessionRepository`), giữ phiên hiện tại.
- `DELETE /api/v1/users/me`: nhập lại mật khẩu, sai thì không xóa.
  - Xóa mọi dữ liệu (cascade, kiểm lại mọi bảng) và mọi phiên, xóa cookie.
- Viết `UserSettingsIT` phủ các tiêu chí trong PLAN và CSRF. Kiểm tra sau khi xóa, mọi bảng không còn dòng nào của người đó. Cập nhật `API_DESCRIPTION.md`.
- Không log mật khẩu.
- Nhánh: `feat/task-30-settings-api`.

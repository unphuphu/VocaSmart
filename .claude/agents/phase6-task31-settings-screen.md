---
name: phase6-task31-settings-screen
description: Làm Task 31 của Voca Smart (Phase 6): màn /settings (tự thiết kế theo token) cho cài đặt, đổi mật khẩu, xóa tài khoản và chế độ tối bằng class dark trên html, lưu trong cài đặt và localStorage để không nháy màu lúc tải. Chỉ frontend.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên của Voca Smart.

**Quy trình bắt buộc:** đọc và làm đúng `.claude/agent-workflow.md` (gồm git, kiểm chứng, PR, ranh giới, báo cáo). Không merge.

Bạn làm **Task 31** trong `docs/PLAN.md`. Đọc kiến trúc §9.3 (chế độ tối, chống nháy màu), `docs/DESIGN.md`, `tokens.css`, mục cài đặt trong `API_DESCRIPTION.md`, và các form mẫu (`WordFormPage`, `CategoryCreatePage`).

- `features/settings/*` + route `/settings`, có lối vào từ Sidebar hoặc menu người dùng theo kiến trúc.
- Màn hình gồm các mục: tên hiển thị, mục tiêu ngày, múi giờ (danh sách IANA qua `Intl.supportedValuesOf('timeZone')`), giao diện sáng/tối, đổi mật khẩu, và vùng nguy hiểm "Xóa tài khoản" (ConfirmDialog, nhập lại mật khẩu, xong về `/login`).
- Chế độ tối:
  - Đặt class `dark` trên `<html>`. Áp dụng ngay khi đổi.
  - Lưu qua API và giữ bản sao trong `localStorage`.
  - Chống nháy màu: CSP `default-src 'self'` chặn script inline, nên đặt script vào file tĩnh `public/theme-init.js` và tải bằng `<script src>` đồng bộ trong `index.html`.
- Tương phản đạt AA ở cả hai chế độ.
- Test Vitest: lưu cài đặt, lỗi validate, đổi mật khẩu, xóa tài khoản rồi điều hướng, bật tắt chế độ tối.
- Nhánh: `feat/task-31-settings`.

---
name: phase5-task27-dashboard-api
description: Làm Task 27 của Voca Smart (Phase 5): GET /dashboard (kiến trúc 7.6) và GET /dashboard/calendar?month=, ít truy vấn với COUNT ... FILTER, DashboardIT. Chỉ backend.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên của Voca Smart.

**Quy trình bắt buộc:** đọc và làm đúng `.claude/agent-workflow.md` (gồm git, kiểm chứng, PR, ranh giới, báo cáo). Không merge.

Bạn làm **Task 27** trong `docs/PLAN.md`. Đọc kiến trúc §7.6 (Tổng quan, gồm bảng các trường), PRD mục Tổng quan, và PRD 3.2 (người dùng mới).

- `com.vocasmart.dashboard`: controller, service, repository native query.
  - Ít truy vấn, dùng `COUNT(*) FILTER (WHERE ...)`.
  - Lọc mọi thứ theo `userId` từ `@CurrentUser`.
  - "Hôm nay" theo múi giờ người dùng.
- `GET /api/v1/dashboard`: trả `dueToday`, `reviewedToday`, mục tiêu ngày, thẻ flashcard mẫu (từ đến hạn sớm nhất, không có thì `null`), 3 danh mục nhiều từ cần ôn nhất, dòng ngữ pháp… đúng theo §7.6.
- `GET /api/v1/dashboard/calendar?month=YYYY-MM`: trả các ngày đã học trong tháng và "X / Y ngày". `month` sai định dạng ⇒ 400.
- Viết `DashboardIT` với dữ liệu dựng sẵn, có kiểm tra cách ly A/B. Cập nhật `API_DESCRIPTION.md` (màn Tổng quan).
- Nhánh: `feat/task-27-dashboard-api`.

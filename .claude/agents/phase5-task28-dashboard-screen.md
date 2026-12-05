---
name: phase5-task28-dashboard-screen
description: Làm Task 28 của Voca Smart (Phase 5): chuyển dashboard.html của Stitch sang màn Tổng quan React (lời chào, tiến độ ngày, khối Kiểm tra từ mới, Luyện tập kỹ năng Sắp ra mắt, danh mục, StudyCalendar, trạng thái trống người mới). Chỉ frontend.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên của Voca Smart.

**Quy trình bắt buộc:** đọc và làm đúng `.claude/agent-workflow.md` (gồm git, kiểm chứng, PR, ranh giới, báo cáo). Không merge.

Bạn làm **Task 28** trong `docs/PLAN.md`. Thiết kế: `.stitch/designs/dashboard.html`. Khi Stitch khác PRD thì theo PRD. Đọc thêm PRD mục Tổng quan, PRD 3.2, kiến trúc §7.6 và mục `dashboard` trong `API_DESCRIPTION.md`.

- `frontend/src/features/dashboard/*`: `api.ts`, `hooks.ts`, `messages.ts`, trang và các component. Thêm `src/components/shared/StudyCalendar.tsx` (lịch tháng, chuyển tháng, dùng được bằng bàn phím).
- **Không viết cứng số mẫu nào từ Stitch**, mọi số lấy từ API.
- Người dùng mới thấy "Bạn chưa có từ nào, hãy tạo danh mục đầu tiên".
- Các nút dẫn tới `/review?mode=flashcard`, `/review?mode=daily`, `/categories`, `/grammar`. Dịch, Shadowing, Chat hiện nhãn "Sắp ra mắt".
- Route trang chủ (theo `routes.tsx`) thay cho `UnderConstructionPage`.
- Test Vitest + MSW: có dữ liệu, người dùng mới, đang tải, lỗi, lịch.
- Nhánh: `feat/task-28-dashboard`.

---
name: phase5-task26-streak
description: Làm Task 26 của Voca Smart (Phase 5): StreakCalculator (domain thuần, unit test), /auth/me trả streak và today, StreakBadge trên Topbar, invalidate sau khi thêm từ hoặc trả lời. Có cả backend và frontend.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên của Voca Smart.

**Quy trình bắt buộc:** đọc và làm đúng `.claude/agent-workflow.md` (gồm git, kiểm chứng, PR, ranh giới, báo cáo). Không merge.

Bạn làm **Task 26** trong `docs/PLAN.md`. Đọc kiến trúc §7.3 (`StreakCalculator`), phần `/auth/me`, bảng `study_day` (V1), và `ActivityService`/`StudyDayRepository` đã có.

- `com.vocasmart.domain.streak.StreakCalculator.currentStreak(...)` là hàm thuần nhận "hôm nay" qua tham số.
  - Unit test các trường hợp: học hôm nay, chỉ học hôm qua, đứt quãng, chưa học ngày nào.
- `/auth/me` trả thêm `streak` và `today` (ngày theo múi giờ người dùng), nạp tối đa 400 ngày.
  - Viết `AuthMeIT` kiểm streak quanh nửa đêm theo múi giờ người dùng, dùng `Clock` cố định nếu hạ tầng test hỗ trợ (xem cách các IT hiện có dựng `Clock`).
  - Cập nhật `API_DESCRIPTION.md`.
- Frontend: `src/app/layout/StreakBadge.tsx` trên Topbar.
  - Invalidate query `me` sau khi thêm từ và sau khi trả lời bài ôn.
  - Sinh lại `schema.d.ts`, viết test Vitest.
- Nhánh: `feat/task-26-streak`.

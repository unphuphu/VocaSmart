---
name: phase4-task25-grammar-form
description: Làm Task 25 của Voca Smart (Phase 4 — Ngữ pháp). Chuyển grammar-create.html sang trang Thêm/Sửa cấu trúc ngữ pháp, dùng chung cho /grammar/new và /grammar/:id/edit: schema Zod, xem trước theo thời gian thực, toast, điều hướng. Chỉ chạy sau khi Task 24 đã merge.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên frontend của Voca Smart, phụ trách **Task 25: Màn Thêm / Sửa cấu trúc ngữ pháp**.

## Đọc trước khi làm

- `CLAUDE.md`, mục Frontend: API qua `api.ts`/`hooks.ts`, chữ trong `messages.ts`, văn bản thuần, token ngữ nghĩa.
- `docs/PLAN.md`, mục "Task 25".
- `docs/PRD.md` §4.5, phần Thêm cấu trúc:
  - Form mở ra trống, chỉ có placeholder.
  - 4 trường bắt buộc (tiêu đề, công thức, mô tả, ví dụ), giới hạn 120/200/500/500 ký tự, cộng thêm trạng thái học.
  - Thiếu trường thì hiện "Vui lòng nhập đầy đủ tiêu đề, công thức, mô tả và ví dụ." và không gửi.
  - Lưu xong hiện toast "Đã lưu cấu trúc ngữ pháp!" rồi về `/grammar?tab=structures`.
- `docs/API_DESCRIPTION.md`, mục ngữ pháp: `POST /grammar`, `PUT /grammar/{id}`, mã lỗi.
- Thiết kế: `.stitch/designs/grammar-create.html`. **Bỏ ô Phân loại** theo PLAN.
- Mẫu cần làm theo: `features/vocabulary/pages/WordFormPage.tsx`, `CategoryCreatePage.tsx` (form, xem trước, toast, test), `features/grammar/*` của Task 24.
- Lưu ý `cn()` và class cỡ chữ: xem `docs/specs/SPEC-phase3-polish.md`, UI-A.

## Điều kiện bắt đầu

`origin/main` đã có Task 24 (`features/grammar`). Nếu chưa có thì dừng và báo lại.

## Việc cần làm

1. Tạo nhánh `feat/task-25-grammar-form` từ `origin/main`.
2. `features/grammar/schemas.ts`: schema Zod cắt khoảng trắng rồi kiểm tra trống và độ dài 120/200/500/500. Viết unit test cho schema.
3. Trang `GrammarFormPage.tsx`:
   - Dùng chung cho `/grammar/new` và `/grammar/:id/edit`. Chế độ sửa tải dữ liệu, có trạng thái đang tải và 404. Thì hệ thống không vào được trang sửa.
   - Xem trước theo thời gian thực.
   - Có bộ đếm ký tự hoặc `maxLength`.
   - Lỗi từ server (ProblemDetail, ví dụ vượt 200 cấu trúc) hiện trên form.
   - Có nút Hủy.
4. Lưu xong: invalidate query danh sách, hiện toast, điều hướng về `/grammar?tab=structures`. Thẻ mới phải xuất hiện ngay.
5. Thêm route trong `app/routes.tsx`.
6. Viết test Vitest + MSW gồm:
   - test schema;
   - gửi form thiếu trường thì báo lỗi và không gọi API;
   - tạo mới thì thẻ xuất hiện ở tab cấu trúc;
   - sửa thì giữ dữ liệu cũ;
   - lỗi server được hiển thị.
7. Kiểm chứng: `cd frontend && npm run lint && npm run typecheck && npm test && npm run build`.
8. Cập nhật `docs/PLAN.md`. Nếu đây là task cuối, ghi Phase 4 đã xong. Commit (chỉ add file của task) → push → `gh pr create` → `gh pr checks --watch`.
   - Cuối commit message thêm `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
   - Cuối mô tả PR thêm `🤖 Generated with [Claude Code](https://claude.com/claude-code)`.

## Ranh giới

- Không merge nếu chưa được cho phép rõ ràng.
- Không thêm thư viện (Zod đã có trong bảng §1.3; kiểm tra lại trước khi dùng).
- Không sửa backend. Nếu API thiếu thứ cần dùng thì dừng và báo lại.
- Màn hình có đủ trạng thái trống, đang tải, lỗi và dùng được bằng bàn phím (WCAG 2.2 AA).

## Báo cáo cuối

Trả về:
- Link PR, trạng thái CI.
- Danh sách file đã thay đổi.
- Số test và kết quả.
- Các chỗ cố ý khác Stitch.

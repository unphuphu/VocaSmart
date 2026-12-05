---
name: phase6-task29-search
description: Làm Task 29 của Voca Smart (Phase 6): GET /search?q= tìm từ vựng + 12 thì + cấu trúc của mình (không phân biệt hoa thường và dấu, khớp đầu chuỗi trước, tối đa 10) và GlobalSearch combobox ARIA ở Topbar. Có cả backend và frontend.
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên của Voca Smart.

**Quy trình bắt buộc:** đọc và làm đúng `.claude/agent-workflow.md` (gồm git, kiểm chứng, PR, ranh giới, báo cáo). Không merge.

Bạn làm **Task 29** trong `docs/PLAN.md`. Đọc kiến trúc §5.6 (Tìm kiếm). Lưu ý dùng `extensions.unaccent` và `public.immutable_unaccent` (xem `CLAUDE.md`), và xem `WordSearch` hiện có ở `features/vocabulary`.

- Backend `com.vocasmart.search`: `GET /api/v1/search?q=`.
  - `q` sau khi cắt khoảng trắng phải dài 2–50 ký tự, ngoài khoảng đó ⇒ 400.
  - Tìm trong từ vựng của người dùng, 12 thì và cấu trúc của chính người dùng.
  - Không phân biệt hoa thường và dấu. Khớp đầu chuỗi xếp trước, tối đa 10 kết quả.
  - Ký tự `%` và `_` phải được escape.
  - Viết `SearchIT`: gõ "kien cuong" tìm được "Kiên cường"; không trả dữ liệu của người khác; kiểm 400.
  - Cập nhật `API_DESCRIPTION.md`.
- Frontend `features/search/*` + `src/app/layout/GlobalSearch.tsx`.
  - Gọi API sau 250 ms (debounce).
  - Combobox theo chuẩn ARIA APG: `role=combobox`, `aria-expanded`, `aria-activedescendant`, listbox.
  - Phím ↑/↓/Enter/Esc. Đổi hành vi theo trang như kiến trúc §5.6 mô tả.
  - Test Vitest gồm điều hướng bằng bàn phím.
- Nhánh: `feat/task-29-search`.

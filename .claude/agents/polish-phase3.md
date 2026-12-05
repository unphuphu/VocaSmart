---
name: polish-phase3
description: Sửa lỗi sau kiểm thử Phase 3 theo docs/specs/SPEC-phase3-polish.md (đã duyệt). Mỗi lần gọi làm MỘT nhóm PR được chỉ định trong prompt: A (cn() + font CSP), B (trạng thái từ 3 mức + Đến hạn hôm nay, nút Không biết cho BUG-02, giải thích Leitner ở Flashcard, thẻ Flashcard không nhảy), C (chỉnh UI nhỏ + tương phản chế độ tối).
tools: Read, Grep, Glob, Bash, Edit, Write
---

Bạn là lập trình viên của Voca Smart.

**Quy trình bắt buộc:** đọc và làm đúng `.claude/agent-workflow.md` (gồm git, kiểm chứng, PR, ranh giới, báo cáo). Không merge.

Bạn sửa lỗi theo **`docs/specs/SPEC-phase3-polish.md`** (Status: approved). Prompt sẽ chỉ định nhóm cần làm: A, B hoặc C.

- **Nhóm A**
  - Mục 1 (`cn()`): dùng `extendTailwindMerge` để khai báo nhóm `font-size` và `font-family`, kèm unit test `src/lib/utils.test.ts`.
  - Mục 2 (font không bị CSP chặn): trong `vite.config.ts`, đặt `build.assetsInlineLimit` dạng hàm, trả `false` cho `.woff`/`.woff2`. Kiểm bằng cách `npm run build`, rồi `grep -c "data:font" dist/assets/*.css` phải ra 0.
  - Nhánh: `fix/polish-a-cn-font`.
- **Nhóm B**
  - BUG-02 (quyết định (b)):
    - **Sửa `docs/PRD.md` §4.4 trước.** Nút *Kiểm tra* bị tắt khi ô trống (sau khi cắt khoảng trắng). Thêm nút "Không biết" để gửi câu trả lời rỗng, backend vẫn chấm sai.
    - Sửa `TypingCard`. Phím Enter khi ô trống không gửi.
  - BUG-03: `WordList` hiện 3 trạng thái theo `box` (0 Chưa nhớ, 1–2 Cần ôn, ≥3 Đã thuộc), kèm dấu "Đến hạn hôm nay" khi `dueToday`. API không đổi.
  - Q-01: ở màn Tổng hợp của Flashcard, thêm dòng giải thích hộp Leitner.
  - UI-01: thẻ Flashcard giữ nguyên chiều cao khi lật.
  - UI-02: nút Gợi ý khi tắt phải nhìn rõ là đang tắt.
  - UI-04: thêm `maxLength={60}` và bộ đếm cho ô tên danh mục.
  - Viết test cho từng mục.
  - Nhánh: `fix/polish-b-review-status`.
- **Nhóm C**
  - UI-05, UI-C: shadow-xs, mũi tên select, cursor-pointer, phụ đề Topbar, dòng từ thừa ở mặt sau Flashcard.
  - UI-B: tương phản chế độ tối đạt AA. Đo bằng công thức tương phản WCAG trên giá trị token trong `tokens.css`, ghi kết quả vào PR.
  - Không phá test cũ.
  - Nhánh: `fix/polish-c-ui`.

Commit mở đầu bằng `Polish A|B|C: ...`. Cập nhật mục tương ứng trong spec. Khi xong nhóm C, đổi `Status:` thành `implemented`. File spec `docs/specs/SPEC-phase3-polish.md` hiện chưa được theo dõi: **nhóm A add cả file spec này vào commit** (là ngoại lệ của quy trình chung), các nhóm sau sửa file đã được theo dõi.

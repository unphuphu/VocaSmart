# Spec Delta: Sửa lỗi sau kiểm thử Phase 3 trên production

Status: implemented (05/12/2026)
Ngày: 05/12/2026

## Mục tiêu

Sửa các lỗi tìm thấy khi kiểm thử production ngày 05/12/2026 (báo cáo kiểm thử thủ công `test_report.md`, lượt kiểm thử tự động bằng Playwright, và rà soát giao diện so với Stitch bằng subagent `ui-stitch-auditor`). Không thêm chức năng mới. Mục tiêu là các màn Phase 1–3 đúng PRD, đúng Stitch và không có lỗi console.

Người dùng: người học dùng desktop ≥ 1280px.

## Hiện trạng và phân loại

Đã đối chiếu từng mục với PRD, kiến trúc và code:

| ID | Nguồn | Kết luận sau khi đối chiếu |
|---|---|---|
| BUG-01 | báo cáo thủ công | **Đã hết.** Lượt Playwright cùng ngày (sau PR #22) vào được `/review/sessions/:id/summary` ở cả chế độ gõ nghĩa và Flashcard. Có thể lúc kiểm thử thủ công bản deploy chưa có Task 21. Chỉ cần kiểm tra lại, không sửa. |
| BUG-02 | báo cáo thủ công | **Đúng PRD hiện tại.** PRD §4.4 ghi "Ô nhập rỗng là sai" và kiến trúc §(chấm bài) mục 3 cũng vậy. Muốn đổi thì phải sửa PRD trước. Xem câu hỏi mở 1. |
| BUG-03 | báo cáo thủ công | **Lỗi thật.** `WordList.tsx:111` hiện "Cần ôn" cho mọi từ chưa đến hộp 3 (`!word.mastered`), kể cả từ chưa đến hạn. Trong khi đó bộ đếm "N từ cần ôn hôm nay" đếm theo `next_review_at`. Hai chữ "Cần ôn" mang hai nghĩa khác nhau. PRD §4.4 có 3 trạng thái (Chưa nhớ / Cần ôn / Đã thuộc) nhưng danh sách từ chỉ dùng 2. |
| Q-01 | báo cáo thủ công | **Đúng PRD.** "Đã thuộc" đưa từ đang ở hộp 0 lên hộp 1, mà hộp 1 hiển thị là "Cần ôn" (bảng Leitner). Mục này cần giải thích trên giao diện, không phải sửa logic. |
| UI-01 | báo cáo thủ công | Lật thẻ làm chiều cao thẻ thay đổi, khiến các nút chấm dịch lên khoảng 30px. |
| UI-02 | báo cáo thủ công | Nút "Gợi ý" khi bị tắt vẫn dùng `opacity-60`, chữ màu primary nên nhìn như vẫn bấm được. |
| UI-03 | báo cáo thủ công | Hộp thoại tạo danh mục chỉ có trường tên, còn trang `/categories/new` có tên, mô tả và xem trước. |
| UI-04 | báo cáo thủ công | Ô tên ở `/categories/new` không có `maxLength`, nên tên dài làm phình thẻ xem trước. PRD §6: tên danh mục 1–60 ký tự. |
| UI-05 | báo cáo thủ công | Icon ở trạng thái trống bị lệch. Nhãn "Sắp ra mắt" làm menu trái chật. |
| TECH-01 | thủ công + Playwright | **Lỗi thật.** Vite nhúng các phần nhỏ (< 4KB) của font JetBrains Mono dưới dạng `data:font/woff2`. CSP (`vercel.json`) chỉ có `default-src 'self'`, nên trình duyệt chặn chúng. Console báo lỗi trên mọi trang. |
| UI-A | rà soát Stitch | **Nguyên nhân gốc lệch cỡ chữ.** `cn()` (`lib/utils.ts`) dùng `twMerge` mặc định. Hàm này coi `text-label-sm`, `text-headline-md`… là màu chữ, nên bỏ chúng đi khi trong cùng chuỗi có `text-primary`/`text-on-*`. Ảnh hưởng ChipGroup, các ô form, StatusBadge, Pagination, ConfirmDialog, TypingCard, nút chấm Flashcard, số liệu và nhãn trạng thái ở màn Tổng hợp. |
| UI-B | Playwright | Ở chế độ tối (`.dark`), chip chế độ, mục menu đang chọn và nút "Bắt đầu" có tương phản thấp. Có thể đây chính là UI-A, hoặc là class màu cố định. Cần đo lại sau khi sửa UI-A. |
| UI-C | rà soát Stitch | Lệch nhỏ: `shadow-sm` của Tailwind v4 đậm hơn Stitch (v3), select hiện mũi tên của hệ điều hành, nút không có `cursor-pointer`, thiếu phụ đề Topbar ở `/categories/new` và `/words/new`, mặt sau Flashcard có thêm dòng từ. |
| UI-D | phát hiện sau nhóm B | **Lỗi thật.** Nền và viền Sidebar dừng ở khoảng 900px khi trang cao hơn khung nhìn (`/grammar` 12 thẻ, `/words/new`): `aside` vừa mang nền vừa `sticky h-screen` nên chỉ cao đúng 100vh. |
| UI-E | phát hiện sau nhóm B | **Lỗi thật, ảnh hưởng mọi icon.** `material-symbols/outlined.css` nạp từ `main.tsx` nằm ngoài cascade layer và đặt `font-size: 24px`; style ngoài layer luôn thắng utility của Tailwind v4, nên `text-[14px]` (StatusBadge), `text-[20px]` (Sidebar)… đều bị bỏ qua, mọi icon hiện 24px. Đây cũng là nguyên nhân chính khiến menu trái chật (UI-05). |

## Hành vi mới

1. **`cn()` giữ cỡ chữ** (UI-A). Dùng `extendTailwindMerge` để khai báo nhóm `font-size` gồm `display-lg, display-lg-mobile, headline-lg, headline-md, title-lg, title-md, body-lg, body-md, label-lg, label-sm, mono-md`, và nhóm `font-family` gồm `display, headline, title, body, label, mono`. Không thêm thư viện, vì `tailwind-merge` đã có sẵn.
2. **Font không bị CSP chặn** (TECH-01). Trong `vite.config.ts`, không nhúng `.woff`/`.woff2` (`build.assetsInlineLimit` dạng hàm, trả `false` cho file font). Giữ nguyên CSP, không thêm `data:` vào `font-src`.
3. **Nhãn trạng thái từ khớp PRD** (BUG-03). Danh sách từ hiện đủ 3 trạng thái theo hộp Leitner: Chưa nhớ (hộp 0), Cần ôn (hộp 1–2), Đã thuộc (hộp ≥ 3). Không đổi API: `WordResponse` đã có sẵn `box` và `dueToday`. Từ đến hạn hôm nay có thêm dấu hiệu nhỏ "Đến hạn hôm nay", để khớp với bộ đếm của danh mục. Xem câu hỏi mở 2.
4. **Giải thích "Đã thuộc" trong Flashcard** (Q-01). Ở màn Tổng hợp của Flashcard thêm một dòng ghi chú: "Đã thuộc" chỉ đưa từ lên một hộp; từ thành Đã thuộc khi lên tới hộp 3. Chữ đặt trong `messages.ts`.
5. **Thẻ Flashcard không đổi chiều cao khi lật** (UI-01). Hai mặt cùng chiều cao tối thiểu, nên các nút chấm không dịch chuyển.
6. **Nút Gợi ý khi bị tắt nhìn rõ là đang tắt** (UI-02): chữ và viền đổi sang `on-surface-variant`/`outline-variant`, bỏ hiệu ứng hover. Thêm `title` hoặc chữ phụ "Từ này chưa có câu ví dụ".
7. **Ô tên danh mục giới hạn 60 ký tự** (UI-04). Thêm `maxLength={60}` ở `/categories/new` và ở hộp thoại, kèm bộ đếm "n/60". Thẻ xem trước tự xuống dòng (`break-words`).
8. **Chỉnh giao diện nhỏ**:
   - Căn giữa icon ở trạng thái trống (UI-05).
   - Nhãn "Sắp ra mắt" không làm chật menu trái (UI-05).
   - Các mục UI-C: dùng `shadow-xs` thay `shadow-sm` ở thẻ, mũi tên select dùng icon Material, `cursor-pointer` cho nút, thêm phụ đề Topbar, bỏ dòng từ thừa ở mặt sau Flashcard.
9. **Chế độ tối đạt tương phản AA** (UI-B), đo lại sau bước 1.

## Tiêu chí hoàn thành

- `cn('font-label text-label-sm', 'text-on-secondary-container')` giữ cả `text-label-sm` lẫn class màu, có unit test. Ngược lại, `cn('text-label-sm', 'text-body-md')` chỉ giữ `text-body-md`.
- `npm run build` xong không còn chuỗi `data:font` trong `dist/assets/*.css`. Mở production, console không có lỗi CSP nào trên `/login`, `/categories`, `/words/new`, `/review`, `/review/sessions/:id/summary`.
- Danh sách từ: từ hộp 0 hiện "Chưa nhớ", hộp 1–2 hiện "Cần ôn", hộp ≥ 3 hiện "Đã thuộc". Từ có `dueToday` hiện dấu "Đến hạn hôm nay". Có test frontend cho cả 4 trường hợp. API không đổi.
- Flashcard: khi lật thẻ, vị trí các nút chấm thay đổi 0px. Kiểm bằng Playwright đo `boundingBox` trước và sau khi lật.
- Ô tên danh mục không nhận ký tự thứ 61 (test frontend).
- Màn Tổng hợp của Flashcard có dòng giải thích hộp Leitner (test frontend).
- Chạy lại script Playwright trên production: qua đủ 17 bước, console chỉ còn lỗi `401 /auth/me` trước khi đăng nhập.
- Chạy lại subagent `ui-stitch-auditor` trên các màn đã sửa: không còn lỗi mức "Nghiêm trọng".
- Chế độ tối: chữ trên chip, menu đang chọn và nút chính có tương phản ≥ 4.5:1. Kiểm bằng axe trong Playwright.
- **Không đổi**: logic chấm bài, lịch Leitner, streak, số liệu API (trừ trường mới ở mục 3). Toàn bộ test hiện có vẫn xanh (frontend 124 test, backend `./mvnw verify`).

## Ranh giới (chỉ phần khác spec gốc)

- **Luôn làm**: mỗi lỗi có test đỏ trước rồi mới sửa. Chia nhỏ PR theo nhóm: (A) `cn` + font, (B) trạng thái từ + Flashcard, (C) chỉnh giao diện nhỏ + chế độ tối. Mỗi PR đi theo quy trình nhánh → PR → CI xanh → merge.
- **Hỏi trước**: đổi PRD (BUG-02), đổi API, đổi CSP.
- **Không làm**: nới CSP thêm `data:` cho font, tắt test, đổi logic chấm bài khi PRD chưa đổi.

## Tiến độ thực hiện

- [x] **Nhóm A** (mục 1 `cn()`, mục 2 font), nhánh `fix/polish-a-cn-font`, 05/12/2026.
  - `lib/utils.ts` dùng `extendTailwindMerge` khai báo nhóm `font-size` (11 token `--text-*`) và `font-family` (6 token `--font-*`). Unit test `src/lib/utils.test.ts` (6 test, đỏ trước khi sửa): `cn('font-label text-label-sm', 'text-on-secondary-container')` giữ cả cỡ chữ lẫn màu; `cn('text-label-sm', 'text-body-md')` chỉ còn `text-body-md`.
  - `vite.config.ts`: `build.assetsInlineLimit` dạng hàm trả `false` cho `.woff`/`.woff2`. Trước khi sửa `grep -c "data:font" dist/assets/*.css` ra 1, sau khi sửa ra 0 (thêm 3 file font được tách thành file riêng). CSP giữ nguyên.
  - Không gộp lại class tĩnh của `GrammarStatusBadge`/`GrammarFormField` (Task 24/25) để tránh refactor ngoài phạm vi.
  - Còn lại: kiểm tra console production sau khi deploy.
- [x] **Nhóm B** (BUG-02, BUG-03, Q-01, UI-01, UI-02, UI-04), nhánh `fix/polish-b-review-status`, 05/12/2026. Mỗi mục có test đỏ trước khi sửa; frontend 170 test xanh.
  - BUG-02: sửa PRD §4.4 trước (Kiểm tra tắt khi ô trống sau khi cắt khoảng trắng, Enter khi ô trống không gửi, nút *Không biết* gửi câu trả lời rỗng và backend chấm sai). `TypingCard` làm theo; backend và quy tắc chấm không đổi. Test `ReviewPage.test.tsx`.
  - BUG-03: `WordList` hiện huy hiệu theo `box` (0 Chưa nhớ, 1–2 Cần ôn, ≥ 3 Đã thuộc) và dấu "Đến hạn hôm nay" khi `dueToday`. API không đổi. Test `WordList.test.tsx` (5 trường hợp hộp 0/1/2/3/5, có và không đến hạn).
  - Q-01: màn Tổng hợp của Flashcard có dòng ghi chú hộp Leitner (`reviewMessages.summary.leitnerNote`), chế độ gõ nghĩa không hiện. Test `ReviewSummaryPage.test.tsx`.
  - UI-01: hai mặt thẻ dùng chung `min-h-44` và căn giữa. Đo bằng Playwright trên Vite local (1440×900, từ có câu ví dụ và nghĩa ví dụ dài, từ không có ví dụ): `boundingBox` của nút "Đã thuộc" trước và sau khi lật lệch 0px. Nội dung dài hơn khoảng 2 dòng ví dụ + 2 dòng nghĩa ví dụ vẫn có thể làm thẻ cao lên; không dựng sẵn mặt sau để giữ nghĩa không có trong DOM trước khi lật.
  - UI-02: nút Gợi ý khi tắt đổi sang `bg-surface-container text-on-surface-variant border-outline-variant/60`, icon `block`, không hover, kèm chữ phụ "Từ này chưa có câu ví dụ" gắn `aria-describedby`.
  - UI-04: `TextField` thêm prop `counter` (gắn `aria-describedby`). Ô tên ở `/categories/new` và hộp thoại có `maxLength={60}` và bộ đếm "n/60"; thẻ xem trước đã có `break-words`. Test `CategoryCreatePage.test.tsx`, `CategoriesPage.test.tsx`.
- [x] **Nhóm C** (UI-05, UI-C, UI-B, UI-D, UI-E), nhánh `fix/polish-c-ui`, 05/12/2026. Mỗi mục có test đỏ trước khi sửa (7 test); frontend 176 test xanh.
  - UI-E: `tokens.css` nạp `@import "material-symbols/outlined.css" layer(base)`, bỏ import ở `main.tsx`. Đo bằng Playwright trên Vite local: trước khi sửa mọi icon 24px, sau khi sửa đúng cỡ khai báo (icon StatusBadge 14px, Sidebar 20px). Test `styles/tokens.test.ts`.
  - UI-D: Sidebar tách hai lớp: cột ngoài `w-sidebar` mang nền và viền, co giãn theo chiều cao trang; `aside` bên trong `sticky top-0 h-screen`. Ảnh chụp toàn trang `/grammar` (cao 1455px) có nền Sidebar liền tới cuối. Test `Sidebar.test.tsx`.
  - UI-05: icon trạng thái trống đặt trong vòng tròn riêng (class icon có `width/height: 1em` nên không tự căn giữa trong `size-12`), test `EmptyState.test.tsx`. Nhãn "Sắp ra mắt" nằm dưới tên mục, lề ngang Sidebar `px-4` (giữ 240px theo kiến trúc, Stitch 256px) để tên mục không xuống dòng.
  - UI-C: `shadow-sm` → `shadow-xs` ở mọi chỗ (v4 `shadow-xs` bằng v3 `shadow-sm` của Stitch). `cursor: pointer` cho `button:not(:disabled)` và `[role="button"]` trong `@layer base`. Ba ô chọn (`SelectField`, `ScopeSelect`, chọn danh mục ở Kiểm tra) dùng `appearance-none` + icon `expand_more` (`components/form/SelectChevron.tsx`). Phụ đề Topbar ở `/categories/new` và `/words/new` theo Stitch. Mặt sau Flashcard bỏ dòng từ, giữ `min-h-44`; đo lại bằng Playwright: nút chấm lệch 0px khi lật.
  - UI-B: đo bằng công thức tương phản WCAG trên token `tokens.css`. Chip đang chọn / menu đang chọn (`on-secondary-container` trên `secondary-container`) 4.54:1, nút chính 7.72:1 ở chế độ tối. Nút chính khi hover chỉ 4.17:1 nên đổi `--color-primary-container` (tối) từ `#25a475` thành `#34b484` (5.03:1; chữ `on-primary-container` trên nền này 6.52:1). axe-core (wcag2a/aa, 21aa, 22aa) trên `/`, `/categories`, chi tiết danh mục, `/categories/new`, `/words/new`, `/grammar`, `/review`, Flashcard mặt sau, cả sáng và tối: 0 vi phạm.
  - Tồn đọng: tông `success` của `StatusBadge` (`text-success` trên `success/15`) chỉ 3.14:1 ở chế độ sáng nhưng hiện không nơi nào dùng; mục "Sắp ra mắt" (`on-surface-variant/70`) 4.07:1 ở chế độ sáng, là điều khiển bị tắt nên WCAG 1.4.3 miễn trừ. Kiểm tra console production và chạy lại `ui-stitch-auditor` sau khi deploy.

## Ngoài phạm vi (để sau)

- Thống nhất hộp thoại tạo danh mục với trang `/categories/new` (UI-03): cần quyết định thiết kế, xem câu hỏi mở 3.
- Các mục báo cáo chưa kiểm thử (xóa từ/danh mục, phân trang, phát âm, độ dài ở backend): giao cho một lượt kiểm thử sau, không thuộc phạm vi sửa lỗi này.
- Giao diện mobile: ứng dụng chỉ hỗ trợ desktop.
- Dọn dữ liệu test trên production (`TEST_*`, `qa_phase3_*`): chờ Task 30 (xóa tài khoản).

## Quyết định của chủ dự án (05/12/2026)

- **BUG-02:** chọn (b). Nút *Kiểm tra* bị tắt khi ô trống (sau khi cắt khoảng trắng), thêm nút **"Không biết"** để chủ động tính sai (gửi câu trả lời rỗng, backend vẫn chấm là sai). Sửa PRD §4.4 trước khi code.
- **BUG-03:** hiện đủ 3 trạng thái theo hộp (Chưa nhớ / Cần ôn / Đã thuộc) kèm dấu "Đến hạn hôm nay" cho từ có `dueToday`.
- **UI-03:** để sau.

## Câu hỏi mở (đã trả lời, giữ để tra cứu)

1. **BUG-02 (bấm Kiểm tra khi ô trống)**: theo PRD hiện tại thì tính là sai. Bạn muốn:
   (a) giữ nguyên;
   (b) tắt nút "Kiểm tra" khi ô trống và thêm nút "Không biết" để chủ động tính sai;
   (c) chỉ tắt nút khi ô trống.
   Chọn (b) hoặc (c) thì mình sửa PRD §4.4 trước.
2. **BUG-03**: hiện 3 trạng thái theo hộp, kèm dấu "Đến hạn hôm nay" (đề xuất, khớp bảng Leitner trong PRD §4.4), hay chỉ đổi nhãn "Cần ôn" thành "Đến hạn hôm nay"? Cả hai cách đều không cần đổi API.
3. **UI-03**: hộp thoại tạo nhanh có nên thêm trường mô tả không, hay bỏ hẳn hộp thoại và chỉ dùng trang `/categories/new`? Hay để sau như đề xuất?
   **Đã quyết định (15/12/2026, kiến trúc Q59):** giữ hộp thoại, thêm trường mô tả cho giống hộp thoại Sửa; bỏ trang `/categories/new` cũ, đường dẫn này mở hộp thoại.

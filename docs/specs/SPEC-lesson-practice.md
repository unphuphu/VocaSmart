# Spec: Luyện tập theo buổi

Status: draft, chờ chủ dự án duyệt
Ngày: 19/12/2026

## Mục tiêu

Sau khi học một buổi (từ mới + ngữ pháp), người học cần **làm bài tập trên đúng nội dung buổi đó**, không chỉ lật flashcard hay gõ nghĩa. Mục tiêu TOEIC 400 → 650 đòi hỏi:

- Nhận ra từ trong câu (Part 5, 6, 7), không chỉ nhớ nghĩa rời.
- Nhận ra từ **khi nghe** (Part 1–4 là điểm yếu nhất).
- Quyết định nhanh giữa các phương án gần nhau (từ loại, giới từ, liên từ).

Luyện tập là **thực hành thêm**: không đổi hộp Leitner, `next_review_at`, streak hay mục tiêu ngày. Ôn theo lịch vẫn là việc của màn Kiểm tra.

**Ngoài phạm vi giai đoạn 1:** lưu lịch sử điểm luyện tập, bài tập ngữ pháp soạn sẵn, đề thi thử nhiều buổi.

## Giai đoạn 1 (Task 61, 62): trắc nghiệm sinh từ từ vựng của buổi

### Sinh câu hỏi (`com.vocasmart.domain.practice.PracticeGenerator`)

Hàm thuần, chỉ JDK. Vào: danh sách từ của buổi theo thứ tự tạo, `seed`, số câu. Ra: danh sách câu, mỗi câu 4 phương án và chỉ số đáp án.

| Dạng | Đề bài | Phương án | Kỹ năng TOEIC |
|---|---|---|---|
| `MEANING` *Chọn nghĩa* | Từ tiếng Anh | 4 nghĩa tiếng Việt | Từ vựng |
| `TERM` *Chọn từ* | Nghĩa tiếng Việt | 4 từ tiếng Anh | Từ vựng, chính tả |
| `CLOZE` *Điền vào chỗ trống* | Câu ví dụ của từ, từ thay bằng `___` | 4 từ tiếng Anh | Part 5 |
| `LISTEN` *Nghe chọn nghĩa* | Giọng đọc trình duyệt đọc từ; chữ ẩn tới khi trả lời | 4 nghĩa tiếng Việt | Part 1–2 (nhận âm) |

Quy tắc:

- Mỗi từ (khác nhau, so không phân biệt hoa thường) xuất hiện nhiều nhất một lần; số câu = `min(count, số từ)`, `count` trong 1–30.
- Dạng xoay vòng theo thứ tự trên, điểm bắt đầu ngẫu nhiên theo `seed`.
- `CLOZE` chỉ khi câu ví dụ chứa từ nguyên dạng hoặc thêm `-s`/`-es`, đứng riêng (không khớp giữa từ: "hire" không khớp "hired"). Không có thì đổi sang `MEANING`.
- Phương án nhiễu lấy từ các từ khác **cùng buổi**, ưu tiên **cùng từ loại**; bỏ từ có **cùng nghĩa** với đáp án (package/parcel cùng "bưu kiện, gói hàng" sẽ thành hai đáp án đúng); không trùng chữ.
- Buổi có dưới 4 từ khác nhau ⇒ không có câu.
- Cùng danh sách từ và cùng `seed` ⇒ cùng bộ câu (dùng `java.util.Random`, thuật toán cố định theo đặc tả Java).

### Chấm ở server, không lưu phiên

`POST /lessons/{session}/practice` trả `seed` và các câu **không có đáp án**. Mỗi lần trả lời, client gửi `{ seed, count, index, choice }` tới `POST /lessons/{session}/practice/check`; server sinh lại bộ câu và so. Vì vậy không cần bảng mới, không cần migration, và đúng nguyên tắc "backend chấm bài".

Đánh đổi: nếu người học sửa hoặc xóa từ của buổi giữa chừng, bộ câu sinh lại có thể khác. `index` ngoài bộ ⇒ `404`, giao diện báo "Bộ câu đã thay đổi" và cho bắt đầu bộ mới. Chi tiết API: `API_DESCRIPTION.md` mục 14.

### Màn Luyện tập (`/lessons/:session/practice`)

- **Mở:** nút *Luyện tập* ở đầu màn Chi tiết buổi, cạnh *Kiểm tra gõ nghĩa* và *Ôn bằng Flashcard*.
- **Bắt đầu:** tiêu đề "Luyện tập Buổi N", số từ của buổi, chip chọn số câu *10 câu* / *20 câu* / *Tất cả* (tối đa 30), mô tả 4 dạng câu, nút *Bắt đầu*.
- **Làm bài:** thanh tiến độ "Câu 3 / 12", nhãn dạng câu, đề bài lớn, 4 nút phương án đánh số 1–4.
  - `LISTEN`: tự đọc từ khi hiện câu, nút *Nghe lại*; chữ ẩn tới khi trả lời.
  - Chọn xong: nút đúng tô xanh, nút chọn sai tô đỏ, khối phản hồi "Chính xác" / "Chưa đúng" kèm từ, nghĩa, câu ví dụ có nút loa; nút *Câu tiếp theo*.
  - Bàn phím: phím 1–4 chọn, Enter sang câu sau.
- **Tổng kết:** "Bạn đúng 9 / 12 câu (75%)", danh sách từ sai (từ, nghĩa), nút *Luyện lại* (bộ câu mới) và *Về buổi học*.
- **Trạng thái:** đang tải, lỗi (thử lại), buổi chưa nhập (404 như màn Chi tiết), buổi dưới 4 từ ("Buổi này cần ít nhất 4 từ để luyện tập").

## Giai đoạn 2 (Task 63, đề xuất): bài tập soạn sẵn trong file bài học

File bài học (từ Buổi 24, `database/content/lessons/`) đã có trường `exercises`; importer v1 bỏ qua nên nhập bây giờ vẫn an toàn. Giai đoạn 2 lưu và dùng trường này:

- 4 câu ngữ pháp và 2 câu từ loại kiểu **Part 5** (`skill` `GRAMMAR`, `VOCAB`), đúng các điểm ngữ pháp của buổi.
- 3 câu **Part 2** hỏi đáp (`skill` `LISTENING`): giọng máy đọc câu hỏi, chọn câu trả lời hợp lý; có bẫy phát âm giống, sai loại câu hỏi, trả lời yes/no cho câu hỏi WH.
- Định dạng: `database/content/lessons/README.md`.

Cần: migration `V10__lesson_exercise.sql` (bảng `lesson_exercise`: `lesson_id`, `import_batch_id`, `position`, `skill`, `toeic_part`, `question`, `audio_text`, `options jsonb`, `answer`, `explanation`), `ImportValidator` kiểm tra `exercises` (cảnh báo, không lỗi cả file), hoàn tác lần nhập xóa cả bài tập. Màn Luyện tập trộn câu soạn sẵn với câu sinh tự động.

## Đề xuất sau giai đoạn 2

- **Sổ lỗi sai:** lưu từ và câu làm sai, ôn lại riêng (bảng `practice_mistake`).
- **Luyện tổng hợp:** chọn nhiều buổi (ví dụ Buổi 24–28) cho buổi ôn tập 29, 36, 43…
- **Mini test TOEIC:** 30 câu Part 5 + 10 câu Part 2 bấm giờ, quy đổi điểm ước lượng.
- **Nghe chép chính tả câu ví dụ** (dictation) bằng `AnswerGrader` cho tiếng Anh.

## Tiêu chí hoàn thành giai đoạn 1

- `PracticeGeneratorTest` (unit) và `PracticeIT` (A/B, không đổi lịch ôn, 404 khi câu ngoài bộ, 400 khi `count` sai) xanh.
- Vitest/MSW cho màn Luyện tập: bắt đầu, chọn đúng/sai, phím tắt, tổng kết, trạng thái trống và lỗi.
- **Không đổi:** chấm gõ nghĩa, lịch Leitner, streak, định dạng nhập v1.

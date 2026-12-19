# Spec: Luyện tập theo buổi

Status: giai đoạn 1 đã làm; giai đoạn 2 đang làm (chủ dự án yêu cầu 19/12/2026)
Ngày: 19/12/2026

## Mục tiêu

Sau khi học một buổi (từ mới + ngữ pháp), người học cần **làm bài tập trên đúng nội dung buổi đó**, không chỉ lật flashcard hay gõ nghĩa. Mục tiêu TOEIC 400 → 650 đòi hỏi:

- Nhận ra từ trong câu (Part 5, 6, 7), không chỉ nhớ nghĩa rời.
- Nhận ra từ **khi nghe** (Part 1–4 là điểm yếu nhất).
- Quyết định nhanh giữa các phương án gần nhau (từ loại, giới từ, liên từ).

Luyện tập là **thực hành thêm**: không đổi hộp Leitner, `next_review_at`, streak hay mục tiêu ngày. Ôn theo lịch vẫn là việc của màn Kiểm tra.

**Ngoài phạm vi:** lưu lịch sử điểm luyện tập, đề thi thử nhiều buổi.

## Giai đoạn 1 (Task 61, 62): trắc nghiệm sinh từ từ vựng của buổi

Đã làm: 4 dạng trắc nghiệm (`MEANING`, `TERM`, `CLOZE`, `LISTEN`), tối đa 30 câu, chấm ở server theo `seed`. Giai đoạn 2 thay toàn bộ phần sinh câu dưới đây; quy tắc phương án nhiễu và cách chấm không lưu phiên giữ nguyên.

## Giai đoạn 2 (Task 63): bộ câu dài, nhiều dạng, đủ cho 30–45 phút

Chủ dự án cần mỗi buổi luyện được **30–45 phút** với **nhiều dạng bài**. Bộ câu nay tới 120 câu, chia ba bậc từ dễ tới khó, thêm dạng gõ, xếp câu và bài tập kiểu TOEIC soạn sẵn trong file bài học.

### Nguồn câu

1. **Từ của buổi** (thứ tự tạo).
2. **Câu ví dụ ngữ pháp** của buổi: ví dụ của cấu trúc (`exampleEn`) và mọi dòng `> câu` trong bài học chi tiết (dòng `= nghĩa` ngay sau là nghĩa).
3. **Bài tập soạn sẵn**: trường `exercises` của file nhập, lưu ở bảng `lesson_exercise` (migration V10).

### Dạng câu (`com.vocasmart.domain.practice.PracticeGenerator`)

| Bậc | Dạng | Đề bài | Trả lời | Kỹ năng TOEIC |
|---|---|---|---|---|
| Nhận biết | `MEANING` *Chọn nghĩa* | Từ tiếng Anh | Chọn 1 trong 4 nghĩa | Từ vựng |
| Nhận biết | `LISTEN` *Nghe chọn nghĩa* | Giọng đọc trình duyệt đọc từ, chữ ẩn | Chọn 1 trong 4 nghĩa | Part 1–2 (nhận âm) |
| Vận dụng | `TERM` *Chọn từ* | Nghĩa tiếng Việt | Chọn 1 trong 4 từ | Từ vựng |
| Vận dụng | `CLOZE` *Điền chỗ trống* | Câu ví dụ của từ, từ thay bằng `___` | Chọn 1 trong 4 từ | Part 5 |
| Vận dụng | `PART5` *Bài soạn sẵn* | Câu có chỗ trống | Chọn 1 trong 2–4 phương án, có lời giải | Part 5 (ngữ pháp, từ loại) |
| Vận dụng | `PART2` *Bài soạn sẵn* | Giọng đọc đọc câu hỏi, chữ ẩn | Chọn 1 trong 2–4 câu đáp, có lời giải | Part 2 |
| Sản sinh | `SPELL` *Gõ từ* | Nghĩa tiếng Việt + gợi ý `c________` | Gõ từ | Chính tả, nhớ chủ động |
| Sản sinh | `DICTATION` *Nghe chép* | Giọng đọc đọc từ, chữ ẩn + gợi ý | Gõ từ | Part 1–4 (nghe chính xác) |
| Sản sinh | `ORDER` *Xếp câu* | Nghĩa câu (có thể không có) + các mảnh đã xáo | Bấm mảnh theo thứ tự | Part 5–6 (trật tự câu) |

### Quy tắc sinh

- `count` 1–120. Bài soạn sẵn chiếm tối đa một phần ba bộ; phần còn lại chia 35% nhận biết, 35% vận dụng, 30% sản sinh. Bậc thiếu dữ liệu thì phần thiếu chuyển sang bậc khác, rồi sang bài soạn sẵn; vẫn thiếu thì bộ ngắn hơn `count` (giao diện báo).
- Trong một bậc, lấy xoay vòng giữa các dạng; mỗi dạng một hàng đợi đã xáo. Một từ có thể xuất hiện ở nhiều dạng nhưng mỗi dạng nhiều nhất một lần; mỗi bài soạn sẵn nhiều nhất một lần.
- Thứ tự trong bộ: nhận biết, vận dụng, bài soạn sẵn, sản sinh.
- Dạng trắc nghiệm theo từ cần ít nhất 4 từ khác nhau (như giai đoạn 1); `SPELL`, `DICTATION`, `ORDER` và bài soạn sẵn thì không, nên buổi ít từ vẫn có câu gõ.
- `CLOZE`: câu ví dụ chứa từ nguyên dạng hoặc thêm `-s`/`-es`, đứng riêng; không có thì bỏ.
- `ORDER`: câu 4–14 mảnh (tách theo khoảng trắng, giữ dấu câu dính chữ), không trùng câu; mảnh đã xáo luôn khác thứ tự đúng.
- Phương án nhiễu như giai đoạn 1 (cùng buổi, ưu tiên cùng từ loại, bỏ từ cùng nghĩa).
- Chấm dạng gõ và xếp câu: không phân biệt hoa thường, khoảng trắng thừa, dấu gạch nối (`follow-up` = `follow up`), nháy cong. `SPELL` nhận cả từ đồng nghĩa trong buổi (cùng nghĩa, ví dụ package/parcel); `DICTATION` chỉ nhận đúng từ được đọc. Không gửi câu trả lời (nút *Bỏ qua*) ⇒ sai.
- Cùng dữ liệu (cùng thứ tự) và cùng `seed` ⇒ cùng bộ câu (`java.util.Random`).

### Bài tập soạn sẵn (`exercises` trong file nhập)

- Định dạng: `database/content/lessons/README.md`. Mỗi câu: `type` (`MCQ` hoặc thiếu), `skill` (`GRAMMAR`, `VOCAB`, `LISTENING`), `toeicPart`, `question` hoặc `audioText` (có `audioText` ⇒ câu nghe Part 2), `options` (2–4), `answer` (chỉ số từ 0), `explanation`.
- `ExerciseValidator` (hàm thuần) bỏ từng câu lỗi, không làm hỏng lần nhập: sai `type`, thiếu đề, dưới 2 hoặc trên 4 phương án, phương án rỗng hoặc trùng (không phân biệt hoa thường), `answer` ngoài phạm vi. Tối đa 30 câu mỗi file; chữ cắt ở 500 ký tự (phương án 120). `skill` lạ ⇒ đoán theo có `audioText`.
- Lưu khi nhập (`ImportService.commit`), sau từ và ngữ pháp. Câu đã có trong buổi (cùng `question` và `audioText`, không phân biệt hoa thường) bị bỏ qua, nên nhập lại không tạo bản sao. Kết quả nhập có `exercisesCreated`.
- Hoàn tác lần nhập xóa bài tập lần đó tạo (khóa ngoại `on delete cascade`); xóa buổi xóa bài tập của buổi.
- Bài tập không tính vào hạn mức từ hay cấu trúc và không có lịch ôn.

### Chấm ở server, không lưu phiên

Như giai đoạn 1: `POST /lessons/{session}/practice` trả `seed` và câu **không có đáp án**; `POST /lessons/{session}/practice/check` nhận `{ seed, count, index, choice }` (trắc nghiệm) hoặc `{ seed, count, index, answer }` (gõ, xếp câu), sinh lại bộ câu và chấm. Dữ liệu của buổi đổi giữa chừng ⇒ `index` có thể ngoài bộ ⇒ `404`, giao diện cho bắt đầu bộ mới. Chi tiết: `API_DESCRIPTION.md` mục 14.

### Màn Luyện tập (`/lessons/:session/practice`)

- **Bắt đầu:** mô tả 6 nhóm bài, chip số câu *20 câu · ~10 phút* / *50 câu · ~25 phút* (mặc định) / *80 câu · ~40 phút*, nút *Bắt đầu*.
- **Làm bài:** thanh tiến độ, nhãn dạng câu, đề bài lớn; gợi ý bàn phím theo dạng.
  - Trắc nghiệm: nút phương án đánh số, phím 1–4.
  - `LISTEN`, `DICTATION`, `PART2`: tự đọc khi hiện câu, nút *Nghe lại*, chữ ẩn tới khi trả lời.
  - `SPELL`, `DICTATION`: ô gõ (tự focus), gợi ý chữ cái đầu và số chữ cái, Enter để kiểm tra.
  - `ORDER`: bấm mảnh để thêm vào câu, bấm mảnh trong câu để bỏ, *Xếp lại từ đầu*; đủ mảnh mới *Kiểm tra*.
  - Mọi dạng có *Bỏ qua*. Trả lời xong: phản hồi đúng/sai; câu theo từ hiện từ, nghĩa, câu ví dụ có loa; câu khác hiện đáp án, nghĩa câu hoặc lời giải; focus tới *Câu tiếp theo* (Enter).
- **Tổng kết:** điểm và phần trăm, điểm theo 4 nhóm (Nhận biết từ, Vận dụng từ, Bài kiểu TOEIC, Gõ từ và xếp câu), danh sách câu sai, *Luyện lại*, *Về buổi học*.
- **Hoàn thành bộ câu (Q63):** tới màn tổng kết, giao diện nộp cả bộ (`POST /practice/finish`, `API_DESCRIPTION.md` mục 14.3); server chấm lại, lưu điểm cao nhất và ngày luyện tập vào dòng buổi học (V11). Bộ từ 20 câu đúng từ 80% ⇒ buổi chuyển sang *Đã học*, màn tổng kết báo "Bạn đạt từ 80% nên Buổi N đã chuyển sang Đã học."; chưa đạt thì nhắc ngưỡng. Lưu lỗi ⇒ dòng báo lỗi và nút *Lưu lại*. Mở bộ câu làm buổi *Chưa học* thành *Đang học*.
- **Trạng thái:** đang tải, lỗi, buổi chưa nhập (404), buổi không có nội dung, bộ ngắn hơn số câu chọn, dữ liệu buổi đổi giữa chừng.

## Đề xuất sau giai đoạn 2

- **Sổ lỗi sai:** lưu câu làm sai, ôn lại riêng (bảng `practice_mistake`).
- **Luyện tổng hợp:** chọn nhiều buổi (ví dụ Buổi 25–28) cho buổi ôn tập.
- **Mini test TOEIC:** 30 câu Part 5 + 10 câu Part 2 bấm giờ, quy đổi điểm ước lượng.
- **Nghe chép cả câu** ví dụ, chấm theo từ.

## Tiêu chí hoàn thành

- Giai đoạn 1: `PracticeGeneratorTest`, `PracticeIT`, Vitest màn Luyện tập xanh (đã xong).
- Giai đoạn 2: `PracticeGeneratorTest`, `ExerciseValidatorTest` (unit); `PracticeIT` (gõ chấm theo chữ, bỏ qua là sai, buổi ít từ chỉ có dạng gõ, bài soạn sẵn nhập, không trùng khi nhập lại, mất khi hoàn tác, A/B); `ImportIT`, `DataIsolationIT` vẫn xanh; Vitest đủ 9 dạng.
- **Không đổi:** chấm gõ nghĩa ở màn Kiểm tra, lịch Leitner, streak, định dạng nhập v1 (`exercises` là trường thêm, file cũ vẫn nhập được).

# Bài học soạn sẵn (Buổi 25–31)

Bảy file `session-NN.json` theo định dạng `vocasmart-import` v1 (`docs/specs/SPEC-day-lessons-import.md`), soạn cho lộ trình TOEIC 400 → 650: mỗi buổi 2 chủ đề × 20 từ, 2 điểm ngữ pháp có bài học chi tiết, và 9 câu luyện tập.

Bộ này nối tiếp buổi 1–24 người học đã nhập vào ứng dụng (buổi 24 là *Vườn và cây cối · Đồ ăn vặt và đồ uống*). Không từ nào trùng với 781 từ đã học ở buổi 1–24, không từ nào lặp giữa các file, và không điểm ngữ pháp nào dạy lại phần đã học (thì, câu điều kiện, bị động, mệnh đề quan hệ, so sánh cơ bản, in/on/at…).

| Buổi | Chủ đề từ vựng | Ngữ pháp | Thì liên kết |
|---|---|---|---|
| 25 | Tuyển dụng & phỏng vấn · Lương thưởng & phúc lợi | Từ loại và hậu tố · Hòa hợp chủ ngữ và động từ | |
| 26 | Cuộc họp & lịch làm việc · Điện thoại & tin nhắn công việc | Giới từ by, until, within, during · Mệnh đề thời gian tương lai once, as soon as, by the time | |
| 27 | Mua hàng & đơn đặt hàng · Hóa đơn & thanh toán | Từ nối however, therefore, moreover · Động từ đi với giới từ | |
| 28 | Công tác & đi lại công việc · Hội nghị & sự kiện | Thể nhờ bảo have/get something done · Chỉ mục đích so that, in order to | |
| 29 (ôn tập) | Marketing & bán hàng · Hợp đồng & đàm phán | Mệnh đề danh từ that, whether, what · Ôn chiến lược Part 5 buổi 25–28 | |
| 30 | Sản xuất & nhà máy · An toàn & quy định | Câu giả định sau suggest, require · Mệnh đề phân từ | |
| 31 | Tài chính & ngân sách · Báo cáo & số liệu | Đảo ngữ Should you, Not only, Rarely · So sánh nâng cao | |

Buổi 29 là buổi ôn: 4 câu ngữ pháp của buổi này trộn các điểm của buổi 25–28.

## Cách dùng

Mở *Nhập bài học* (`/import`), dán nội dung một file hoặc chọn file, bấm *Kiểm tra* rồi *Nhập*. File không có `studiedFrom`/`studiedTo`, ngày học để trống.

`LessonContentFilesTest` chạy từng file qua `ImportValidator`: không lỗi, không cảnh báo, không trùng từ giữa các file, nghĩa gõ lại nguyên văn được `AnswerGrader` chấm đúng.

## Trường `exercises` (mở rộng, importer v1 bỏ qua)

Mỗi file có 9 câu luyện tập để dùng cho module Luyện tập theo buổi (`docs/specs/SPEC-lesson-practice.md`): 4 câu ngữ pháp và 2 câu từ loại kiểu TOEIC Part 5, 3 câu nghe hỏi đáp kiểu Part 2. Từ bản Luyện tập 2 (PR #82, migration V10) importer lưu trường này vào bảng `lesson_exercise`; câu lỗi bị bỏ từng câu. Cả 7 file đã nhập vào app ngày 19/12/2026 (mỗi buổi 40 từ, 2 cấu trúc, 9 bài tập).

```json
{ "type": "MCQ", "skill": "GRAMMAR", "toeicPart": 5,
  "question": "Please submit your travel report ___ Friday at noon.",
  "options": ["until", "by", "during", "within"], "answer": 1,
  "explanation": "by = trước hoặc muộn nhất vào thời điểm đó, dùng với việc nộp một lần. …" }
{ "type": "MCQ", "skill": "LISTENING", "toeicPart": 2,
  "audioText": "When can we expect a response to our inquiry?",
  "options": ["Within two business days.", "I'm not sure who asked.", "Yes, I responded."], "answer": 0,
  "explanation": "Câu hỏi When → Within two business days chỉ thời gian. …" }
```

| Trường | Quy tắc |
|---|---|
| `type` | Hiện chỉ có `MCQ` |
| `skill` | `GRAMMAR`, `VOCAB`, `LISTENING` |
| `toeicPart` | 2 (hỏi đáp), 5 (điền câu) |
| `question` | Part 5: ≤ 300 ký tự, có đúng một chỗ trống `___` |
| `audioText` | Part 2: câu đọc bằng giọng máy, ≤ 300 ký tự, ẩn chữ cho tới khi trả lời |
| `options` | 4 lựa chọn (Part 5) hoặc 3 (Part 2), mỗi lựa chọn ≤ 80 ký tự |
| `answer` | Chỉ số lựa chọn đúng, tính từ 0 |
| `explanation` | Giải thích tiếng Việt, ≤ 300 ký tự |

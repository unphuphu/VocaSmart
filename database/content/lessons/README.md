# Bài học soạn sẵn (Buổi 24–30)

Bảy file `session-NN.json` theo định dạng `vocasmart-import` v1 (`docs/specs/SPEC-day-lessons-import.md`), soạn cho lộ trình TOEIC 400 → 650: mỗi buổi 2 chủ đề × 20 từ, 2 điểm ngữ pháp có bài học chi tiết, và 9 câu luyện tập.

| Buổi | Chủ đề từ vựng | Ngữ pháp | Thì liên kết |
|---|---|---|---|
| 24 | Tuyển dụng & phỏng vấn · Lương thưởng & phúc lợi | Từ loại và hậu tố · Đại từ quan hệ | |
| 25 | Cuộc họp & lịch làm việc · Điện thoại & tin nhắn công việc | Giới từ chỉ thời gian · Câu bị động | Present Simple, Past Simple |
| 26 | Mua hàng & đơn đặt hàng · Hóa đơn & thanh toán | So sánh hơn, nhất · Lượng từ | |
| 27 | Công tác & di chuyển · Khách sạn & nhà hàng | Câu điều kiện loại 1 · Danh động từ và to V | Future Simple |
| 28 | Marketing & bán hàng · Chăm sóc khách hàng | Liên từ và giới từ nguyên nhân, nhượng bộ · Đại từ | |
| 29 (ôn tập) | Sản xuất & nhà máy · An toàn & quy định | Tính từ -ed/-ing · Ôn chiến lược Part 5 buổi 24–28 | |
| 30 | Tài chính & ngân sách · Báo cáo & số liệu | Hiện tại hoàn thành và quá khứ đơn · Mệnh đề quan hệ rút gọn | Present Perfect, Past Simple |

## Cách dùng

Mở *Nhập bài học* (`/import`), dán nội dung một file hoặc chọn file, bấm *Kiểm tra* rồi *Nhập*. File không có `studiedFrom`/`studiedTo`, ngày học để trống.

`LessonContentFilesTest` chạy từng file qua `ImportValidator`: không lỗi, không cảnh báo, không trùng từ giữa các file, nghĩa gõ lại nguyên văn được `AnswerGrader` chấm đúng.

## Trường `exercises` (mở rộng, importer v1 bỏ qua)

Mỗi file có 9 câu luyện tập để dùng cho module Luyện tập theo buổi (`docs/specs/SPEC-lesson-practice.md`): 4 câu ngữ pháp và 2 câu từ loại kiểu TOEIC Part 5, 3 câu nghe hỏi đáp kiểu Part 2. Importer hiện tại bỏ qua trường lạ, nên nhập các file này bây giờ vẫn an toàn.

```json
{ "type": "MCQ", "skill": "GRAMMAR", "toeicPart": 5,
  "question": "Please submit your travel report ___ Friday at noon.",
  "options": ["until", "by", "during", "within"], "answer": 1,
  "explanation": "by = trước hoặc muộn nhất vào thời điểm đó." }
{ "type": "MCQ", "skill": "LISTENING", "toeicPart": 2,
  "audioText": "When is the payment due?",
  "options": ["It costs two hundred dollars.", "Through the online system.", "Next Friday."], "answer": 2,
  "explanation": "…" }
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

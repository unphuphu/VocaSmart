-- V4: bỏ giới hạn 500 ký tự của mô tả và ví dụ ngữ pháp (PRD 4.5, kiến trúc mục 11, Q47).
-- Chủ dự án yêu cầu cấu trúc cá nhân lưu được nội dung dài tùy ý như bài học của 12 thì.
-- Đổi varchar(500) sang text chỉ nới kiểu, không ghi lại dữ liệu cũ. Tiêu đề (120) và công thức (200) giữ nguyên.

alter table grammar_topic
    alter column description type text,
    alter column example type text;

-- V11: Kết quả luyện tập theo buổi (Q63, spec SPEC-lesson-practice.md mục "Hoàn thành bộ câu").
--
-- * practice_best_percent: điểm cao nhất (0–100) của các bộ câu đã làm xong; null ⇒ chưa làm xong bộ nào.
-- * practiced_at: lần làm xong bộ câu gần nhất (thẻ "Hôm nay học gì" ở Tổng quan biết hôm nay đã luyện tập chưa).
-- * Không lưu từng phiên: luyện tập vẫn chấm lại từ seed (Q61), chỉ giữ hai số này trên dòng buổi học.

alter table lesson
    add column practice_best_percent integer,
    add column practiced_at          timestamptz,
    add constraint lesson_practice_percent_valid
        check (practice_best_percent is null or practice_best_percent between 0 and 100);

-- Sửa lỗi câu và ghi nhớ hội thoại cho Chat AI (kiến trúc mục 4.4, 8.4; Q57, Q58).
-- correction: AI sửa câu của người học, chỉ đi kèm tin USER, null khi câu không có lỗi.
--   Dạng {"corrected": "<câu đã sửa>", "explanation": "<giải thích tiếng Việt>"}.
-- memo: tóm tắt ngắn cả hội thoại do AI tự viết trong cùng câu trả lời, chỉ đi kèm tin ASSISTANT; memo mới nhất
--   được đưa vào system prompt ở lượt sau để AI nhớ mạch hội thoại mà vẫn chỉ gửi 6 tin gần nhất (Q52). Không trả
--   cho frontend.
alter table chat_message
    add column correction jsonb,
    add column memo       text,
    add constraint chat_message_correction_user_object
        check (correction is null or (role = 'USER' and jsonb_typeof(correction) = 'object')),
    add constraint chat_message_memo_assistant
        check (memo is null or (role = 'ASSISTANT' and char_length(btrim(memo)) between 1 and 1000));

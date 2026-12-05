-- V2: nội dung 12 thì tiếng Anh của hệ thống (PRD 4.5, Q7; kiến trúc mục 4.3).
--
-- * Thì hệ thống: kind = 'TENSE', owner_user_id = null; mọi người dùng đều thấy, chỉ xem.
-- * id viết sẵn để mọi môi trường (local, CI, prod) có cùng id cho cùng một thì.
-- * on conflict (id) do nothing: chạy lại script này (ví dụ chạy tay) không tạo bản sao và không lỗi.
-- * example: dòng đầu là câu tiếng Anh, dòng sau là nghĩa tiếng Việt trong ngoặc đơn
--   (GrammarExampleParser tách thành exampleEn / exampleVi).
-- * sort_order: thứ tự hiển thị trên tab "Các thì tiếng Anh".

insert into grammar_topic (id, kind, owner_user_id, title_vi, title_en, formula, description, example, sort_order)
values
    ('00000000-0000-4000-a000-000000000001', 'TENSE', null,
     'Hiện tại đơn', 'Present Simple',
     'S + V(s/es) + O',
     'Diễn tả thói quen lặp lại, sự thật hiển nhiên hoặc lịch trình cố định. Chủ ngữ ngôi thứ ba số ít (he, she, it) thì động từ thêm s/es. Câu phủ định và câu hỏi dùng trợ động từ do/does + V-inf. Dấu hiệu: always, usually, often, every day.',
     E'She reviews new words every morning.\n(Cô ấy ôn từ mới mỗi buổi sáng.)',
     1),

    ('00000000-0000-4000-a000-000000000002', 'TENSE', null,
     'Hiện tại tiếp diễn', 'Present Continuous',
     'S + am/is/are + V-ing',
     'Diễn tả hành động đang xảy ra tại thời điểm nói hoặc trong giai đoạn hiện tại, và kế hoạch đã sắp xếp cho tương lai gần. Thường không dùng với động từ chỉ trạng thái như know, like, want. Dấu hiệu: now, right now, at the moment, currently.',
     E'We are preparing the presentation for the meeting.\n(Chúng tôi đang chuẩn bị bài thuyết trình cho cuộc họp.)',
     2),

    ('00000000-0000-4000-a000-000000000003', 'TENSE', null,
     'Hiện tại hoàn thành', 'Present Perfect',
     'S + have/has + V3/ed',
     'Diễn tả hành động bắt đầu trong quá khứ và kéo dài đến hiện tại, trải nghiệm tính đến nay, hoặc hành động vừa xảy ra còn để lại kết quả ở hiện tại. Không dùng với mốc thời gian quá khứ xác định như yesterday, last year. Dấu hiệu: already, yet, just, ever, never, since, for.',
     E'I have worked here since 2021.\n(Tôi đã làm việc ở đây từ năm 2021.)',
     3),

    ('00000000-0000-4000-a000-000000000004', 'TENSE', null,
     'Hiện tại hoàn thành tiếp diễn', 'Present Perfect Continuous',
     'S + have/has + been + V-ing',
     'Nhấn mạnh tính liên tục của hành động bắt đầu trong quá khứ, kéo dài đến hiện tại và có thể còn tiếp diễn, hoặc vừa dừng lại nhưng còn để lại dấu hiệu. Thường đi với for, since, all day, how long.',
     E'She has been studying English for three years.\n(Cô ấy đã học tiếng Anh được ba năm rồi.)',
     4),

    ('00000000-0000-4000-a000-000000000005', 'TENSE', null,
     'Quá khứ đơn', 'Past Simple',
     'S + V2/ed + O',
     'Diễn tả hành động đã xảy ra và kết thúc tại một thời điểm xác định trong quá khứ, hoặc chuỗi hành động nối tiếp nhau trong quá khứ. Câu phủ định và câu hỏi dùng trợ động từ did + V-inf. Dấu hiệu: yesterday, last week, ago, in 2020.',
     E'They launched the product last month.\n(Họ đã ra mắt sản phẩm vào tháng trước.)',
     5),

    ('00000000-0000-4000-a000-000000000006', 'TENSE', null,
     'Quá khứ tiếp diễn', 'Past Continuous',
     'S + was/were + V-ing',
     'Diễn tả hành động đang diễn ra tại một thời điểm xác định trong quá khứ, hoặc đang diễn ra thì có hành động khác xen vào (hành động xen vào chia ở quá khứ đơn). Dấu hiệu: at 8 p.m. yesterday, at that time, when, while.',
     E'I was reading a book when the phone rang.\n(Tôi đang đọc sách thì điện thoại reo.)',
     6),

    ('00000000-0000-4000-a000-000000000007', 'TENSE', null,
     'Quá khứ hoàn thành', 'Past Perfect',
     'S + had + V3/ed',
     'Diễn tả hành động đã hoàn tất trước một hành động hoặc một thời điểm khác trong quá khứ. Hành động xảy ra sau thường chia ở quá khứ đơn. Dấu hiệu: before, after, by the time, already.',
     E'The meeting had started before I arrived.\n(Cuộc họp đã bắt đầu trước khi tôi đến.)',
     7),

    ('00000000-0000-4000-a000-000000000008', 'TENSE', null,
     'Quá khứ hoàn thành tiếp diễn', 'Past Perfect Continuous',
     'S + had + been + V-ing',
     'Nhấn mạnh tính liên tục của hành động đã kéo dài trong một khoảng thời gian cho đến trước một hành động hoặc một thời điểm khác trong quá khứ. Thường đi với for, since, before, by the time.',
     E'He had been waiting for an hour before the bus came.\n(Anh ấy đã đợi suốt một tiếng thì xe buýt mới đến.)',
     8),

    ('00000000-0000-4000-a000-000000000009', 'TENSE', null,
     'Tương lai đơn', 'Future Simple',
     'S + will + V-inf',
     'Diễn tả quyết định đưa ra ngay lúc nói, lời hứa, lời đề nghị hoặc dự đoán dựa trên ý kiến cá nhân. Kế hoạch đã định từ trước thường dùng be going to thay cho will. Dấu hiệu: tomorrow, next week, I think, probably.',
     E'I will send you the report tomorrow.\n(Ngày mai tôi sẽ gửi bản báo cáo cho bạn.)',
     9),

    ('00000000-0000-4000-a000-000000000010', 'TENSE', null,
     'Tương lai tiếp diễn', 'Future Continuous',
     'S + will + be + V-ing',
     'Diễn tả hành động sẽ đang diễn ra tại một thời điểm xác định trong tương lai. Dấu hiệu: at this time tomorrow, this time next week, at 9 a.m. next Monday.',
     E'At this time tomorrow, I will be flying to Da Nang.\n(Vào giờ này ngày mai, tôi sẽ đang bay đến Đà Nẵng.)',
     10),

    ('00000000-0000-4000-a000-000000000011', 'TENSE', null,
     'Tương lai hoàn thành', 'Future Perfect',
     'S + will + have + V3/ed',
     'Diễn tả hành động sẽ hoàn tất trước một thời điểm hoặc một hành động khác trong tương lai. Dấu hiệu: by + mốc thời gian (by Friday, by the end of this year), by the time.',
     E'We will have finished the project by Friday.\n(Chúng tôi sẽ hoàn thành dự án trước thứ Sáu.)',
     11),

    ('00000000-0000-4000-a000-000000000012', 'TENSE', null,
     'Tương lai hoàn thành tiếp diễn', 'Future Perfect Continuous',
     'S + will + have + been + V-ing',
     'Nhấn mạnh tính liên tục của hành động sẽ kéo dài trong một khoảng thời gian tính đến một thời điểm trong tương lai. Thường đi với by + mốc thời gian và for + khoảng thời gian.',
     E'By next June, I will have been teaching here for ten years.\n(Đến tháng 6 năm sau, tôi sẽ dạy ở đây được tròn mười năm.)',
     12)
on conflict (id) do nothing;

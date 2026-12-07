-- Bảng Shadowing (v1.1, kiến trúc mục 4.4; PLAN Task 37).
-- Bài và câu là dữ liệu chung, seed bằng migration riêng (Q33, Q50). Lượt luyện thuộc người dùng nên xóa theo
-- tài khoản (ON DELETE CASCADE, kiến trúc mục 4.1). Không lưu âm thanh của người dùng.

create table shadowing_lesson (
    id         uuid         primary key default gen_random_uuid(),
    topic      varchar(10)  not null,
    title      varchar(120) not null,
    accent     varchar(10)  not null default 'en-US',
    sort_order integer      not null,
    constraint shadowing_lesson_topic_valid check (topic in ('OFFICE', 'IELTS', 'DAILY')),
    constraint shadowing_lesson_title_not_blank check (char_length(btrim(title)) >= 1),
    constraint shadowing_lesson_topic_sort_uq unique (topic, sort_order)
);

create table shadowing_sentence (
    id          uuid         primary key default gen_random_uuid(),
    lesson_id   uuid         not null references shadowing_lesson (id) on delete cascade,
    position    integer      not null,
    text_en     varchar(300) not null,
    text_vi     varchar(300) not null,
    -- Độ dài câu ở tốc độ 1.0x, đo từ file âm thanh mẫu.
    duration_ms integer      not null,
    -- Đường dẫn mp3 tạo sẵn, ví dụ /audio/shadowing/office-1/01.mp3 (Q50); NULL ⇒ dùng giọng trình duyệt.
    audio_url   varchar(200),
    constraint shadowing_sentence_position_positive check (position >= 1),
    constraint shadowing_sentence_text_not_blank check (
        char_length(btrim(text_en)) >= 1
        and char_length(btrim(text_vi)) >= 1),
    constraint shadowing_sentence_duration_positive check (duration_ms > 0),
    constraint shadowing_sentence_position_uq unique (lesson_id, position)
);

create table shadowing_attempt (
    id                  uuid        primary key default gen_random_uuid(),
    user_id             uuid        not null references app_user (id) on delete cascade,
    lesson_id           uuid        not null references shadowing_lesson (id) on delete cascade,
    -- Điểm bài = trung bình điểm các câu đã luyện, backend tính (Q34).
    pronunciation_score integer     not null,
    speed_score         integer     not null,
    total_score         integer     not null,
    sentences_practiced integer     not null,
    created_at          timestamptz not null default now(),
    constraint shadowing_attempt_scores_range check (
        pronunciation_score between 0 and 100
        and speed_score between 0 and 100
        and total_score between 0 and 100),
    constraint shadowing_attempt_sentences_positive check (sentences_practiced >= 1)
);
-- Điểm gần nhất của người dùng theo từng bài (danh sách bài, thẻ Tổng quan).
create index shadowing_attempt_user_lesson_created_idx on shadowing_attempt (user_id, lesson_id, created_at desc);

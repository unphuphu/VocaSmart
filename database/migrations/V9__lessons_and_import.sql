-- V9: Nhập bài học từ JSON và Học theo buổi (PRD 4.11, 4.12; kiến trúc mục 4.4, 7.8; Q60).
--
-- * lesson: một buổi học của lộ trình (số buổi, không phải ngày lịch). Mỗi người một bài cho mỗi số buổi; nhập lại
--   cùng buổi thì gộp vào bài cũ. Tiến độ lộ trình (đang học, tiếp theo) suy ra từ bảng này, không lưu cột riêng.
-- * lesson_tense: buổi học liên kết tới thì hệ thống (grammar_topic kind = 'TENSE') theo trường "tenses" của file.
-- * import_batch: một lần nhập file, để xem lịch sử, báo file đã nhập (content_hash) và hoàn tác.
-- * word / grammar_topic: thêm lesson_id (buổi chứa mục này) và import_batch_id (lần nhập đã tạo mục này).
--   Xóa buổi hoặc lần nhập không xóa từ: khóa ngoại đặt null cột tương ứng. Hoàn tác xóa từ bằng code.
-- * review_session: thêm phạm vi ôn LESSON và cột scope_lesson_id.

create table lesson (
    id             uuid         primary key default gen_random_uuid(),
    user_id        uuid         not null references app_user (id) on delete cascade,
    session_number integer      not null,
    title          varchar(120) not null,
    studied_from   date,
    studied_to     date,
    status         varchar(12)  not null default 'NOT_STARTED',
    created_at     timestamptz  not null default now(),
    updated_at     timestamptz  not null default now(),
    constraint lesson_user_session_uq unique (user_id, session_number),
    constraint lesson_id_user_uq unique (id, user_id),
    constraint lesson_session_range check (session_number between 1 and 365),
    constraint lesson_title_not_blank check (char_length(btrim(title)) >= 1),
    constraint lesson_status_valid check (status in ('NOT_STARTED', 'IN_PROGRESS', 'DONE')),
    constraint lesson_dates_valid check (studied_from is null or studied_to is null or studied_to >= studied_from)
);

create table lesson_tense (
    lesson_id uuid not null references lesson (id) on delete cascade,
    topic_id  uuid not null references grammar_topic (id) on delete cascade,
    primary key (lesson_id, topic_id)
);
create index lesson_tense_topic_idx on lesson_tense (topic_id);

create table import_batch (
    id              uuid        primary key default gen_random_uuid(),
    user_id         uuid        not null references app_user (id) on delete cascade,
    lesson_id       uuid,
    source          varchar(30),
    content_hash    char(64)    not null,
    words_created   integer     not null default 0,
    words_updated   integer     not null default 0,
    grammar_created integer     not null default 0,
    skipped         integer     not null default 0,
    created_at      timestamptz not null default now(),
    constraint import_batch_id_user_uq unique (id, user_id),
    constraint import_batch_lesson_fk foreign key (lesson_id, user_id)
        references lesson (id, user_id) on delete set null (lesson_id),
    constraint import_batch_counts_non_negative check (
        words_created >= 0 and words_updated >= 0 and grammar_created >= 0 and skipped >= 0)
);
create index import_batch_user_created_idx on import_batch (user_id, created_at desc);
create index import_batch_user_hash_idx on import_batch (user_id, content_hash);

alter table word
    add column lesson_id       uuid,
    add column import_batch_id uuid,
    add constraint word_lesson_fk foreign key (lesson_id, user_id)
        references lesson (id, user_id) on delete set null (lesson_id),
    add constraint word_import_batch_fk foreign key (import_batch_id, user_id)
        references import_batch (id, user_id) on delete set null (import_batch_id);
create index word_lesson_idx on word (lesson_id) where lesson_id is not null;
create index word_import_batch_idx on word (import_batch_id) where import_batch_id is not null;

-- grammar_topic dùng owner_user_id (null với thì hệ thống) nên khóa ngoại chỉ theo id; service bảo đảm
-- lesson_id / import_batch_id chỉ gán cho cấu trúc CUSTOM của chính chủ bài học.
alter table grammar_topic
    add column lesson_id       uuid references lesson (id) on delete set null,
    add column import_batch_id uuid references import_batch (id) on delete set null,
    add constraint grammar_topic_import_custom_only
        check ((lesson_id is null and import_batch_id is null) or kind = 'CUSTOM');
create index grammar_topic_lesson_idx on grammar_topic (lesson_id) where lesson_id is not null;
create index grammar_topic_import_batch_idx on grammar_topic (import_batch_id) where import_batch_id is not null;

alter table review_session
    add column scope_lesson_id uuid references lesson (id) on delete set null,
    drop constraint review_session_scope_valid,
    add constraint review_session_scope_valid
        check (scope in ('DUE_TODAY', 'LEARNED_TODAY', 'ALL', 'CATEGORY', 'LESSON'));

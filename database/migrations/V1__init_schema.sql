-- V1: schema v1.0 của Voca Smart (docs/TECH_ARCHITECTURE.md mục 2.1, 4.1, 4.3, 14).
-- Không sửa file này sau khi đã merge; thay đổi schema bằng migration V{n+1} mới.
-- Giới hạn độ dài theo mục 11 và tính sau khi cắt khoảng trắng hai đầu (ứng dụng cắt trước khi lưu).

-- ---------------------------------------------------------------------------
-- Extension (theo quy ước của Supabase: nằm trong schema "extensions")
-- ---------------------------------------------------------------------------
create schema if not exists extensions;
create extension if not exists unaccent with schema extensions;
create extension if not exists pg_trgm with schema extensions;

-- unaccent() không IMMUTABLE nên không dùng được trong index; hàm bọc này dùng cho index tìm kiếm.
create or replace function public.immutable_unaccent(text)
    returns text
    language sql
    immutable
    parallel safe
    strict
as $$
    select extensions.unaccent('extensions.unaccent'::regdictionary, $1)
$$;

-- ---------------------------------------------------------------------------
-- Spring Session JDBC (copy nguyên schema-postgresql.sql của spring-session-jdbc 4.1.2)
-- ---------------------------------------------------------------------------
CREATE TABLE SPRING_SESSION (
	PRIMARY_ID CHAR(36) NOT NULL,
	SESSION_ID CHAR(36) NOT NULL,
	CREATION_TIME BIGINT NOT NULL,
	LAST_ACCESS_TIME BIGINT NOT NULL,
	MAX_INACTIVE_INTERVAL INT NOT NULL,
	EXPIRY_TIME BIGINT NOT NULL,
	PRINCIPAL_NAME VARCHAR(100),
	CONSTRAINT SPRING_SESSION_PK PRIMARY KEY (PRIMARY_ID)
);

CREATE UNIQUE INDEX SPRING_SESSION_IX1 ON SPRING_SESSION (SESSION_ID);
CREATE INDEX SPRING_SESSION_IX2 ON SPRING_SESSION (EXPIRY_TIME);
CREATE INDEX SPRING_SESSION_IX3 ON SPRING_SESSION (PRINCIPAL_NAME);

CREATE TABLE SPRING_SESSION_ATTRIBUTES (
	SESSION_PRIMARY_ID CHAR(36) NOT NULL,
	ATTRIBUTE_NAME VARCHAR(200) NOT NULL,
	ATTRIBUTE_BYTES BYTEA NOT NULL,
	CONSTRAINT SPRING_SESSION_ATTRIBUTES_PK PRIMARY KEY (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
	CONSTRAINT SPRING_SESSION_ATTRIBUTES_FK FOREIGN KEY (SESSION_PRIMARY_ID) REFERENCES SPRING_SESSION(PRIMARY_ID) ON DELETE CASCADE
);

-- ---------------------------------------------------------------------------
-- Tài khoản
-- ---------------------------------------------------------------------------
create table app_user (
    id            uuid         primary key default gen_random_uuid(),
    username      varchar(30)  not null,
    display_name  varchar(60)  not null,
    password_hash varchar(255) not null,
    daily_goal    integer      not null default 25,
    timezone      varchar(64)  not null default 'Asia/Ho_Chi_Minh',
    theme         varchar(10)  not null default 'SYSTEM',
    created_at    timestamptz  not null default now(),
    constraint app_user_username_format check (username ~ '^[a-z0-9._]{3,30}$'),
    constraint app_user_display_name_not_blank check (char_length(btrim(display_name)) >= 1),
    constraint app_user_daily_goal_range check (daily_goal between 1 and 200),
    constraint app_user_theme_valid check (theme in ('LIGHT', 'DARK', 'SYSTEM'))
);
create unique index app_user_username_uq on app_user (lower(username));

-- Giới hạn đăng nhập sai theo tên đăng nhập (mục 6.1); không gắn với app_user vì tên có thể không tồn tại.
create table login_attempt (
    id           uuid         primary key default gen_random_uuid(),
    username_key varchar(128) not null,
    attempted_at timestamptz  not null,
    success      boolean      not null
);
create index login_attempt_key_time_idx on login_attempt (username_key, attempted_at);

-- ---------------------------------------------------------------------------
-- Danh mục & từ vựng
-- ---------------------------------------------------------------------------
create table category (
    id          uuid         primary key default gen_random_uuid(),
    user_id     uuid         not null references app_user (id) on delete cascade,
    name        varchar(60)  not null,
    description varchar(200),
    created_at  timestamptz  not null default now(),
    updated_at  timestamptz  not null default now(),
    constraint category_name_not_blank check (char_length(btrim(name)) >= 1),
    -- Cho phép khóa ngoại kép (id, user_id) từ word: từ không thể nằm trong danh mục của người khác.
    constraint category_id_user_uq unique (id, user_id)
);
create unique index category_user_name_uq on category (user_id, lower(name));

create table word (
    id               uuid         primary key default gen_random_uuid(),
    user_id          uuid         not null references app_user (id) on delete cascade,
    category_id      uuid         not null,
    term             varchar(80)  not null,
    part_of_speech   varchar(20),
    meaning_text     varchar(200) not null,
    example          varchar(300),
    example_meaning  varchar(300),
    box              smallint     not null default 0,
    next_review_at   timestamptz  not null,
    last_reviewed_at timestamptz,
    created_at       timestamptz  not null default now(),
    updated_at       timestamptz  not null default now(),
    constraint word_category_fk foreign key (category_id, user_id)
        references category (id, user_id) on delete cascade,
    constraint word_term_not_blank check (char_length(btrim(term)) >= 1),
    constraint word_meaning_not_blank check (char_length(btrim(meaning_text)) >= 1),
    constraint word_part_of_speech_valid check (part_of_speech in
        ('VERB', 'NOUN', 'ADJECTIVE', 'ADVERB', 'PHRASAL_VERB', 'PHRASE')),
    constraint word_box_range check (box between 0 and 5)
);
create unique index word_category_term_uq on word (category_id, lower(term));
create index word_user_next_review_idx on word (user_id, next_review_at);
create index word_user_category_created_idx on word (user_id, category_id, created_at);
create index word_user_created_idx on word (user_id, created_at);
create index word_term_trgm_idx on word
    using gin (public.immutable_unaccent(lower(term)) extensions.gin_trgm_ops);
create index word_meaning_trgm_idx on word
    using gin (public.immutable_unaccent(lower(meaning_text)) extensions.gin_trgm_ops);

-- ---------------------------------------------------------------------------
-- Phiên ôn tập
-- ---------------------------------------------------------------------------
create table review_session (
    id                uuid        primary key default gen_random_uuid(),
    user_id           uuid        not null references app_user (id) on delete cascade,
    mode              varchar(10) not null,
    scope             varchar(15) not null,
    scope_category_id uuid        references category (id) on delete set null,
    status            varchar(12) not null default 'IN_PROGRESS',
    current_index     integer     not null default 0,
    started_at        timestamptz not null,
    completed_at      timestamptz,
    parent_session_id uuid        references review_session (id) on delete set null,
    constraint review_session_mode_valid check (mode in ('FLASHCARD', 'DAILY', 'WEEKLY', 'RANDOM', 'CATEGORY')),
    constraint review_session_scope_valid check (scope in ('DUE_TODAY', 'LEARNED_TODAY', 'ALL', 'CATEGORY')),
    constraint review_session_status_valid check (status in ('IN_PROGRESS', 'COMPLETED', 'ABANDONED')),
    constraint review_session_current_index_non_negative check (current_index >= 0)
);
create unique index review_session_one_in_progress_uq on review_session (user_id) where status = 'IN_PROGRESS';
create index review_session_user_started_idx on review_session (user_id, started_at);

create table review_session_item (
    id               uuid        primary key default gen_random_uuid(),
    session_id       uuid        not null references review_session (id) on delete cascade,
    word_id          uuid        not null references word (id) on delete cascade,
    position         integer     not null,
    answer_text      text,
    flashcard_rating varchar(15),
    is_correct       boolean,
    answered_at      timestamptz,
    box_before       smallint,
    box_after        smallint,
    was_due          boolean,
    constraint review_session_item_position_uq unique (session_id, position),
    constraint review_session_item_rating_valid check (flashcard_rating in
        ('NOT_REMEMBERED', 'NEED_REVIEW', 'MASTERED')),
    constraint review_session_item_box_before_range check (box_before between 0 and 5),
    constraint review_session_item_box_after_range check (box_after between 0 and 5)
);
create index review_session_item_word_answered_idx on review_session_item (word_id, answered_at);

-- ---------------------------------------------------------------------------
-- Ngày học (streak, tiến độ ngày, lịch học)
-- ---------------------------------------------------------------------------
create table study_day (
    user_id        uuid    not null references app_user (id) on delete cascade,
    day            date    not null,
    words_reviewed integer not null default 0,
    words_added    integer not null default 0,
    primary key (user_id, day),
    constraint study_day_counts_non_negative check (words_reviewed >= 0 and words_added >= 0)
);

-- ---------------------------------------------------------------------------
-- Ngữ pháp
-- ---------------------------------------------------------------------------
create table grammar_topic (
    id            uuid         primary key default gen_random_uuid(),
    kind          varchar(10)  not null,
    owner_user_id uuid         references app_user (id) on delete cascade,
    title_vi      varchar(120) not null,
    title_en      varchar(120),
    formula       varchar(200) not null,
    description   varchar(500) not null,
    example       varchar(500) not null,
    sort_order    integer      not null default 0,
    created_at    timestamptz  not null default now(),
    updated_at    timestamptz  not null default now(),
    constraint grammar_topic_kind_valid check (kind in ('TENSE', 'CUSTOM')),
    constraint grammar_topic_owner_matches_kind check ((kind = 'TENSE') = (owner_user_id is null)),
    constraint grammar_topic_fields_not_blank check (
        char_length(btrim(title_vi)) >= 1
        and char_length(btrim(formula)) >= 1
        and char_length(btrim(description)) >= 1
        and char_length(btrim(example)) >= 1)
);
create index grammar_topic_owner_created_idx on grammar_topic (owner_user_id, created_at);

create table grammar_progress (
    user_id    uuid        not null references app_user (id) on delete cascade,
    topic_id   uuid        not null references grammar_topic (id) on delete cascade,
    status     varchar(12) not null,
    updated_at timestamptz not null default now(),
    primary key (user_id, topic_id),
    constraint grammar_progress_status_valid check (status in ('NOT_STARTED', 'REVIEWING', 'LEARNED'))
);

-- Bảng AI và Chat (v1.1, kiến trúc mục 4.4; PLAN Task 43).
-- Hội thoại, tin nhắn và hạn mức theo ngày thuộc người dùng nên xóa theo tài khoản (ON DELETE CASCADE, kiến trúc
-- mục 4.1). ai_cost_daily là số liệu toàn hệ thống, không có user_id (kiến trúc mục 8.3).

create table conversation (
    id             uuid         primary key default gen_random_uuid(),
    user_id        uuid         not null references app_user (id) on delete cascade,
    -- Chủ đề người dùng nhập hoặc chọn (≤ 100 ký tự, PRD 4.6) và bản chuẩn hóa do AI trả về.
    topic_input    varchar(100) not null,
    topic_en       varchar(200) not null,
    topic_vi       varchar(200) not null,
    character_name varchar(100) not null,
    -- Đếm cả tin USER và ASSISTANT; chặn ở 100 tin mỗi hội thoại (Q32).
    message_count  integer      not null default 0,
    created_at     timestamptz  not null default now(),
    updated_at     timestamptz  not null default now(),
    constraint conversation_topic_input_not_blank check (char_length(btrim(topic_input)) >= 1),
    constraint conversation_topic_en_not_blank check (char_length(btrim(topic_en)) >= 1),
    constraint conversation_topic_vi_not_blank check (char_length(btrim(topic_vi)) >= 1),
    constraint conversation_character_name_not_blank check (char_length(btrim(character_name)) >= 1),
    constraint conversation_message_count_range check (message_count between 0 and 100)
);
-- Danh sách hội thoại của người dùng, mới nhất trước.
create index conversation_user_updated_idx on conversation (user_id, updated_at desc);

create table chat_message (
    id              uuid        primary key default gen_random_uuid(),
    conversation_id uuid        not null references conversation (id) on delete cascade,
    role            varchar(10) not null,
    content         text        not null,
    -- Gợi ý trả lời (mảng chuỗi JSON) đi kèm tin ASSISTANT; không gửi lại cho AI (Q52).
    suggestions     jsonb,
    created_at      timestamptz not null default now(),
    constraint chat_message_role_valid check (role in ('USER', 'ASSISTANT')),
    constraint chat_message_content_not_blank check (char_length(btrim(content)) >= 1),
    constraint chat_message_suggestions_array check (suggestions is null or jsonb_typeof(suggestions) = 'array')
);
-- Đọc tin của một hội thoại theo thứ tự, và lấy N tin gần nhất gửi kèm cho AI (Q52).
create index chat_message_conversation_created_idx on chat_message (conversation_id, created_at, id);

create table ai_usage_daily (
    user_id         uuid    not null references app_user (id) on delete cascade,
    -- Ngày theo múi giờ của người dùng (kiến trúc mục 8.3).
    day             date    not null,
    chat_count      integer not null default 0,
    translate_count integer not null default 0,
    primary key (user_id, day),
    constraint ai_usage_daily_counts_non_negative check (chat_count >= 0 and translate_count >= 0)
);

create table ai_cost_daily (
    -- Ngày UTC. provider là id nhà cung cấp trong cấu hình (kiến trúc mục 8.2).
    day                date           not null,
    provider           varchar(50)    not null,
    model              varchar(100)   not null,
    input_tokens       bigint         not null default 0,
    output_tokens      bigint         not null default 0,
    -- Gói free có chi phí 0 nhưng vẫn ghi token để biết mỗi nhà cung cấp gánh bao nhiêu.
    estimated_cost_usd numeric(12, 6) not null default 0,
    primary key (day, provider, model),
    constraint ai_cost_daily_provider_not_blank check (char_length(btrim(provider)) >= 1),
    constraint ai_cost_daily_model_not_blank check (char_length(btrim(model)) >= 1),
    constraint ai_cost_daily_amounts_non_negative check (
        input_tokens >= 0 and output_tokens >= 0 and estimated_cost_usd >= 0)
);

-- V10: Bài tập soạn sẵn của buổi học (trường "exercises" của file nhập; spec SPEC-lesson-practice.md, Q61).
--
-- * Mỗi câu thuộc một buổi của chính người dùng (khóa ngoại kép lesson (id, user_id)); xóa buổi thì xóa câu.
-- * import_batch_id: lần nhập đã tạo câu; hoàn tác lần nhập (xóa import_batch) thì xóa luôn câu của lần đó.
-- * options: các phương án, mỗi dòng một phương án (2–4 dòng, không có xuống dòng trong phương án).
-- * Bài tập không phải từ hay cấu trúc: không tính vào hạn mức, không có lịch ôn.

create table lesson_exercise (
    id              uuid        primary key default gen_random_uuid(),
    user_id         uuid        not null references app_user (id) on delete cascade,
    lesson_id       uuid        not null,
    import_batch_id uuid,
    position        integer     not null,
    skill           varchar(10) not null,
    toeic_part      integer,
    question        text,
    audio_text      text,
    options         text        not null,
    answer          integer     not null,
    explanation     text,
    created_at      timestamptz not null default now(),
    constraint lesson_exercise_lesson_fk foreign key (lesson_id, user_id)
        references lesson (id, user_id) on delete cascade,
    constraint lesson_exercise_import_batch_fk foreign key (import_batch_id, user_id)
        references import_batch (id, user_id) on delete cascade,
    constraint lesson_exercise_skill_valid check (skill in ('GRAMMAR', 'VOCAB', 'LISTENING')),
    constraint lesson_exercise_part_valid check (toeic_part is null or toeic_part between 1 and 7),
    constraint lesson_exercise_has_prompt check (question is not null or audio_text is not null),
    constraint lesson_exercise_answer_valid check (answer between 0 and 3)
);
create index lesson_exercise_lesson_idx on lesson_exercise (lesson_id, position);
create index lesson_exercise_import_batch_idx on lesson_exercise (import_batch_id) where import_batch_id is not null;

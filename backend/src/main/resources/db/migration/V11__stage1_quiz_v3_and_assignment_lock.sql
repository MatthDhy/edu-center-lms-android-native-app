-- Giai đoạn 1: Khóa nộp trễ bài tập (A8a) + Quiz v3 chế độ PRACTICE/EXAM, reveal_policy & kiểm tra từng câu (A6-lõi)

-- 1. Mở rộng assignments (allow_late, locked)
ALTER TABLE assignments
    ADD COLUMN allow_late BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN locked BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX idx_assignments_course_deadline
    ON assignments(course_id, deadline);

CREATE INDEX idx_assignments_open_deadline
    ON assignments(deadline)
    WHERE locked = FALSE AND deadline IS NOT NULL;

-- 2. Mở rộng quizzes (mode, reveal_policy, reveal_at, answers_released)
ALTER TABLE quizzes
    ADD COLUMN mode VARCHAR(20) NOT NULL DEFAULT 'EXAM'
        CHECK (mode IN ('PRACTICE', 'EXAM')),
    ADD COLUMN reveal_policy VARCHAR(20) NOT NULL DEFAULT 'AFTER_END'
        CHECK (reveal_policy IN ('AFTER_SUBMIT', 'AFTER_END', 'AT_TIME', 'MANUAL')),
    ADD COLUMN reveal_at TIMESTAMP NULL,
    ADD COLUMN answers_released BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN answers_released_at TIMESTAMP NULL,
    ADD CONSTRAINT chk_quizzes_reveal_at CHECK (reveal_policy <> 'AT_TIME' OR reveal_at IS NOT NULL);

-- 3. Mở rộng quiz_attempts: gỡ UNIQUE(quiz_id, student_id) cũ bằng tra pg_constraint, thêm mode_snapshot & attempt_no
DO $$
DECLARE
    r RECORD;
BEGIN
    FOR r IN
        SELECT c.conname
        FROM pg_constraint c
        JOIN pg_class t ON c.conrelid = t.oid
        JOIN pg_namespace n ON t.relnamespace = n.oid
        WHERE n.nspname = 'public'
          AND t.relname = 'quiz_attempts'
          AND c.contype = 'u'
          AND (
              SELECT array_agg(a.attname::text ORDER BY a.attname::text)
              FROM unnest(c.conkey) AS k(attnum)
              JOIN pg_attribute a ON a.attrelid = t.oid AND a.attnum = k.attnum
          ) = ARRAY['quiz_id', 'student_id']
    LOOP
        EXECUTE format('ALTER TABLE public.quiz_attempts DROP CONSTRAINT %I', r.conname);
    END LOOP;
END $$;

ALTER TABLE quiz_attempts
    ADD COLUMN mode_snapshot VARCHAR(20) NOT NULL DEFAULT 'EXAM'
        CHECK (mode_snapshot IN ('PRACTICE', 'EXAM')),
    ADD COLUMN attempt_no INT NOT NULL DEFAULT 1
        CHECK (attempt_no >= 1);

CREATE UNIQUE INDEX uq_qa_exam_single
    ON quiz_attempts(quiz_id, student_id)
    WHERE mode_snapshot = 'EXAM';

CREATE UNIQUE INDEX uq_qa_active_single
    ON quiz_attempts(quiz_id, student_id)
    WHERE submitted_at IS NULL;

CREATE UNIQUE INDEX uq_qa_attempt_no
    ON quiz_attempts(quiz_id, student_id, attempt_no);

CREATE INDEX idx_qa_quiz_student_no
    ON quiz_attempts(quiz_id, student_id, attempt_no DESC);

-- 4. Bảng mới quiz_attempt_checks (khóa câu đã "Kiểm tra đáp án" trong lượt làm PRACTICE)
CREATE TABLE quiz_attempt_checks (
    attempt_id  BIGINT NOT NULL REFERENCES quiz_attempts(id) ON DELETE CASCADE,
    question_id BIGINT NOT NULL REFERENCES questions(id) ON DELETE CASCADE,
    checked_at  TIMESTAMP NOT NULL DEFAULT NOW(),
    PRIMARY KEY (attempt_id, question_id)
);

ALTER TABLE quiz_attempt_checks ENABLE ROW LEVEL SECURITY;

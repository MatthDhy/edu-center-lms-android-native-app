-- Bổ sung tài khoản nhận lương cho giảng viên và minh chứng đính kèm cho đơn xin nghỉ

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS bank_name VARCHAR(100),
    ADD COLUMN IF NOT EXISTS bank_account_number VARCHAR(50),
    ADD COLUMN IF NOT EXISTS bank_account_holder VARCHAR(100);

ALTER TABLE leave_requests
    ADD COLUMN IF NOT EXISTS attachment_url TEXT;

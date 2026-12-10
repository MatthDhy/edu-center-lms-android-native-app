ALTER TABLE notifications
    ADD COLUMN priority VARCHAR(10) NOT NULL DEFAULT 'INFO'
    CHECK (priority IN ('INFO', 'WARNING', 'URGENT'));

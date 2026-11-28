ALTER TABLE user_session
    ADD COLUMN reauth_at DATETIME(3) NULL AFTER last_activity_at;

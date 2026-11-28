ALTER TABLE app_user
    ADD COLUMN consecutive_lockouts INT NOT NULL DEFAULT 0 AFTER locked_until;

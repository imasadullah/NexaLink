ALTER TABLE user_session ADD COLUMN public_id CHAR(36) NULL AFTER id;
UPDATE user_session SET public_id=UUID() WHERE public_id IS NULL;
ALTER TABLE user_session MODIFY public_id CHAR(36) NOT NULL;
ALTER TABLE user_session ADD CONSTRAINT uq_user_session_public_id UNIQUE (public_id);

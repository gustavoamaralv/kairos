ALTER TABLE kairos_user ALTER COLUMN username SET DATA TYPE VARCHAR(254);
ALTER TABLE kairos_user ADD COLUMN email VARCHAR(254);
ALTER TABLE kairos_user ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE kairos_user ADD COLUMN verification_code_hash VARCHAR(100);
ALTER TABLE kairos_user ADD COLUMN verification_expires_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE kairos_user ADD COLUMN verification_attempts INTEGER NOT NULL DEFAULT 0;
ALTER TABLE kairos_user ADD COLUMN verification_last_sent_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE kairos_user ADD CONSTRAINT kairos_user_email_uq UNIQUE (email);

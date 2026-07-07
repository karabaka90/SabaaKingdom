-- Colonne reported sur generated_questions : appliquée explicitement car ddl-auto peut échouer
-- sur une table déjà remplie (NOT NULL sans défaut dans l'ALTER généré par Hibernate).
-- Idempotent : H2 et PostgreSQL supportent ADD COLUMN IF NOT EXISTS.
ALTER TABLE generated_questions ADD COLUMN IF NOT EXISTS reported BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE question_reports ADD COLUMN IF NOT EXISTS read_by_admin BOOLEAN NOT NULL DEFAULT FALSE;

-- Profil étendu comptes application (utilisateur / école) — idempotent si Hibernate a déjà créé les colonnes
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS phone VARCHAR(32);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS address_line VARCHAR(255);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS city VARCHAR(120);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS postal_code VARCHAR(32);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS country VARCHAR(80);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS website VARCHAR(320);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS billing_account_id VARCHAR(64);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS password_change_code VARCHAR(16);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS password_change_expires_at TIMESTAMP;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS pending_new_email VARCHAR(320);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS email_change_old_code VARCHAR(16);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS email_change_new_code VARCHAR(16);
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS email_change_expires_at TIMESTAMP;
ALTER TABLE app_users ADD COLUMN IF NOT EXISTS email_change_channel VARCHAR(16);

-- Plage de versets (module حفظ) — idempotent
ALTER TABLE quran_reading_sessions ADD COLUMN IF NOT EXISTS from_ayah INTEGER;
ALTER TABLE quran_reading_sessions ADD COLUMN IF NOT EXISTS to_ayah INTEGER;
ALTER TABLE quran_reading_sessions ADD COLUMN IF NOT EXISTS reference_text TEXT;

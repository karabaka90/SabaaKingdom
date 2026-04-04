-- Colonne reported sur generated_questions : appliquée explicitement car ddl-auto peut échouer
-- sur une table déjà remplie (NOT NULL sans défaut dans l'ALTER généré par Hibernate).
-- Idempotent : H2 et PostgreSQL supportent ADD COLUMN IF NOT EXISTS.
ALTER TABLE generated_questions ADD COLUMN IF NOT EXISTS reported BOOLEAN NOT NULL DEFAULT FALSE;

ALTER TABLE question_reports ADD COLUMN IF NOT EXISTS read_by_admin BOOLEAN NOT NULL DEFAULT FALSE;

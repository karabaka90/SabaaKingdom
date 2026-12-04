-- =====================================================================================
-- TASSBI7 — schéma PostgreSQL (module adhkar / tasbih)
-- -------------------------------------------------------------------------------------
-- Le projet n'a pas d'outil de migration (pas de Flyway) : Hibernate (`ddl-auto: update`) crée ces
-- tables au démarrage à partir des entités `com.sabaa.quiz.tassbi7.entity.*`. Ce script est l'équivalent
-- explicite, À EXÉCUTER MANUELLEMENT si l'on préfère créer les tables avant le déploiement ou si
-- `ddl-auto` est désactivé.
--
--  * Idempotent : peut être rejoué sans effet (IF NOT EXISTS).
--  * N'agit QUE sur les 3 tables tassbi7_* : aucune autre table n'est lue, modifiée ni supprimée.
--  * Aucune donnée personnelle : pseudonymes + compteurs du jour. Aucun audio, aucune transcription,
--    aucun historique (les compteurs d'un jour révolu sont supprimés), jeton d'invitation stocké HACHÉ (SHA-256).
--  * Pas de clé étrangère déclarée par Hibernate (suppression en cascade faite par le service, dans une
--    transaction) ; elles sont ajoutées ici pour l'intégrité côté PostgreSQL.
-- =====================================================================================

CREATE TABLE IF NOT EXISTS tassbi7_group (
    id                 VARCHAR(36)  NOT NULL PRIMARY KEY,          -- UUID
    name               VARCHAR(60)  NOT NULL,
    invite_token_hash  VARCHAR(64)  NOT NULL,                      -- SHA-256 hex du jeton (jamais le jeton)
    timezone           VARCHAR(64)  NOT NULL,                      -- fuseau du « jour » collectif (défaut Europe/Paris)
    created_at         TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    expires_at         TIMESTAMP(6) WITH TIME ZONE NOT NULL,       -- inactivité : prolongée à chaque activité (30 j)
    CONSTRAINT uq_tassbi7_group_invite UNIQUE (invite_token_hash)
);
CREATE INDEX IF NOT EXISTS idx_tassbi7_group_expires ON tassbi7_group (expires_at);

CREATE TABLE IF NOT EXISTS tassbi7_group_member (
    id               BIGSERIAL    PRIMARY KEY,
    group_id         VARCHAR(36)  NOT NULL,
    session_id       VARCHAR(64)  NOT NULL,                        -- identifiant de session anonyme (cookie signé)
    display_name     VARCHAR(40)  NOT NULL,
    sharing_enabled  BOOLEAN      NOT NULL,
    joined_at        TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_tassbi7_member_group_session UNIQUE (group_id, session_id)
);
CREATE INDEX IF NOT EXISTS idx_tassbi7_member_session ON tassbi7_group_member (session_id);
CREATE INDEX IF NOT EXISTS idx_tassbi7_member_group   ON tassbi7_group_member (group_id);

CREATE TABLE IF NOT EXISTS tassbi7_daily_count (
    id           BIGSERIAL    PRIMARY KEY,
    group_id     VARCHAR(36)  NOT NULL,
    member_id    BIGINT       NOT NULL,
    dhikr_id     VARCHAR(40)  NOT NULL,                            -- identifiant du catalogue statique
    day_key      VARCHAR(10)  NOT NULL,                            -- yyyy-MM-dd dans le fuseau du groupe
    count_value  INTEGER      NOT NULL,                            -- (COUNT est un mot réservé)
    version      BIGINT       NOT NULL,                            -- horodatage client : idempotence
    updated_at   TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT uq_tassbi7_count_member_dhikr_day UNIQUE (member_id, dhikr_id, day_key)
);
CREATE INDEX IF NOT EXISTS idx_tassbi7_count_group_day ON tassbi7_daily_count (group_id, day_key);

-- Intégrité référentielle (facultatif ; ignoré si déjà présent). Les ALTER ne sont pas idempotents
-- nativement : on teste le catalogue avant de créer la contrainte.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_tassbi7_member_group') THEN
        ALTER TABLE tassbi7_group_member
            ADD CONSTRAINT fk_tassbi7_member_group FOREIGN KEY (group_id) REFERENCES tassbi7_group (id) ON DELETE CASCADE;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_tassbi7_count_member') THEN
        ALTER TABLE tassbi7_daily_count
            ADD CONSTRAINT fk_tassbi7_count_member FOREIGN KEY (member_id) REFERENCES tassbi7_group_member (id) ON DELETE CASCADE;
    END IF;
END $$;

-- =====================================================================================
-- NETTOYAGE MANUEL (exemples, limités aux tables TASSBI7 — jamais de TRUNCATE global)
-- Le scheduler applicatif (`Tassbi7CleanupScheduler`, toutes les heures) fait déjà :
--   1. suppression des compteurs dont day_key <> « aujourd'hui » dans le fuseau de leur groupe ;
--   2. suppression des groupes dont expires_at est dépassé (membres + compteurs inclus).
-- Ne lancer à la main que pour diagnostic :
--   DELETE FROM tassbi7_daily_count WHERE group_id IN (SELECT id FROM tassbi7_group WHERE expires_at < now());
--   DELETE FROM tassbi7_group_member WHERE group_id IN (SELECT id FROM tassbi7_group WHERE expires_at < now());
--   DELETE FROM tassbi7_group WHERE expires_at < now();
--
-- RETOUR ARRIÈRE (supprime uniquement TASSBI7) :
--   DROP TABLE IF EXISTS tassbi7_daily_count, tassbi7_group_member, tassbi7_group;
-- =====================================================================================

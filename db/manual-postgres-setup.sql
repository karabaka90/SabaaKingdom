-- Exécuter avec un super-utilisateur PostgreSQL (ex. psql -U postgres -f manual-postgres-setup.sql)
-- Uniquement si tu n’utilises PAS Docker (docker compose crée tout seul la base).

CREATE USER sabaa WITH PASSWORD 'sabaa';
CREATE DATABASE sabaa OWNER sabaa;

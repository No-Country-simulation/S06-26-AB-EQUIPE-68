-- Login com Google: conta sem senha e a origem da autenticação.
-- "IF EXISTS": num banco vazio o Flyway roda antes de o Hibernate criar a tabela.
ALTER TABLE IF EXISTS users ALTER COLUMN password_hash DROP NOT NULL;
ALTER TABLE IF EXISTS users ADD COLUMN IF NOT EXISTS provider VARCHAR(16) NOT NULL DEFAULT 'LOCAL';

-- O link fixo da sala de mentoria saiu da aplicação: a coluna passa a aceitar nulo e é esvaziada.
-- O bloco protege o banco vazio, em que o Flyway roda antes de o Hibernate criar a tabela.
DO $$
BEGIN
    IF to_regclass('mentores') IS NOT NULL THEN
        ALTER TABLE mentores ALTER COLUMN link_sala DROP NOT NULL;
        UPDATE mentores SET link_sala = NULL;
    END IF;
END $$;

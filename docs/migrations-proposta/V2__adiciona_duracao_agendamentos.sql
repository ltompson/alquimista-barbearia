
-- PROPOSTA V2: adiciona a duracao fixa dos agendamentos.
-- Registros historicos recebem 30 minutos.
-- Nao altera servicos.duracao_minutos.

ALTER TABLE agendamentos
    ADD COLUMN duracao_minutos INTEGER;

UPDATE agendamentos
SET duracao_minutos = 30
WHERE duracao_minutos IS NULL;

ALTER TABLE agendamentos
    ALTER COLUMN duracao_minutos SET NOT NULL;

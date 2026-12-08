-- Migração aditiva: nenhum agendamento anterior recebe lembrete por padrão.
ALTER TABLE agendamentos
    ADD COLUMN IF NOT EXISTS frequencia_retorno_dias INTEGER
        CHECK (frequencia_retorno_dias IN (15, 20, 30)),
    ADD COLUMN IF NOT EXISTS retorno_tentativa_em TIMESTAMP,
    ADD COLUMN IF NOT EXISTS retorno_notificado_em TIMESTAMP;

CREATE INDEX IF NOT EXISTS idx_agendamentos_retorno_recorrente
    ON agendamentos (barbeiro_id,
        (COALESCE(retorno_notificado_em::date, data_hora::date) + frequencia_retorno_dias))
    WHERE frequencia_retorno_dias IS NOT NULL
      AND status = 'AGENDADO';

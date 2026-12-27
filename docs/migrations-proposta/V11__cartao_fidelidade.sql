-- Aditiva: todos os agendamentos legados permanecem PENDENTE.
-- Aplicar somente após backup e homologação; nunca inferir comparecimento pela data.
ALTER TABLE agendamentos
    ADD COLUMN IF NOT EXISTS comparecimento VARCHAR(20) NOT NULL DEFAULT 'PENDENTE'
        CHECK (comparecimento IN ('PENDENTE', 'REALIZADO', 'NAO_REALIZADO')),
    ADD COLUMN IF NOT EXISTS resgate_fidelidade BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS comparecimento_em TIMESTAMP,
    ADD COLUMN IF NOT EXISTS comparecimento_por VARCHAR(50);
ALTER TABLE clientes
    ADD COLUMN IF NOT EXISTS fidelidade_token_hash VARCHAR(64),
    ADD COLUMN IF NOT EXISTS fidelidade_token_expira_em TIMESTAMP;
CREATE UNIQUE INDEX IF NOT EXISTS idx_clientes_fidelidade_token
    ON clientes (fidelidade_token_hash) WHERE fidelidade_token_hash IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_agendamentos_fidelidade_cliente
    ON agendamentos (cliente_id, data_hora) WHERE comparecimento = 'REALIZADO' AND status = 'AGENDADO';

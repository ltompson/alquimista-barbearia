-- Migracao aditiva: executar primeiro em ambiente descartavel.
-- Nao atribui automaticamente o catalogo legado a um profissional.
-- A atribuicao deve ser confirmada separadamente pelo responsavel.
BEGIN;
ALTER TABLE servicos ADD COLUMN IF NOT EXISTS barbeiro_id BIGINT REFERENCES barbeiros(id);
CREATE INDEX IF NOT EXISTS ix_servicos_barbeiro_id ON servicos(barbeiro_id);
COMMIT;

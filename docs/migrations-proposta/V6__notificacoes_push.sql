-- Aplicar após revisão e backup; nenhuma migration automática.
BEGIN;
CREATE TABLE IF NOT EXISTS push_dispositivos (
 id BIGSERIAL PRIMARY KEY,
 admin_id BIGINT NOT NULL REFERENCES admins(id) ON DELETE CASCADE,
 endpoint VARCHAR(2000) NOT NULL UNIQUE,
 nome VARCHAR(80) NOT NULL,
 novos BOOLEAN NOT NULL DEFAULT TRUE,
 cancelamentos BOOLEAN NOT NULL DEFAULT TRUE,
 reagendamentos BOOLEAN NOT NULL DEFAULT TRUE,
 ultimo_status VARCHAR(30),
 ultimo_teste TIMESTAMPTZ
);
CREATE INDEX IF NOT EXISTS ix_push_dispositivos_admin ON push_dispositivos(admin_id);
COMMIT;

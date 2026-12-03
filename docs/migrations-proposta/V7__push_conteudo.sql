-- Aditiva: inscrições existentes continuam recebendo aviso genérico.
BEGIN;
ALTER TABLE push_dispositivos ADD COLUMN IF NOT EXISTS p256dh VARCHAR(87), ADD COLUMN IF NOT EXISTS auth_secret VARCHAR(22), ADD COLUMN IF NOT EXISTS exibir_cliente BOOLEAN NOT NULL DEFAULT FALSE;
COMMIT;

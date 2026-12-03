-- Migração aditiva: código de recuperação de uso único, armazenado apenas como hash.
ALTER TABLE public.admins ADD COLUMN IF NOT EXISTS codigo_recuperacao_hash VARCHAR(64);

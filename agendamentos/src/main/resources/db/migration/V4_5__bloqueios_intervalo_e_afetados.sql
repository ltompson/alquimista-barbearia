-- Migração aditiva da Fase 4.5. Aplicar primeiro em ambiente de teste e revisão operacional.
-- Linhas legadas são preservadas: horário nulo continua sendo dia inteiro;
-- barbeiro_id nulo continua inerte e não representa bloqueio global.
ALTER TABLE bloqueios ADD COLUMN fim_horario TIME;
ALTER TABLE bloqueios ADD COLUMN modalidade VARCHAR(20);
ALTER TABLE bloqueios ADD COLUMN turno VARCHAR(10);

UPDATE bloqueios
SET modalidade = CASE WHEN horario IS NULL THEN 'DIA_INTEIRO' ELSE 'HORARIO' END,
    fim_horario = CASE WHEN horario IS NULL THEN NULL ELSE horario + INTERVAL '30 minutes' END;

ALTER TABLE bloqueios ALTER COLUMN modalidade SET NOT NULL;
CREATE INDEX ix_bloqueios_data_barbeiro ON bloqueios (data, barbeiro_id);

CREATE TABLE bloqueio_agendamentos (
    id BIGSERIAL PRIMARY KEY,
    bloqueio_id BIGINT NOT NULL,
    agendamento_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDENTE_CONTATO',
    CONSTRAINT uk_bloqueio_agendamento UNIQUE (bloqueio_id, agendamento_id),
    CONSTRAINT fk_bloqueio_agendamentos_bloqueio
        FOREIGN KEY (bloqueio_id) REFERENCES bloqueios(id),
    CONSTRAINT fk_bloqueio_agendamentos_agendamento
        FOREIGN KEY (agendamento_id) REFERENCES agendamentos(id)
);
CREATE INDEX ix_bloqueio_agendamentos_bloqueio ON bloqueio_agendamentos (bloqueio_id);

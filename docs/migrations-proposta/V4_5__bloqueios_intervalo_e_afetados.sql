
-- PROPOSTA V4.5: intervalos de bloqueio e agendamentos afetados.
-- Validar os dados historicos antes de qualquer alteracao.
-- Horarios invalidos interrompem a migration para revisao manual.
-- horario NULL continua representando dia inteiro.
-- barbeiro_id NULL continua inerte e nao representa bloqueio global.

DO $$
DECLARE
    ids_invalidos TEXT;
BEGIN
    SELECT string_agg(id::TEXT, ', ')
    INTO ids_invalidos
    FROM (
        SELECT id
        FROM bloqueios
        WHERE horario IS NOT NULL
          AND (
              horario < TIME '08:00'
              OR horario > TIME '18:30'
              OR EXTRACT(MINUTE FROM horario)::INTEGER NOT IN (0, 30)
              OR EXTRACT(SECOND FROM horario) <> 0
          )
        ORDER BY id
        LIMIT 10
    ) AS registros_invalidos;

    IF ids_invalidos IS NOT NULL THEN
        RAISE EXCEPTION
            'Migration interrompida: bloqueios com horarios historicos invalidos. IDs: %. Revisao manual necessaria.',
            ids_invalidos;
    END IF;
END $$;

ALTER TABLE bloqueios
    ADD COLUMN fim_horario TIME WITHOUT TIME ZONE;

ALTER TABLE bloqueios
    ADD COLUMN modalidade VARCHAR(20);

ALTER TABLE bloqueios
    ADD COLUMN turno VARCHAR(10);

UPDATE bloqueios
SET modalidade = CASE
        WHEN horario IS NULL THEN 'DIA_INTEIRO'
        ELSE 'HORARIO'
    END,
    fim_horario = CASE
        WHEN horario IS NULL THEN NULL
        ELSE horario + INTERVAL '30 minutes'
    END;

ALTER TABLE bloqueios
    ALTER COLUMN modalidade SET NOT NULL;

CREATE INDEX ix_bloqueios_data_barbeiro
    ON bloqueios (data, barbeiro_id);

CREATE TABLE bloqueio_agendamentos (
    id BIGSERIAL PRIMARY KEY,
    bloqueio_id BIGINT NOT NULL,
    agendamento_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDENTE_CONTATO',

    CONSTRAINT uk_bloqueio_agendamento
        UNIQUE (bloqueio_id, agendamento_id),

    CONSTRAINT fk_bloqueio_agendamentos_bloqueio
        FOREIGN KEY (bloqueio_id)
        REFERENCES bloqueios(id),

    CONSTRAINT fk_bloqueio_agendamentos_agendamento
        FOREIGN KEY (agendamento_id)
        REFERENCES agendamentos(id)
);


-- PROPOSTA V1: estrutura inicial do Alquimista Barbearia.
-- Destinada exclusivamente a um banco novo e vazio.
-- Nao executar antes da revisao e aprovacao do plano de migracao.

CREATE SEQUENCE admins_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 CACHE 1;

CREATE SEQUENCE agendamentos_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 CACHE 1;

CREATE SEQUENCE barbeiros_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 CACHE 1;

CREATE SEQUENCE bloqueios_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 CACHE 1;

CREATE SEQUENCE clientes_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 CACHE 1;

CREATE SEQUENCE dias_disponiveis_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 CACHE 1;

CREATE SEQUENCE servicos_id_seq
    AS BIGINT START WITH 1 INCREMENT BY 1 CACHE 1;

CREATE TABLE admins (
    id BIGINT NOT NULL DEFAULT nextval('admins_id_seq'::regclass),
    nome VARCHAR(100) NOT NULL,
    usuario VARCHAR(50) NOT NULL,
    senha VARCHAR(255) NOT NULL,
    criado_em TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT now(),
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    role VARCHAR(20) NOT NULL DEFAULT 'FUNCIONARIO',
    barbeiro_id BIGINT,
    CONSTRAINT admins_pkey PRIMARY KEY (id),
    CONSTRAINT admins_usuario_key UNIQUE (usuario)
);

CREATE TABLE barbeiros (
    id BIGINT NOT NULL DEFAULT nextval('barbeiros_id_seq'::regclass),
    nome VARCHAR(100) NOT NULL,
    telefone VARCHAR(20) NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT barbeiros_pkey PRIMARY KEY (id)
);

CREATE TABLE clientes (
    id BIGINT NOT NULL DEFAULT nextval('clientes_id_seq'::regclass),
    nome VARCHAR(100) NOT NULL,
    telefone VARCHAR(20) NOT NULL,
    criado_em TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT clientes_pkey PRIMARY KEY (id)
);

CREATE TABLE servicos (
    id BIGINT NOT NULL DEFAULT nextval('servicos_id_seq'::regclass),
    nome VARCHAR(100) NOT NULL,
    preco NUMERIC(8,2) NOT NULL,
    duracao_minutos INTEGER NOT NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    criado_em TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT servicos_pkey PRIMARY KEY (id)
);

CREATE TABLE agendamentos (
    id BIGINT NOT NULL DEFAULT nextval('agendamentos_id_seq'::regclass),
    cliente_id BIGINT NOT NULL,
    barbeiro_id BIGINT NOT NULL,
    servico_id BIGINT NOT NULL,
    data_hora TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDENTE',
    criado_em TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT now(),
    CONSTRAINT agendamentos_pkey PRIMARY KEY (id),
    CONSTRAINT agendamentos_barbeiro_id_fkey
        FOREIGN KEY (barbeiro_id) REFERENCES barbeiros(id),
    CONSTRAINT agendamentos_cliente_id_fkey
        FOREIGN KEY (cliente_id) REFERENCES clientes(id),
    CONSTRAINT agendamentos_servico_id_fkey
        FOREIGN KEY (servico_id) REFERENCES servicos(id)
);

CREATE TABLE bloqueios (
    id BIGINT NOT NULL DEFAULT nextval('bloqueios_id_seq'::regclass),
    data DATE NOT NULL,
    horario TIME WITHOUT TIME ZONE,
    barbeiro_id BIGINT,
    motivo VARCHAR(255),
    CONSTRAINT bloqueios_pkey PRIMARY KEY (id)
);

CREATE TABLE dias_disponiveis (
    id BIGINT NOT NULL DEFAULT nextval('dias_disponiveis_id_seq'::regclass),
    data DATE NOT NULL,
    barbeiro_id BIGINT NOT NULL,
    motivo VARCHAR(255),
    horario TIME WITHOUT TIME ZONE,
    CONSTRAINT dias_disponiveis_pkey PRIMARY KEY (id)
);

ALTER SEQUENCE admins_id_seq OWNED BY admins.id;
ALTER SEQUENCE agendamentos_id_seq OWNED BY agendamentos.id;
ALTER SEQUENCE barbeiros_id_seq OWNED BY barbeiros.id;
ALTER SEQUENCE bloqueios_id_seq OWNED BY bloqueios.id;
ALTER SEQUENCE clientes_id_seq OWNED BY clientes.id;
ALTER SEQUENCE dias_disponiveis_id_seq OWNED BY dias_disponiveis.id;
ALTER SEQUENCE servicos_id_seq OWNED BY servicos.id;

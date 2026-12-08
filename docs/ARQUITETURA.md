# Arquitetura e modelo de dados

O backend monolítico em camadas mantém os contratos REST e as regras transacionais num único processo. A SPA Angular é publicada separadamente no Render e consome a API por HTTPS. PostgreSQL é a fonte de verdade.

```mermaid
flowchart LR
  C[Cliente ou equipe] --> W[Angular SPA]
  W -->|REST / HTTPS| S[Security / JWT]
  S --> D[Controllers / DTOs]
  D --> B[Services / transações]
  B --> R[Repositories]
  R -->|JDBC / TLS| P[(PostgreSQL)]
  B -. Evento confirmado .-> N[Web Push]
  N --> SW[Service Worker]
```

## Modelo relacional

O diagrama representa relações funcionais. As relações por `admins.barbeiro_id`, `bloqueios.barbeiro_id` e `dias_disponiveis.barbeiro_id` são vínculos da aplicação; o SQL histórico de V1 não declara todas elas como chaves estrangeiras. As demais FKs estão nas migrations indicadas.

```mermaid
erDiagram
  BARBEIROS ||--o{ SERVICOS : oferece
  BARBEIROS ||--o{ AGENDAMENTOS : atende
  CLIENTES ||--o{ AGENDAMENTOS : reserva
  SERVICOS ||--o{ AGENDAMENTOS : selecionado
  BARBEIROS o|--o{ ADMINS : vinculo
  BARBEIROS ||--o{ DIAS_DISPONIVEIS : libera
  BARBEIROS o|--o{ BLOQUEIOS : bloqueia
  BLOQUEIOS ||--o{ BLOQUEIO_AGENDAMENTOS : afeta
  AGENDAMENTOS ||--o{ BLOQUEIO_AGENDAMENTOS : registro
  ADMINS ||--o{ PUSH_DISPOSITIVOS : inscreve
  BARBEIROS {
    bigint id PK
    string nome
    boolean ativo
  }
  SERVICOS {
    bigint id PK
    bigint barbeiro_id FK
    string nome
    decimal preco
    int duracao_minutos
    boolean ativo
  }
  AGENDAMENTOS {
    bigint id PK
    bigint barbeiro_id FK
    bigint cliente_id FK
    bigint servico_id FK
    datetime data_hora
    int duracao_minutos
    string status
    int frequencia_retorno_dias
    datetime retorno_tentativa_em
    datetime retorno_notificado_em
  }
  CLIENTES {
    bigint id PK
    string nome
    string telefone
  }
  ADMINS {
    bigint id PK
    bigint barbeiro_id
    string usuario
    string senha
    string role
    boolean ativo
  }
  BLOQUEIOS {
    bigint id PK
    bigint barbeiro_id
    date data
    time horario
    time fim_horario
    string modalidade
  }
  DIAS_DISPONIVEIS {
    bigint id PK
    bigint barbeiro_id
    date data
    time horario
  }
  BLOQUEIO_AGENDAMENTOS {
    bigint id PK
    bigint bloqueio_id FK
    bigint agendamento_id FK
    string status
  }
  PUSH_DISPOSITIVOS {
    bigint id PK
    bigint admin_id FK
    string endpoint
  }
```

A duração é um snapshot no agendamento. O cálculo trabalha com intervalos semiabertos: reservas adjacentes não conflitam; uma duração legada inválida é tratada de forma conservadora. Locks por barbeiro, em ordem crescente nos reagendamentos cruzados, serializam a validação e gravação.

Na versão candidata, a migration V10 acrescenta três campos opcionais à reserva para frequência, última tentativa e aceitação do lembrete pelo provedor. O processamento ocorre durante a atividade normal da API, sem agendador permanente. Veja [lembretes de retorno](LEMBRETES_RETORNO.md).

O módulo `RegrasDisponibilidade` concentra as funções puras de grade, cobertura de liberações e conflitos. No Angular, funções de calendário, datas, formatação e contatos estão separadas dos componentes, com testes dedicados. O serviço de reserva continua responsável pelos limites transacionais.

# Alquimista Barbearia — Sistema de agendamento online

**Java · Spring Boot · Angular · PostgreSQL**

[![Quality checks](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml/badge.svg?branch=main)](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml)

Sistema Full Stack desenvolvido para atender a uma necessidade real de uma barbearia em Teresina (PI): organizar a agenda, evitar conflitos de horários e facilitar o atendimento. A aplicação está publicada em produção, com agendamento público e painel individual por profissional.

**[Aplicação em produção](https://alquimista-barbearia.onrender.com/)** · **[Vídeo demonstrativo](https://youtu.be/Fw21hxwDbWc)** · [English](README.en.md) · [API REST](docs/API.md) · [Fidelização de clientes](#fidelização-de-clientes--lembretes-de-retorno) · [Cartão fidelidade](#cartão-fidelidade-digital--10-cortes--1-grátis) · [Executar localmente](#executar-localmente)

### Grade de horários e calendário
Os horários oferecidos ao cliente seguem uma grade de 45 minutos a partir da abertura de cada turno (09:00, 09:45, 10:30, 11:15; 14:00, 14:45, …). A duração real do serviço determina quais inícios cabem no expediente; reservas anteriores mantêm seu horário e duração histórica. Liberações excepcionais e bloqueios continuam respeitados. O calendário risca e desabilita datas sem horários para o profissional e serviço escolhidos, sem divulgar dados de clientes. Durante a consulta mensal, a seleção aguarda a confirmação; em caso de falha, o próprio calendário oferece nova tentativa. A disponibilidade diária é reconsultada antes da escolha. O painel e os clientes antigos da API mantêm a validação de sobreposição e compatibilidade com horários previamente aceitos; não há alteração de dados ou schema.

## Demonstração

<a href="https://youtu.be/Fw21hxwDbWc"><img src="https://i.ytimg.com/vi/Fw21hxwDbWc/hqdefault.jpg" alt="Assistir à demonstração da Alquimista Barbearia no YouTube"></a>

**[▶ Assistir no YouTube — 4K · 1 min 11 s](https://youtu.be/Fw21hxwDbWc)**

Reserva, confirmação, painel individual, responsividade e temas claro e escuro. O vídeo utiliza uma instância local com dados fictícios, sem interferir na agenda comercial.

## Agendamento público

Escolha de profissional, serviço e horário com disponibilidade calculada conforme a duração do atendimento. Interface responsiva com temas claro e escuro.

### Calendário — dias indisponíveis

Datas sem horários para o profissional e o serviço selecionados aparecem riscadas e não podem ser selecionadas. A legenda orienta o cliente a escolher uma data disponível. A captura abaixo foi gerada no teste automatizado de navegador, com dados fictícios e sem efetuar reservas reais.

<p align="center"><img src="docs/screenshots/calendario-indisponivel-390.png" alt="Calendário de agendamento no celular com datas indisponíveis riscadas e desabilitadas e legenda explicativa"></p>

**Desktop — tema escuro**

<p align="center"><img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" alt="Desktop — tema escuro"></p>

**Desktop — tema claro**

<p align="center"><img src="docs/screenshots/agendamento-claro-desktop-ouro.png" alt="Desktop — tema claro"></p>

**Celular — tema escuro**

<p align="center"><img src="docs/screenshots/agendamento-escuro-mobile-ouro.png" alt="Celular — tema escuro"></p>

**Celular — tema claro**

<p align="center"><img src="docs/screenshots/agendamento-claro-mobile-ouro.png" alt="Celular — tema claro"></p>

## Minha contribuição

Defini os requisitos e as prioridades do projeto a partir das necessidades da barbearia, incluindo a duração variável dos serviços, o isolamento das agendas por profissional e a experiência de agendamento no celular. Acompanhei a evolução do sistema, reproduzi problemas de uso e validei ajustes na interface e nos fluxos de agendamento.

## Feedback do estabelecimento

Confirmação da adoção do sistema, feedback recebido e anúncio do lançamento pelo estabelecimento. Imagens tratadas a partir das capturas originais, com informações privadas ocultadas.

<table>
<tr><th>Feedback e identidade visual</th><th>Confirmação de uso</th><th>Anúncio do lançamento</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/02-feedback-logo-aprovado-final.png" width="260" alt="Feedback sobre o sistema e solicitação da logo"></td><td align="center" valign="top"><img src="docs/screenshots/01-confirmacao-uso-aprovado-final.png" width="260" alt="Conversa sobre confirmação de uso do sistema"></td><td align="center" valign="top"><img src="docs/screenshots/03-anuncio-lancamento-aprovado-final.png" width="260" alt="Anúncio do lançamento do agendamento online"></td></tr>
</table>

**Sugestão de melhoria recebida após a adoção do sistema:** lembretes de retorno conforme a frequência de corte escolhida pelo cliente (15, 20 ou 30 dias).

<p align="center">
  <img src="docs/screenshots/feedback-lembrete-retorno.webp" width="420" alt="Feedback do estabelecimento solicitando lembretes de retorno conforme a frequência de corte">
</p>

A frequência opcional foi publicada em 08/12/2026. O barbeiro recebe lembretes recorrentes até uma nova reserva válida com o mesmo profissional. O painel de fidelização já inclui clientes antigos e a contagem de dias desde a última data agendada. Os avisos nos marcos de 15, 20, 25 e 30 dias para clientes sem frequência estão em produção. O [processamento agendado gratuito](docs/LEMBRETES_AGENDADOS.md) está configurado; a primeira execução real ainda precisa ser validada. Não há envio automático ao cliente nem keep-alive. Recebimento em aparelho físico ainda pendente.

[Ver galeria completa](docs/GALERIA.md#feedback-do-estabelecimento).

## Fidelização de clientes — lembretes de retorno

**Diferencial comercial:** evolução solicitada pelo estabelecimento para incentivar o retorno de clientes no momento adequado, sem transformar a agenda em um alarme genérico.

O cliente pode escolher uma frequência de corte de **15, 20 ou 30 dias**. O sistema acompanha cada cliente em ordem cronológica, por profissional, e considera somente o agendamento válido mais recente. Ao registrar uma nova reserva, antes ou depois de um lembrete, o ciclo anterior deixa de ser elegível; se a nova reserva tiver frequência definida, o próximo prazo é calculado a partir da nova data agendada. Sem frequência na nova reserva, inicia-se um ciclo de marcos fixos: **15, 20, 25 e 30 dias**, contados da data agendada. Cada marco só é elegível no respectivo dia em Fortaleza; após 30 dias, não há novos avisos até outra reserva válida. O painel de fidelização inclui também os clientes antigos sem frequência, uma vez por profissional, e conta os dias corridos desde a última data agendada até hoje (horário de Fortaleza). Reservas futuras são distinguidas; não se presume comparecimento nem se atribui frequência aos registros antigos.

| Exemplo (dados fictícios, frequência de 15 dias) | Resultado |
| --- | --- |
| Atendimento agendado para 01/12 | Primeiro lembrete elegível em 16/12. |
| Cliente reserva em 10/12 um novo horário para 12/12 | O lembrete de 16/12 é invalidado. |
| Nova reserva para 12/12 com frequência de 15 dias | Próximo lembrete elegível em 27/12. |
| Cliente não agenda novamente | Novos lembretes respeitam o intervalo, sem acumular avisos antigos. |

| Exemplo (dados fictícios, sem frequência) | Resultado |
| --- | --- |
| Último agendamento válido em 01/12 | Avisos elegíveis em 16/12, 21/12, 26/12 e 31/12. |
| Nova reserva válida antes do próximo marco | O ciclo anterior é invalidado, inclusive se a nova data for futura. |
| Marco já aceito pelo provedor ou data ultrapassada | Não repetir nem acumular avisos perdidos. |
| Cliente não agenda novamente após o 30º dia | Marcos encerrados. |

O painel de ação abre em **Ação hoje**, priorizando os marcos de 30, 25, 20 e 15 dias e os vencimentos de frequência definida. Os cards clicáveis filtram os marcos exatos de hoje, próximos 7 dias, carteira completa, com/sem frequência, atrasados, reservas futuras e marcos encerrados. Os dias decorridos ficam em destaque, com próximo marco, prazo restante, última aceitação pelo provedor e acesso manual ao WhatsApp. Uma reserva futura exclui o cliente da ação imediata; continua visível na carteira. A opção pública de frequência permanece opcional; os avisos são internos ao barbeiro e não enviam mensagens automáticas ao cliente.

**Painel de ação — desktop (dados demonstrativos)**

<p align="center"><img src="docs/screenshots/admin-fidelizacao-acao-desktop.png" alt="Painel Fidelização: prioridades, filtros de 15, 20, 25 e 30 dias e lista de clientes fictícios"></p>

**Filtro de 25 dias — celular (dados demonstrativos)**

<p align="center"><img src="docs/screenshots/admin-fidelizacao-marco-mobile.png" alt="Fidelização no celular com filtro de 25 dias e acesso ao WhatsApp"></p>

O controle é individual: um novo agendamento não reinicia o ciclo de outros clientes. Reservas canceladas são desconsideradas; o profissional responsável recebe o Web Push e decide se entra em contato com o cliente. O histórico da agenda não é apagado nem reescrito.

O processamento é configurado para ocorrer diariamente às 08:00, 14:30 e 20:45 (Fortaleza) via Cloudflare Workers Free, independentemente do acesso ao painel. A entrega depende da disponibilidade da API, do provedor Web Push e do dispositivo inscrito; a primeira execução agendada e o recebimento físico ainda precisam ser confirmados. Não há mensagens automáticas ao cliente. A evolução reutiliza as marcas persistentes da migração V10 já aplicada: não exige nova migração, não preenche frequências retroativamente e não dispara marcos de datas passadas.

[Regras, testes e condições de publicação](docs/LEMBRETES_RETORNO.md). Os lembretes recorrentes, os marcos sem frequência e o painel de ação estão em produção.

## Cartão fidelidade digital — 10 cortes + 1 grátis

**Programa de fidelidade em produção:** cada atendimento pago e confirmado pelo barbeiro gera um carimbo, independentemente da quantidade de serviços que compõem a reserva. Ao acumular 10 carimbos, o cliente pode resgatar o 11º corte gratuitamente. O resgate consome 10 carimbos e não gera um novo; não há desconto financeiro automático.

- **Experiência do cliente:** após a reserva, a interface rola até o comprovante e apresenta o cartão personalizado com o nome do cliente, identidade visual da barbearia, progresso e histórico de serviços confirmados quando o acesso ao cartão está autorizado. Sem credencial válida, o cartão permanece protegido e orienta o cliente a solicitar seu link.
- **Confirmação individual ou em lote:** no painel de agendamentos, o profissional seleciona todas as reservas pendentes já encerradas da data, desmarca as que não devem ser confirmadas e registra os atendimentos pagos em uma única operação de interface. Resgates gratuitos e ausências são registrados individualmente. Falhas parciais permanecem selecionadas para revisão; cada registro é validado separadamente pela API.
- **Envio pelo WhatsApp:** em Fidelização, o barbeiro prepara um PNG personalizado e uma mensagem com o progresso do cliente. Em navegadores compatíveis, copia a imagem e abre diretamente a conversa correta; basta colar e enviar. Compartilhamento nativo e download do PNG permanecem disponíveis como alternativas. Não há envio automático nem contratação de API de mensagens.
- **Privacidade e auditoria:** a consulta do cartão é protegida por token aleatório de 256 bits, com hash SHA-256 armazenado, validade de 90 dias e verificação do telefone quando aplicável. A correção de comparecimento exige ADMIN autorizado, versão do registro e justificativa; os valores anterior e novo, autor e data são registrados em auditoria transacional.

| Evento | Efeito no cartão |
| --- | --- |
| Reserva criada ou horário passado sem confirmação | Nenhum carimbo |
| Atendimento pago confirmado | +1 carimbo |
| Atendimento não realizado | Nenhum carimbo |
| 10 atendimentos pagos confirmados | 1 recompensa disponível |
| Resgate do 11º corte | Consome 10 carimbos, sem gerar outro |
| Correção autorizada | Saldo recalculado conforme as regras, com trilha de auditoria |

A fidelidade por carimbos é independente dos lembretes de retorno. As regras de autorização, concorrência e idempotência impedem que confirmações duplicadas ou reservas de outro profissional gerem créditos indevidos. Agendamentos históricos não são considerados realizados automaticamente.

[Regras e operação do cartão](docs/cartao-fidelidade.md) · [Implementação e homologação (PR #14)](https://github.com/ltompson/alquimista-barbearia/pull/14)

### Galeria do cartão fidelidade

Capturas reais da homologação automatizada, com dados fictícios e sem informações pessoais de clientes.

**Cartão digital — PNG personalizado para WhatsApp (1200 × 882 px)**

<p align="center"><img src="docs/screenshots/fidelidade-cartao-whatsapp.png" alt="Cartão Alquimista com seis carimbos confirmados, dez cortes pagos e o décimo primeiro grátis"></p>

**Experiência do cliente — cartão personalizado após a reserva no celular**

<p align="center"><img src="docs/screenshots/fidelidade-cartao-reserva-mobile.png" alt="Cartão fidelidade novo com o nome do cliente de demonstração preenchido após o agendamento"></p>

**Painel de fidelização — progresso, histórico e envio direto pelo WhatsApp**

<p align="center"><img src="docs/screenshots/fidelidade-painel-envio-whatsapp.png" alt="Painel de fidelização com seis carimbos, histórico de serviços e botão Copiar imagem e abrir WhatsApp"></p>

**Agendamentos — confirmação de comparecimento em lote**

<p align="center"><img src="docs/screenshots/fidelidade-confirmacao-lote.png" alt="Selecionar todos os atendimentos elegíveis, desmarcar exceções e confirmar os selecionados"></p>

## Diferenciais de engenharia

O desafio central é manter as reservas consistentes mesmo quando clientes selecionam horários simultaneamente, sem comprometer a independência dos profissionais.

| Desafio | Solução implementada |
| --- | --- |
| Reservas simultâneas | Locks pessimistas por barbeiro e revalidação de disponibilidade dentro da transação de gravação. |
| Duração variável | Grade de cinco minutos, cálculo por intervalos e duração registrada na reserva, preservando o histórico. |
| Isolamento de dados | Validação de papel e vínculo na API; agendas, catálogos, bloqueios e liberações individuais. Cadastro global de clientes restrito à manutenção. |
| Comunicação com a equipe | Web Push após commit, com destinatários autorizados, VAPID e payload criptografado por inscrição. A reserva não depende da entrega do aviso. |
| Retenção de clientes | Frequência opcional de 15, 20 ou 30 dias; recorrência para frequência escolhida e marcos exatos de 15, 20, 25 e 30 dias sem frequência, com isolamento por profissional, cancelamento lógico e controle persistente de tentativas. |
| Fidelidade e comparecimento auditado | Saldo de carimbos calculado no backend, resgate validado, confirmação em lote com validação individual, correções com trilha de auditoria e link privado para consulta. |
| Hospedagem com recursos limitados | GraalVM Native Image homologada e fixada por digest, com pool de conexões dimensionado para a carga do estabelecimento. |

Reagendamentos cancelam a reserva original e criam a nova na mesma transação. Alterações no catálogo não modificam retroativamente as reservas. A interface trata falhas transitórias sem reenviar gravações automaticamente.

## Painel administrativo

A equipe administra a agenda, os serviços e a disponibilidade de cada profissional. As telas mostram autenticação, gestão de dados, regras de negócio e notificações.

**Login da equipe**

<p align="center"><img src="docs/screenshots/login-admin-escuro-mobile-ouro.png" alt="Login da equipe"></p>

**Agenda no celular**

<p align="center"><img src="docs/screenshots/admin-agendamentos-escuro-390-ouro.png" alt="Agenda no celular"></p>

**Agenda administrativa**

<p align="center"><img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" alt="Agenda administrativa"></p>

**Catálogo de serviços**

<p align="center"><img src="docs/screenshots/admin-servicos-escuro-1440-ouro.png" alt="Catálogo de serviços"></p>

**Gestão de profissionais**

<p align="center"><img src="docs/screenshots/admin-profissionais-escuro-1440-ouro.png" alt="Gestão de profissionais"></p>

**Notificações Web Push**

<p align="center"><img src="docs/screenshots/admin-notificacoes-escuro-1440-ouro.png" alt="Notificações Web Push"></p>

**Bloqueios de horários**

<p align="center"><img src="docs/screenshots/admin-bloqueios-escuro-1440-ouro.png" alt="Bloqueios de horários"></p>

**Liberações excepcionais**

<p align="center"><img src="docs/screenshots/admin-liberacao-escuro-1440-ouro.png" alt="Liberações excepcionais"></p>

| Cliente | Equipe |
| --- | --- |
| Escolha de profissional, serviço e horário disponível | Agenda individual, cancelamento e reagendamento |
| Confirmação, comprovante local e exportação para calendário | Catálogo individual e gestão da equipe por ADMIN |
| Localização, WhatsApp e rolagem suave até os dados | Bloqueios, liberações e contato manual via WhatsApp |
| Cartão fidelidade personalizado e consulta protegida | Confirmação individual/em lote, resgate e envio de PNG pelo WhatsApp |
| Layout responsivo e temas claro/escuro | PWA administrativa, notificações e recuperação de conta |

[Ver galeria completa, guia visual de notificações e feedback do estabelecimento](docs/GALERIA.md). As capturas da interface utilizam dados de demonstração.

## Arquitetura e tecnologias

```mermaid
flowchart LR
    C[Cliente / equipe] --> W[Angular SPA]
    W -->|HTTPS / REST| A[Spring Boot API]
    A -->|JPA / JDBC TLS| D[(PostgreSQL)]
    A -. Evento após commit .-> P[Web Push]
    P --> S[Service Worker]
```

| Camada | Tecnologias |
| --- | --- |
| Backend | Java 17 (target), Spring Boot 4, Spring MVC, Spring Data JPA, Hibernate |
| Frontend | Angular 22, TypeScript, Angular Material, RxJS |
| Persistência | PostgreSQL, migrations SQL |
| Segurança | Spring Security, JWT, BCrypt, HTTPS e TLS verify-full |
| Qualidade | JUnit, Mockito, JaCoCo, Vitest, GitHub Actions |
| Infraestrutura | Docker, GraalVM Native Image, GHCR, Render, Neon |

Monólito em camadas: controllers e DTOs definem os contratos HTTP, services concentram regras e transações, e repositories cuidam da persistência. O módulo `RegrasDisponibilidade` separa o cálculo de horários. A SPA e a API são publicadas separadamente.

Os planos gratuitos do Render e Neon evitam mensalidade, com o trade-off de retomadas após inatividade e limites de recursos. Consulte [arquitetura e modelo relacional](docs/ARQUITETURA.md), [OpenAPI](docs/openapi.json) e [segurança e privacidade](SECURITY.md) para detalhes e limitações.

## Testes e qualidade

**Homologação da entrega de fidelidade — 27/12/2026 (horário de Fortaleza)**

| Evidência | Resultado |
| --- | --- |
| Backend (JUnit, Mockito e PostgreSQL isolado) | 200 aprovados, 1 ignorado, 0 falhas |
| Frontend (Vitest) | 87 aprovados |
| QA de navegador (Chromium) | Cartão e agenda em 320, 390, 768 e 1440 px; rolagem, confirmação em lote, falhas parciais, PNG e redirecionamento simulado para o WhatsApp |
| GraalVM Native Image | Homologação com PostgreSQL descartável e TLS, incluindo regra de resgate, idempotência, autorização e correções |
| Auditorias | Dependências do frontend e runtime nativo aprovados |

[Pipeline Java/Angular e QA de navegador](https://github.com/ltompson/alquimista-barbearia/actions/runs/52199599413) · [Homologação nativa](https://github.com/ltompson/alquimista-barbearia/actions/runs/52198471038)

A integração foi testada com dados fictícios, sem envio real de mensagens a clientes. A entrega foi publicada com backup preventivo do Neon, sem migração adicional nem alteração dos agendamentos reais.

**Histórico de homologação anterior**

| Evidência | Homologação registrada em 04/12/2026 |
| --- | ---: |
| Backend (JUnit, Mockito e PostgreSQL) | 178 testes aprovados |
| Frontend (Vitest) | 67 testes aprovados |
| Imagem nativa (API, persistência, autorização, Web Push e TLS) | 125 verificações aprovadas |
| Cobertura de linhas do backend com integração | 74,49% |
| Cobertura de linhas do frontend | 51,12% |

Os números representam a homologação registrada, não métricas em tempo real. O GitHub Actions executa testes e cobertura na main e em pull requests, com relatórios disponíveis nos artefatos das execuções. O Dependabot propõe atualizações para revisão.

[Pipeline da entrega](https://github.com/ltompson/alquimista-barbearia/actions/runs/47351085168) · [Homologação nativa](https://github.com/ltompson/alquimista-barbearia/actions/runs/47349549661) · [Todos os workflows](https://github.com/ltompson/alquimista-barbearia/actions)

## Executar localmente

Pré-requisitos: Git e Docker com Compose v2. A demonstração cria um ambiente descartável com PostgreSQL, Spring Boot e Angular, incluindo dois profissionais e reservas fictícias.

```bash
git clone https://github.com/ltompson/alquimista-barbearia.git
cd alquimista-barbearia
docker compose -f compose.demo.yml up -d --build
```

Acesse [http://127.0.0.1:8090/](http://127.0.0.1:8090/). O [guia de demonstração](docs/DEMO_LOCAL.md) apresenta as contas exclusivamente locais, os comandos de testes e a limpeza do ambiente. Não realize reservas de teste no sistema comercial.

Para encerrar:

```bash
docker compose -f compose.demo.yml down
```

## Documentação complementar

| Assunto | Referência |
| --- | --- |
| Arquitetura e modelo de dados | [Arquitetura e ER](docs/ARQUITETURA.md) |
| API REST | [Referência](docs/API.md) · [OpenAPI](docs/openapi.json) |
| Agenda e catálogo individual | [Regras por barbeiro](docs/CATALOGO_E_AGENDA_POR_BARBEIRO.md) |
| Segurança e contas | [Segurança e privacidade](SECURITY.md) · [Contas](docs/CONTAS_E_RECUPERACAO.md) |
| Cartão fidelidade | [Regras, segurança e operação](docs/cartao-fidelidade.md) |
| Notificações | [Web Push](docs/WEB_PUSH.md) · [Lembretes de retorno](docs/LEMBRETES_RETORNO.md) · [Galeria](docs/GALERIA.md) |
| Desenvolvimento, testes e deploy | [Demo local](docs/DEMO_LOCAL.md) · [Homologação nativa](native/README.md) · [Infraestrutura](docs/NEON_FREE_DEPLOY.md) · [Migrations](docs/migrations-proposta) |

[Licença](LICENSE) · [Avisos de terceiros](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt)

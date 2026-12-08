# Alquimista Barbearia — Sistema de agendamento online

**Java · Spring Boot · Angular · PostgreSQL**

[![Quality checks](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml/badge.svg?branch=main)](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml)

Sistema Full Stack desenvolvido para atender a uma necessidade real de uma barbearia em Teresina (PI): organizar a agenda, evitar conflitos de horários e facilitar o atendimento. A aplicação está publicada em produção, com agendamento público e painel individual por profissional.

**[Aplicação em produção](https://alquimista-barbearia.onrender.com/)** · **[Vídeo demonstrativo](https://youtu.be/Fw21hxwDbWc)** · [English](README.en.md) · [API REST](docs/API.md) · [Fidelização de clientes](#fidelização-de-clientes--lembretes-de-retorno) · [Executar localmente](#executar-localmente)

## Demonstração

<a href="https://youtu.be/Fw21hxwDbWc"><img src="https://i.ytimg.com/vi/Fw21hxwDbWc/hqdefault.jpg" width="560" alt="Assistir à demonstração da Alquimista Barbearia no YouTube"></a>

**[▶ Assistir no YouTube — 4K · 1 min 11 s](https://youtu.be/Fw21hxwDbWc)**

Reserva, confirmação, painel individual, responsividade e temas claro e escuro. O vídeo utiliza uma instância local com dados fictícios, sem interferir na agenda comercial.

## Agendamento público

Escolha de profissional, serviço e horário com disponibilidade calculada conforme a duração do atendimento. Interface responsiva com temas claro e escuro.

<table>
<tr><th>Desktop — tema escuro</th><th>Desktop — tema claro</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" width="460" alt="Desktop — tema escuro"></td><td align="center" valign="top"><img src="docs/screenshots/agendamento-claro-desktop-ouro.png" width="460" alt="Desktop — tema claro"></td></tr>
</table>

<table>
<tr><th>Celular — tema escuro</th><th>Celular — tema claro</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/agendamento-escuro-mobile-ouro.png" width="260" alt="Celular — tema escuro"></td><td align="center" valign="top"><img src="docs/screenshots/agendamento-claro-mobile-ouro.png" width="260" alt="Celular — tema claro"></td></tr>
</table>

## Minha contribuição

Defini os requisitos e as prioridades do projeto a partir das necessidades da barbearia, incluindo a duração variável dos serviços, o isolamento das agendas por profissional e a experiência de agendamento no celular. Acompanhei a evolução do sistema, reproduzi problemas de uso e validei ajustes na interface e nos fluxos de agendamento. O desenvolvimento, os testes automatizados e a documentação contaram com apoio substancial de ferramentas de IA.

## Feedback do estabelecimento

Confirmação da adoção do sistema, feedback recebido e anúncio do lançamento pelo estabelecimento. Imagens tratadas com IA a partir das capturas originais, com informações privadas ocultadas.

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

<p align="center"><img src="docs/screenshots/admin-fidelizacao-acao-desktop.png" width="900" alt="Painel Fidelização: prioridades, filtros de 15, 20, 25 e 30 dias e lista de clientes fictícios"></p>

**Filtro de 25 dias — celular (dados demonstrativos)**

<p align="center"><img src="docs/screenshots/admin-fidelizacao-marco-mobile.png" width="340" alt="Fidelização no celular com filtro de 25 dias e acesso ao WhatsApp"></p>

O controle é individual: um novo agendamento não reinicia o ciclo de outros clientes. Reservas canceladas são desconsideradas; o profissional responsável recebe o Web Push e decide se entra em contato com o cliente. O histórico da agenda não é apagado nem reescrito.

O processamento é configurado para ocorrer diariamente às 08:00, 14:30 e 20:45 (Fortaleza) via Cloudflare Workers Free, independentemente do acesso ao painel. A entrega depende da disponibilidade da API, do provedor Web Push e do dispositivo inscrito; a primeira execução agendada e o recebimento físico ainda precisam ser confirmados. Não há mensagens automáticas ao cliente. A evolução reutiliza as marcas persistentes da migração V10 já aplicada: não exige nova migração, não preenche frequências retroativamente e não dispara marcos de datas passadas.

[Regras, testes e condições de publicação](docs/LEMBRETES_RETORNO.md). Os lembretes recorrentes, os marcos sem frequência e o painel de ação estão em produção.

## Diferenciais de engenharia

O desafio central é manter as reservas consistentes mesmo quando clientes selecionam horários simultaneamente, sem comprometer a independência dos profissionais.

| Desafio | Solução implementada |
| --- | --- |
| Reservas simultâneas | Locks pessimistas por barbeiro e revalidação de disponibilidade dentro da transação de gravação. |
| Duração variável | Grade de cinco minutos, cálculo por intervalos e duração registrada na reserva, preservando o histórico. |
| Isolamento de dados | Validação de papel e vínculo na API; agendas, catálogos, bloqueios e liberações individuais. Cadastro global de clientes restrito à manutenção. |
| Comunicação com a equipe | Web Push após commit, com destinatários autorizados, VAPID e payload criptografado por inscrição. A reserva não depende da entrega do aviso. |
| Retenção de clientes | Frequência opcional de 15, 20 ou 30 dias; recorrência para frequência escolhida e marcos exatos de 15, 20, 25 e 30 dias sem frequência, com isolamento por profissional, cancelamento lógico e controle persistente de tentativas. |
| Hospedagem com recursos limitados | GraalVM Native Image homologada e fixada por digest, com pool de conexões dimensionado para a carga do estabelecimento. |

Reagendamentos cancelam a reserva original e criam a nova na mesma transação. Alterações no catálogo não modificam retroativamente as reservas. A interface trata falhas transitórias sem reenviar gravações automaticamente.

## Painel administrativo

A equipe administra a agenda, os serviços e a disponibilidade de cada profissional. As telas mostram autenticação, gestão de dados, regras de negócio e notificações.

<table>
<tr><th>Login da equipe</th><th>Agenda no celular</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/login-admin-escuro-mobile-ouro.png" width="260" alt="Login da equipe"></td><td align="center" valign="top"><img src="docs/screenshots/admin-agendamentos-escuro-390-ouro.png" width="260" alt="Agenda no celular"></td></tr>
</table>

<table>
<tr><th>Agenda administrativa</th><th>Catálogo de serviços</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" width="460" alt="Agenda administrativa"></td><td align="center" valign="top"><img src="docs/screenshots/admin-servicos-escuro-1440-ouro.png" width="460" alt="Catálogo de serviços"></td></tr>
</table>

<table>
<tr><th>Gestão de profissionais</th><th>Notificações Web Push</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/admin-profissionais-escuro-1440-ouro.png" width="460" alt="Gestão de profissionais"></td><td align="center" valign="top"><img src="docs/screenshots/admin-notificacoes-escuro-1440-ouro.png" width="460" alt="Notificações Web Push"></td></tr>
</table>

<table>
<tr><th>Bloqueios de horários</th><th>Liberações excepcionais</th></tr>
<tr><td align="center" valign="top"><img src="docs/screenshots/admin-bloqueios-escuro-1440-ouro.png" width="460" alt="Bloqueios de horários"></td><td align="center" valign="top"><img src="docs/screenshots/admin-liberacao-escuro-1440-ouro.png" width="460" alt="Liberações excepcionais"></td></tr>
</table>

| Cliente | Equipe |
| --- | --- |
| Escolha de profissional, serviço e horário disponível | Agenda individual, cancelamento e reagendamento |
| Confirmação, comprovante local e exportação para calendário | Catálogo individual e gestão da equipe por ADMIN |
| Localização, WhatsApp e rolagem suave até os dados | Bloqueios, liberações e contato manual via WhatsApp |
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
| Notificações | [Web Push](docs/WEB_PUSH.md) · [Lembretes de retorno](docs/LEMBRETES_RETORNO.md) · [Galeria](docs/GALERIA.md) |
| Desenvolvimento, testes e deploy | [Demo local](docs/DEMO_LOCAL.md) · [Homologação nativa](native/README.md) · [Infraestrutura](docs/NEON_FREE_DEPLOY.md) · [Migrations](docs/migrations-proposta) |

[Licença](LICENSE) · [Avisos de terceiros](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt)

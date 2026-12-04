# Alquimista Barbearia

[English](README.en.md) · [Demo local](docs/DEMO_LOCAL.md) · [API (OpenAPI)](docs/API.md) · [Modelo de dados](docs/ARQUITETURA.md)

[![Quality checks](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml/badge.svg?branch=main)](https://github.com/ltompson/alquimista-barbearia/actions/workflows/quality.yml)

<table>
<tr>
<td align="center">
  <img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" width="420" alt="Tela de agendamento da Alquimista Barbearia"><br>
  <sub><b>Agendamento online</b></sub>
</td>
<td align="center">
  <img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" width="420" alt="Painel administrativo da Alquimista Barbearia"><br>
  <sub><b>Painel administrativo</b></sub>
</td>
</tr>
</table>

Sistema de agendamento desenvolvido para uma barbearia em Teresina (PI). Os clientes consultam a disponibilidade dos profissionais e reservam um atendimento pela web. Cada barbeiro administra sua própria agenda, catálogo de serviços e exceções ao horário de funcionamento em um painel restrito.

**[Acessar a aplicação](https://alquimista-barbearia.onrender.com/)** · [Painel administrativo](https://alquimista-barbearia.onrender.com/admin/login) (login necessário)

## Demonstração em vídeo

[![Demonstração da Alquimista Barbearia — assistir no YouTube](https://i.ytimg.com/vi/F7TfkO9iWEE/hqdefault.jpg)](https://youtu.be/F7TfkO9iWEE)

**[▶ Assistir no YouTube — 1 min 12 s](https://youtu.be/F7TfkO9iWEE)**

Agendamento, confirmação, painel individual e responsividade no computador e no celular, com os temas claro e escuro. Demonstração local com dados fictícios.

## Experimente sem usar a agenda comercial

O ambiente local de demonstração inclui dois profissionais, catálogos e reservas fictícias. Não se conecta ao banco da barbearia.

```bash
docker compose -f compose.demo.yml up -d --build
```

Abra http://127.0.0.1:8090/. O [guia de demonstração](docs/DEMO_LOCAL.md) apresenta as contas fictícias e a limpeza do ambiente. Não use a produção para reservar horários de teste.

## Contexto

O projeto atende a uma necessidade real de uma barbearia: substituir a organização manual dos horários por uma agenda online, sem mensalidade de software. A implementação evoluiu a partir do retorno do estabelecimento, com duração real dos serviços, bloqueios de agenda e avisos no celular.

O principal desafio técnico é garantir a consistência das reservas quando vários clientes consultam e selecionam horários simultaneamente.

## Funcionalidades

| Cliente | Administração |
| --- | --- |
| Escolha do profissional e consulta do catálogo individual | Agenda individual por data |
| Disponibilidade conforme a duração do serviço | Cancelamento e reagendamento |
| Confirmação e comprovante local da reserva | Catálogo individual e gestão da equipe por ADMIN |
| Exportação do comprovante para calendário | Bloqueios e liberações excepcionais |
| Localização e botão flutuante do WhatsApp | Contato manual via WhatsApp por agendamento |
| Rolagem suave até os dados após selecionar um horário | Notificações Web Push por profissional e dispositivo |
| | Gestão de contas, alteração e recuperação de senha |

## Arquitetura

```mermaid
flowchart LR
    U[Cliente / Equipe] --> W[Angular SPA]
    W -->|HTTPS / REST| A[Spring Boot API]
    A -->|JPA / JDBC over TLS| D[(PostgreSQL)]
```

| Camada | Tecnologias |
| --- | --- |
| Frontend | Angular 22, TypeScript, Angular Material, RxJS |
| Backend | Java 17, Spring Boot 4, Spring MVC |
| Persistência | PostgreSQL, Spring Data JPA, Hibernate |
| Autenticação | Spring Security, JWT, BCrypt |
| Testes | JUnit, Mockito, JaCoCo, Vitest, integração PostgreSQL |
| Infraestrutura | Docker, GraalVM Native Image, GitHub Actions, Render e Neon |

A API é um monólito em camadas: controllers recebem e validam os contratos HTTP, services concentram as regras de negócio e repositories cuidam da persistência. A SPA é publicada separadamente da API.

### Decisões técnicas

- **Disponibilidade e concorrência.** O backend trabalha com intervalos de tempo e locks pessimistas por profissional. A disponibilidade é revalidada na transação que grava o agendamento; uma consulta anterior do cliente não garante a reserva.
- **Duração preservada.** A duração é copiada para o agendamento na criação. Alterar o catálogo não muda retroativamente o tempo reservado. O reagendamento cancela a reserva original e cria a nova na mesma transação.
- **Autorização e isolamento.** ADMIN vinculado e FUNCIONARIO acessam somente os agendamentos, serviços, bloqueios e liberações do próprio profissional. ADMIN mantém a gestão da equipe; uma conta administrativa sem vínculo permite manutenção global. A API valida o vínculo autenticado, não confia nos identificadores enviados pela interface e invalida sessões anteriores quando o vínculo muda. DTOs públicos omitem dados pessoais. O cadastro global de clientes é exclusivo da manutenção.
- **Catálogo individual.** Cada profissional define serviços, preços e durações. A API valida se o serviço pertence ao barbeiro escolhido. A retirada de um serviço desativa seu registro para preservar o histórico das reservas.
- **Falhas transitórias.** A interface trata a retomada da API sem confirmar reservas prematuramente. Somente leituras são repetidas automaticamente; uma gravação não é reenviada sem confirmação do usuário.
- **Infraestrutura.** A compilação nativa busca reduzir a latência de inicialização e o consumo de memória. O pool de conexões é dimensionado para a carga do estabelecimento.

Os horários de início seguem uma grade de cinco minutos. O atendimento precisa caber integralmente no expediente, respeitando pausas, bloqueios e reservas existentes. O contato pelo WhatsApp é iniciado pelo painel, com envio manual pelo operador.

### Notificações: arquitetura e entrega

Notificações de criação, cancelamento e reagendamento podem chegar ao dispositivo mesmo com o painel fechado. O envio ocorre após a confirmação da reserva, sem depender de polling ou serviço de mensageria pago.

```mermaid
sequenceDiagram
    participant C as Cliente / equipe
    participant A as API Spring Boot
    participant D as PostgreSQL
    participant P as Provedor Web Push
    participant W as Service Worker
    C->>A: Criar, cancelar ou reagendar
    A->>D: Validar e persistir transação
    D-->>A: Commit confirmado
    A-->>C: Resposta HTTP
    Note over A: Envio assíncrono, fora da transação
    A->>D: Consultar inscrições autorizadas
    A->>P: VAPID + payload criptografado
    P-->>W: Evento push
    W->>W: Exibir notificação
```

| Componente | Responsabilidade |
| --- | --- |
| PWA / Manifest | Instalação e abertura do painel web |
| Push API | Inscrição do navegador e chaves por dispositivo |
| Service Worker | Recebimento em segundo plano e abertura da agenda |
| VAPID (RFC 8292) | Autenticação da aplicação junto ao provedor |
| RFC 8291 / JCA | ECDH P-256, HKDF-SHA-256 e AES-128-GCM para criptografia por inscrição |
| Spring Boot / PostgreSQL | Eventos após commit, preferências, escopo de acesso e revogação |

Os avisos de agenda são enviados somente a dispositivos inscritos de contas ativas vinculadas ao profissional do atendimento, conforme as preferências individuais. O payload inclui serviço, data e intervalo; o nome do cliente é opcional, e o telefone fica restrito ao painel. A fila em memória não garante entrega em caso de reinício ou saturação. A reserva independe do resultado do push. O aviso genérico foi validado no Android e o conteúdo detalhado em homologação.

## Agendamento público

Seleção do profissional, serviço do catálogo individual e horário disponível, com resumo de preço e duração antes da confirmação. Ao selecionar um horário, a página rola suavemente até a seção de dados do cliente no celular e no desktop, respeitando a preferência por movimento reduzido. O WhatsApp fica acessível no canto inferior direito.

### Desktop

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/agendamento-claro-desktop-ouro.png" width="460" alt="Agendamento no desktop — tema claro"></td><td><img src="docs/screenshots/agendamento-escuro-desktop-ouro.png" width="460" alt="Agendamento no desktop — tema escuro"></td></tr>
</table>

### Celular

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/agendamento-claro-mobile-ouro.png" width="320" alt="Agendamento no celular — tema claro"></td><td><img src="docs/screenshots/agendamento-escuro-mobile-ouro.png" width="320" alt="Agendamento no celular — tema escuro"></td></tr>
</table>

### Após selecionar o horário

<table>
<tr><th>Desktop</th><th>Celular</th></tr>
<tr><td><img src="docs/screenshots/agendamento-dados-desktop-20261204.png" width="460" alt="Desktop após selecionar o horário, com os campos de nome e telefone visíveis"></td><td><img src="docs/screenshots/agendamento-dados-mobile-20261204.png" width="320" alt="Celular após selecionar o horário, com os campos de nome e telefone visíveis"></td></tr>
</table>

As capturas públicas demonstram a interface com profissionais e serviços fictícios.

## Painel administrativo

A agenda e as operações individuais da equipe em temas claro e escuro. Cada profissional gerencia seu próprio catálogo, bloqueios, liberações e agendamentos.

### Login da equipe

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/login-admin-claro-mobile-ouro.png" width="320" alt="Login administrativo — tema claro"></td><td><img src="docs/screenshots/login-admin-escuro-mobile-ouro.png" width="320" alt="Login administrativo — tema escuro"></td></tr>
</table>

### Agenda

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-agendamentos-claro-1440-ouro.png" width="460" alt="Agenda — tema claro"></td><td><img src="docs/screenshots/admin-agendamentos-escuro-1440-ouro.png" width="460" alt="Agenda — tema escuro"></td></tr>
</table>

### Agenda no celular

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-agendamentos-claro-390-ouro.png" width="320" alt="Agenda no celular — tema claro"></td><td><img src="docs/screenshots/admin-agendamentos-escuro-390-ouro.png" width="320" alt="Agenda no celular — tema escuro"></td></tr>
</table>

### Serviços

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-servicos-claro-1440-ouro.png" width="460" alt="Serviços — tema claro"></td><td><img src="docs/screenshots/admin-servicos-escuro-1440-ouro.png" width="460" alt="Serviços — tema escuro"></td></tr>
</table>

### Profissionais

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-profissionais-claro-1440-ouro.png" width="460" alt="Profissionais — tema claro"></td><td><img src="docs/screenshots/admin-profissionais-escuro-1440-ouro.png" width="460" alt="Profissionais — tema escuro"></td></tr>
</table>

### Bloqueios

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-bloqueios-claro-1440-ouro.png" width="460" alt="Bloqueios — tema claro"></td><td><img src="docs/screenshots/admin-bloqueios-escuro-1440-ouro.png" width="460" alt="Bloqueios — tema escuro"></td></tr>
</table>

### Liberações

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-liberacao-claro-1440-ouro.png" width="460" alt="Liberações — tema claro"></td><td><img src="docs/screenshots/admin-liberacao-escuro-1440-ouro.png" width="460" alt="Liberações — tema escuro"></td></tr>
</table>

### Notificações

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-notificacoes-claro-1440-ouro.png" width="460" alt="Notificações — tema claro"></td><td><img src="docs/screenshots/admin-notificacoes-escuro-1440-ouro.png" width="460" alt="Notificações — tema escuro"></td></tr>
</table>

#### Preferências de notificação no celular

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-notificacoes-claro-390-ouro.png" width="320" alt="Preferências de notificações no celular — tema claro"></td><td><img src="docs/screenshots/admin-notificacoes-escuro-390-ouro.png" width="320" alt="Preferências de notificações no celular — tema escuro"></td></tr>
</table>

### Minha conta

Administradores e funcionários podem alterar a própria senha, confirmando a senha atual, e gerar um código de recuperação de uso único. O código deve ser guardado em local seguro e pode ser usado na opção **Esqueci minha senha**, na tela de login. A troca ou recuperação da senha invalida as sessões anteriores.

A criação de um novo administrador é exclusiva de ADMIN e exige confirmação da senha atual. Cada administrador possui credenciais independentes, permitindo separar o acesso operacional do acesso de manutenção.

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-conta-claro-1440-ouro.png" width="460" alt="Minha conta — tema claro"></td><td><img src="docs/screenshots/admin-conta-escuro-1440-ouro.png" width="460" alt="Minha conta — tema escuro"></td></tr>
</table>

As capturas da agenda e do painel utilizam dados de demonstração.

## Aplicativo web e tela de abertura

A página pública e o painel compartilham a mesma animação de abertura, com identificação conforme a área acessada e suporte à preferência por movimento reduzido.

<p align="center">
  <img src="docs/screenshots/abertura-publica-mobile.png" width="320" alt="Tela de abertura compartilhada pelo agendamento público e painel administrativo">
</p>

[Ícone do aplicativo web](docs/screenshots/icone-pwa-v2.png).

## Instalação e ativação das notificações

![Guia em quatro etapas para ativar as notificações no celular](docs/screenshots/ativacao-notificacoes.svg)

**Ativação no Android — demonstração da interface**

![Fluxo de ativação de notificações: menu administrativo, preferências do dispositivo e envio de teste](docs/screenshots/ativacao-android-simulacao-ouro.png)

**Instalação pelo Chrome no Android**

<table>
<tr><th>1. Abra o menu</th><th>2. Selecione a instalação</th><th>3. Confirme</th></tr>
<tr><td><img src="docs/screenshots/tutorial-01-menu-chrome.png" width="260" alt="Abra o menu do Chrome"></td><td><img src="docs/screenshots/tutorial-02-instalar-e-criar-atalho.png" width="260" alt="Selecione Instalar e criar atalho"></td><td><img src="docs/screenshots/tutorial-03-confirmar-instalacao.png" width="260" alt="Selecione Instalar"></td></tr>
</table>

**Permissões de notificação no Android — passo a passo**

![Tutorial de ativação das notificações do aplicativo Alquimista nas configurações do Android](docs/screenshots/tutorial-permissoes-android-alquimista.png)

No Android, a instalação é opcional em navegadores compatíveis; no iOS 16.4 ou superior, adicione o painel à Tela de Início. Consulte o [guia Web Push](docs/WEB_PUSH.md) para configuração e manutenção.

## Feedback do estabelecimento

<p align="center">
  <img src="docs/screenshots/depoimento-barbeiro.webp" width="320" alt="Mensagem de agradecimento do estabelecimento, com trechos anteriores ocultados">
</p>

## Testes e qualidade

A suíte cobre regras de disponibilidade, concorrência, autenticação, autorização, persistência e componentes da interface. O workflow de qualidade executa testes e cobertura do backend e frontend na branch principal e nos pull requests, além da auditoria npm de dependências de runtime. Os relatórios são anexados às execuções; o Dependabot propõe atualizações para revisão.

```powershell
# Backend
cd agendamentos
.\mvnw.cmd -B verify
```

```bash
# Frontend (a partir da raiz)
cd barbearia-frontend
npm ci
npm test -- --watch=false --coverage --coverage-reporters=html --coverage-reporters=text-summary --coverage-reporters=lcov
npm run build
```

Os relatórios de cobertura ficam em `agendamentos/target/site/jacoco/` e `barbearia-frontend/coverage/`. Os testes PostgreSQL de integração usam um banco dedicado e são opt-in. A [homologação nativa](native/README.md) utiliza PostgreSQL descartável e verifica persistência, operações HTTP e TLS.

## Infraestrutura

Frontend no Render Static Sites, API no Render Free e PostgreSQL no Neon Free. A imagem GraalVM publicada no GHCR é fixada por digest, após build e homologação. A escolha evita mensalidade, com o trade-off da latência de retomada dos serviços ociosos e das franquias dos planos gratuitos.

## Documentação

- [Demonstração local e execução](docs/DEMO_LOCAL.md)
- [Arquitetura e modelo relacional](docs/ARQUITETURA.md)
- [API REST e especificação OpenAPI](docs/API.md)
- [Segurança e privacidade](SECURITY.md)

- [Hospedagem e operação](docs/NEON_FREE_DEPLOY.md)
- [Build e homologação nativa](native/README.md)
- [Migrations](docs/migrations-proposta)
- [Web Push](docs/WEB_PUSH.md)
- [Gestão de contas e recuperação de senha](docs/CONTAS_E_RECUPERACAO.md)
- [Catálogo e agenda por barbeiro](docs/CATALOGO_E_AGENDA_POR_BARBEIRO.md)

## Licença

[LICENSE](LICENSE) · [Avisos de terceiros](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt).

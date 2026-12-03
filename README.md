# Alquimista Barbearia

<img src="barbearia-frontend/public/alquimista-logo.webp" width="140" alt="Alquimista Barbearia">

Sistema de agendamento desenvolvido para uma barbearia em Teresina (PI). Os clientes consultam a disponibilidade dos profissionais e reservam um atendimento pela web. A equipe administra a agenda, o catálogo de serviços e as exceções ao horário de funcionamento em um painel restrito.

**[Acessar a aplicação](https://alquimista-barbearia.onrender.com/)** · [Painel administrativo](https://alquimista-barbearia.onrender.com/admin/login) (login necessário)

## Contexto

A proposta foi reduzir o trabalho manual de organizar horários sem introduzir uma mensalidade de software para o estabelecimento. O sistema evoluiu com o retorno do barbeiro: duração real de cada serviço, contato direto pelo WhatsApp, bloqueios de agenda e identidade visual própria.

O principal desafio técnico não é cadastrar uma reserva, mas garantir que dois clientes não ocupem o mesmo intervalo quando consultam a agenda simultaneamente.

## Funcionalidades

| Cliente | Administração |
| --- | --- |
| Consulta de serviços, preços e profissionais | Agenda por data e profissional |
| Disponibilidade conforme a duração do serviço | Cancelamento e reagendamento |
| Confirmação e comprovante local da reserva | Cadastro de serviços e equipe |
| Exportação do comprovante para calendário | Bloqueios e liberações excepcionais |
| Localização e contato comercial | Acompanhamento de contatos via WhatsApp |
| | Notificações Web Push (adesão por dispositivo) |

O WhatsApp é aberto com mensagens pré-preenchidas quando aplicável; o envio é confirmado pelo operador no aplicativo. O comprovante local não substitui a agenda do servidor nem é atualizado automaticamente após mudanças administrativas.

### Operações e regras de negócio

- **Reserva:** a API calcula horários possíveis conforme serviço, profissional, expediente e bloqueios; valida novamente a disponibilidade ao persistir.
- **Agenda administrativa:** consulta por data, cancelamento e reagendamento; o painel abre o WhatsApp do cliente para atendimento manual.
- **Catálogo e equipe:** cadastro e manutenção de serviços, preços, duração, profissionais e contas com permissões distintas.
- **Exceções de expediente:** bloqueio por intervalo ou dia, acompanhamento das reservas afetadas e liberações extraordinárias.
- **Notificações:** avisos de criação, cancelamento e reagendamento, com preferências e revogação por dispositivo.

## Experiência do cliente

O cliente escolhe o serviço e o profissional, consulta os horários livres por turno e confirma os dados. O resumo informa preço, duração e intervalo do atendimento antes do envio. As duas variantes de tema preservam a identidade preta e dourada da marca.

### Agendamento no desktop

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/agendamento-horarios-claro-1440.jpg" width="460" alt="Agendamento no desktop — tema claro"></td><td><img src="docs/screenshots/agendamento-horarios-escuro-1440.jpg" width="460" alt="Agendamento no desktop — tema escuro"></td></tr>
</table>

### Seleção de horários no celular

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/agendamento-horarios-claro-390.jpg" width="320" alt="Seleção de horários no celular — tema claro"></td><td><img src="docs/screenshots/agendamento-horarios-escuro-390.jpg" width="320" alt="Seleção de horários no celular — tema escuro"></td></tr>
</table>

## Painel administrativo

A interface administrativa reúne as operações diárias da equipe. Os temas compartilham a mesma hierarquia, disposição e controles.

### Login da equipe

<p align="center">
  <img src="docs/screenshots/admin-login-mobile.jpg" width="340" alt="Tela de login do painel administrativo">
</p>

### Agenda

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-agendamentos-claro-1440.jpg" width="460" alt="Agenda — tema claro"></td><td><img src="docs/screenshots/admin-agendamentos-escuro-1440.jpg" width="460" alt="Agenda — tema escuro"></td></tr>
</table>

### Agenda no celular

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-agendamentos-claro-390.jpg" width="320" alt="Agenda no celular — tema claro"></td><td><img src="docs/screenshots/admin-agendamentos-escuro-390.jpg" width="320" alt="Agenda no celular — tema escuro"></td></tr>
</table>

### Serviços

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-servicos-claro-1440.jpg" width="460" alt="Serviços — tema claro"></td><td><img src="docs/screenshots/admin-servicos-escuro-1440.jpg" width="460" alt="Serviços — tema escuro"></td></tr>
</table>

### Profissionais

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-profissionais-claro-1440.jpg" width="460" alt="Profissionais — tema claro"></td><td><img src="docs/screenshots/admin-profissionais-escuro-1440.jpg" width="460" alt="Profissionais — tema escuro"></td></tr>
</table>

### Bloqueios

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-bloqueios-claro-1440.jpg" width="460" alt="Bloqueios — tema claro"></td><td><img src="docs/screenshots/admin-bloqueios-escuro-1440.jpg" width="460" alt="Bloqueios — tema escuro"></td></tr>
</table>

### Liberações

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-liberacao-claro-1440.jpg" width="460" alt="Liberações — tema claro"></td><td><img src="docs/screenshots/admin-liberacao-escuro-1440.jpg" width="460" alt="Liberações — tema escuro"></td></tr>
</table>

### Notificações

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-notificacoes-claro-1440.jpg" width="460" alt="Notificações — tema claro"></td><td><img src="docs/screenshots/admin-notificacoes-escuro-1440.jpg" width="460" alt="Notificações — tema escuro"></td></tr>
</table>

#### Preferências de notificação no celular

<table>
<tr><th>Claro</th><th>Escuro</th></tr>
<tr><td><img src="docs/screenshots/admin-notificacoes-claro-390.jpg" width="320" alt="Preferências de notificações no celular — tema claro"></td><td><img src="docs/screenshots/admin-notificacoes-escuro-390.jpg" width="320" alt="Preferências de notificações no celular — tema escuro"></td></tr>
</table>

Os avisos de novos agendamentos, cancelamentos e reagendamentos incluem serviço, profissional, data e intervalo de atendimento. O nome do cliente é opcional; o telefone fica restrito ao painel. A configuração é individual por dispositivo, com payload criptografado via Web Push (RFC 8291). O teste de recebimento do aviso genérico no Android foi confirmado; a entrega detalhada no aparelho ainda requer validação.

As capturas da agenda e do painel foram feitas em homologação com dados fictícios. A interface pública refinada e as notificações detalhadas estão publicadas na versão 251c3bd.

## Aplicativo web e tela de abertura

A página pública e o painel administrativo compartilham a mesma animação de abertura, com o símbolo da barbearia em dourado sobre fundo escuro. Apenas o texto de identificação muda conforme a rota: Agendamento online ou Painel administrativo. A abertura permanece visível por pelo menos 1,3 segundo e termina com uma transição suave após a rota inicial estar pronta. A preferência por movimento reduzido desativa a espera mínima e a transição.

<p align="center">
  <img src="docs/screenshots/abertura-publica-mobile.png" width="320" alt="Tela de abertura compartilhada pelo agendamento público e painel administrativo">
</p>

O [ícone do PWA](docs/screenshots/icone-pwa-v2.png) segue a mesma identidade visual. A abertura nativa é gerenciada pelo sistema operacional e sua atualização depende do navegador.

## Feedback do estabelecimento

<p align="center">
  <img src="docs/screenshots/depoimento-barbeiro.webp" width="320" alt="Mensagem de agradecimento do estabelecimento, com trechos anteriores ocultados">
</p>

Registro de uma conversa sobre a aplicação da marca e o trabalho entregue.


## Arquitetura

```mermaid
flowchart LR
    U[Cliente / Equipe] --> W[Angular SPA]
    W -->|HTTPS / REST| A[Spring Boot API]
    A -->|JPA / JDBC over TLS| D[(PostgreSQL)]
```

| Camada | Tecnologias |
| --- | --- |
| Frontend | Angular 21, TypeScript, Angular Material, RxJS |
| Backend | Java 17, Spring Boot 4, Spring MVC |
| Persistência | PostgreSQL, Spring Data JPA, Hibernate |
| Autenticação | Spring Security, JWT, BCrypt |
| Testes | JUnit, Mockito, Vitest, integração PostgreSQL |
| Infraestrutura | Docker, GraalVM Native Image, GitHub Actions, Render e Neon |

A API é um monólito em camadas: controllers recebem e validam os contratos HTTP, services concentram as regras de negócio e repositories cuidam da persistência. A SPA é publicada separadamente da API.

### Decisões técnicas

- **Disponibilidade e concorrência.** O backend trabalha com intervalos de tempo e locks pessimistas por profissional. A disponibilidade é revalidada na transação que grava o agendamento; uma consulta anterior do cliente não garante a reserva.
- **Duração preservada.** A duração é copiada para o agendamento na criação. Alterar o catálogo não muda retroativamente o tempo reservado. O reagendamento cancela a reserva original e cria a nova na mesma transação.
- **Autorização.** ADMIN gerencia a operação; FUNCIONARIO tem acesso limitado ao profissional associado. DTOs públicos omitem dados pessoais e a autenticação verifica o estado da conta.
- **Falhas transitórias.** A interface trata a retomada da API sem confirmar reservas prematuramente. Somente leituras são repetidas automaticamente; uma gravação não é reenviada sem confirmação do usuário.
- **Infraestrutura.** A API nativa reduz o custo de inicialização. O pool de conexões é pequeno e o banco pode suspender quando ocioso, sem pings artificiais.

### Regras de disponibilidade

| Dia | Horário |
| --- | --- |
| Seg., qua., qui. e sex. | 09:00–12:00 / 14:00–19:00 |
| Ter. | 14:00–19:00 |
| Sáb. | 09:00–18:00 |
| Dom. | Fechado, salvo liberação |

A grade de início tem resolução de cinco minutos. Um corte de 45 minutos às 09:00 ocupa o intervalo [09:00, 09:45); o próximo atendimento pode começar às 09:45. O intervalo completo precisa caber no expediente e respeitar almoço, bloqueios e reservas existentes. Liberações específicas representam janelas de 30 minutos.

### Notificações: arquitetura e entrega

O Web Push elimina a necessidade de polling periódico ou de um serviço de mensageria pago. A aplicação instalada utiliza o Manifest Web App, a Push API e um Service Worker; o backend Java realiza o envio diretamente aos provedores de push dos navegadores.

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

A fila de envio é limitada e mantida em memória; reinícios ou saturação podem causar perda de avisos. A aceitação HTTP pelo provedor não garante exibição no aparelho. Inscrições expiradas (404/410) são removidas, e respostas 5xx explícitas permitem uma nova tentativa. O agendamento não depende do sucesso do push.

#### Ativação no celular

![Guia em quatro etapas para ativar as notificações no celular](docs/screenshots/ativacao-notificacoes.svg)

**Ativação no Android — demonstração da interface**

![Fluxo de ativação de notificações: menu administrativo, preferências do dispositivo e envio de teste](docs/screenshots/ativacao-android-simulacao.png)

**Instalação pelo Chrome no Android**

<table>
<tr><th>1. Abra o menu</th><th>2. Selecione a instalação</th><th>3. Confirme</th></tr>
<tr><td><img src="docs/screenshots/tutorial-01-menu-chrome.png" width="260" alt="Abra o menu do Chrome"></td><td><img src="docs/screenshots/tutorial-02-instalar-e-criar-atalho.png" width="260" alt="Selecione Instalar e criar atalho"></td><td><img src="docs/screenshots/tutorial-03-confirmar-instalacao.png" width="260" alt="Selecione Instalar"></td></tr>
</table>

Abra o [painel administrativo](https://alquimista-barbearia.onrender.com/admin/login) pelo Chrome, acesse o menu de três pontos e selecione a opção de instalação. O nome dessa opção pode variar conforme a versão do navegador. Consulte a [ajuda oficial do Chrome](https://support.google.com/chrome/answer/9658361?co=GENIE.Platform%3DAndroid&hl=pt-BR).

Após instalar o painel pelo Chrome, conceda a permissão solicitada e confirme o recebimento do teste no aparelho.

No Android, a instalação é opcional em navegadores compatíveis. No iOS 16.4+, o painel deve ser adicionado à Tela de Início. Dispositivos já inscritos devem salvar novamente as preferências para receber o conteúdo detalhado. A configuração e os procedimentos de manutenção estão em [docs/WEB_PUSH.md](docs/WEB_PUSH.md).

## Desenvolvimento local

Requisitos: JDK 21, Node.js 24, npm e PostgreSQL. Use um banco vazio e isolado. A aplicação valida o schema, mas não executa as migrations automaticamente.

1. Revise e aplique os scripts [V1, V2, V4.5, V6 e V7](docs/migrations-proposta), nessa ordem, no banco local. Cadastre o catálogo e uma conta administrativa com senha BCrypt. O script V5 destina-se à atualização do catálogo comercial existente, não à instalação vazia.
2. Configure as variáveis abaixo no ambiente que executará o backend.

| Variável | Valor de desenvolvimento / finalidade |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/alquimista_dev` |
| `DB_USERNAME` | Usuário do banco |
| `DB_PASSWORD` | Senha do banco |
| `JWT_SECRET` | Chave aleatória forte de pelo menos 32 bytes |
| `CORS_ORIGINS` | `http://localhost:4200` |
| `PORT` | `8080` (padrão) |

Não versione credenciais. Não há conta padrão distribuída pelo repositório.

**Backend** (Windows):

```powershell
cd agendamentos
.\mvnw.cmd spring-boot:run
```

**Frontend**, em outro terminal a partir da raiz:

```bash
cd barbearia-frontend
npm ci
npm start
```

Acesse `http://localhost:4200`. O proxy de desenvolvimento encaminha `/api` ao backend na porta 8080.

## Testes

```powershell
cd agendamentos
.\mvnw.cmd test
```

```bash
cd barbearia-frontend
npm ci
npm test -- --watch=false
npm run build
```

A suíte cobre validações de agenda, concorrência, autenticação, autorização e componentes do frontend. Os testes de integração PostgreSQL que exigem um cluster dedicado são opt-in. Não os execute contra o banco de produção.

O processo nativo utiliza um banco descartável, verifica as operações HTTP, a persistência dos intervalos e a conexão PostgreSQL com TLS. Veja [native/README.md](native/README.md) para os comandos de build e os resultados por release.

## Deploy e operação

A aplicação utiliza Render Static Sites para o Angular, Render Free para a API e Neon Free para o PostgreSQL. A imagem GraalVM publicada no GHCR é fixada por digest no Dockerfile; uma mudança de backend exige reconstrução e homologação da nova imagem antes de promovê-la.

A escolha dos planos gratuitos atende à restrição de custo do estabelecimento. O trade-off é a suspensão de serviços ociosos, o que pode aumentar a latência do primeiro acesso. As franquias devem ser acompanhadas; não há SLA de disponibilidade.

- [Guia de hospedagem e configuração](docs/NEON_FREE_DEPLOY.md)
- [Build e homologação nativa](native/README.md)
- [Scripts de banco de dados](docs/migrations-proposta)
- [Notificações Web Push](docs/WEB_PUSH.md) — configuração, instalação e limitações de entrega

## Estrutura

```text
agendamentos/         API, regras de negócio e testes Java
barbearia-frontend/   SPA Angular e testes
docs/                 documentação, migrations e capturas
native/               build GraalVM e homologação
Dockerfile            imagem de release por digest
Dockerfile.native     compilação nativa
Dockerfile.jvm        alternativa JVM
render.yaml           configuração da hospedagem
```

## Licença

[LICENSE](LICENSE) · [Avisos de terceiros](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt).

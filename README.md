# Alquimista Barbearia

<img src="barbearia-frontend/public/alquimista-logo.webp" width="140" alt="Alquimista Barbearia">

Sistema de agendamento desenvolvido para uma barbearia em Teresina (PI). Os clientes consultam a disponibilidade dos profissionais e reservam um atendimento pela web. A equipe administra a agenda, o catálogo de serviços e as exceções ao horário de funcionamento em um painel restrito.

**[Acessar a aplicação](https://alquimista-barbearia.onrender.com/)** · [Painel administrativo](https://alquimista-barbearia.onrender.com/admin/login) (login necessário)

![Tela pública de agendamento](docs/screenshots/agendamento-duracoes-desktop.png)

## Contexto

A proposta foi reduzir o trabalho manual de organizar horários sem introduzir uma mensalidade de software para o estabelecimento. O sistema evoluiu com o retorno do barbeiro: duração real de cada serviço, contato direto pelo WhatsApp, bloqueios de agenda e identidade visual própria.

O principal desafio técnico não é cadastrar uma reserva, mas garantir que dois clientes não ocupem o mesmo intervalo quando consultam a agenda simultaneamente.

<details>
<summary>Feedback do estabelecimento</summary>

<p align="center">
  <img src="docs/screenshots/depoimento-barbeiro.webp" width="320" alt="Mensagem de agradecimento do estabelecimento, com trechos anteriores ocultados">
</p>

Registro de uma conversa sobre a aplicação da marca e o trabalho entregue. Captura editada para preservar a privacidade das mensagens anteriores.

</details>

## Funcionalidades

| Cliente | Administração |
| --- | --- |
| Consulta de serviços, preços e profissionais | Agenda por data e profissional |
| Disponibilidade conforme a duração do serviço | Cancelamento e reagendamento |
| Confirmação e comprovante local da reserva | Cadastro de serviços e equipe |
| Exportação do comprovante para calendário | Bloqueios e liberações excepcionais |
| Localização e contato comercial | Acompanhamento de contatos via WhatsApp |

O WhatsApp é aberto com mensagens pré-preenchidas quando aplicável; o envio é confirmado pelo operador no aplicativo. O comprovante local não substitui a agenda do servidor nem é atualizado automaticamente após mudanças administrativas.

<table>
<tr><th>Agendamento no celular</th><th>Comprovante</th></tr>
<tr><td><img src="docs/screenshots/agendamento-duracoes-mobile.png" width="320" alt="Agendamento responsivo"></td><td><img src="docs/screenshots/comprovante-mobile.png" width="320" alt="Comprovante de reserva"></td></tr>
</table>

![Agenda administrativa](docs/screenshots/painel-agenda-atual.png)

<details>
<summary>Mais telas</summary>

![Reagendamento](docs/screenshots/painel-reagendamento-atual.png)

<img src="docs/screenshots/painel-mobile-atual.png" width="320" alt="Painel administrativo no celular">

</details>

As capturas da aplicação são de homologação com dados fictícios. Podem refletir versões anteriores da interface.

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

## Desenvolvimento local

Requisitos: JDK 21, Node.js 24, npm e PostgreSQL. Use um banco vazio e isolado. A aplicação valida o schema, mas não executa as migrations automaticamente.

1. Revise e aplique os scripts [V1, V2 e V4.5](docs/migrations-proposta), nessa ordem, no banco local. Cadastre o catálogo e uma conta administrativa com senha BCrypt. O script V5 destina-se à atualização do catálogo comercial existente, não à instalação vazia.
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
- [Notificações Web Push — branch de desenvolvimento](https://github.com/ltompson/alquimista-barbearia/tree/feat/web-push-notificacoes) (ativação em produção sujeita à implantação e teste no aparelho)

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

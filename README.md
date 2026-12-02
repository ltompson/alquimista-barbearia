# Alquimista Barbearia

**Sistema full-stack de agendamentos em produção | Projeto de portfólio**

> **Projeto real:** desenvolvido para a Alquimista Barbearia, em Teresina (PI), e utilizado pelo barbeiro na rotina de atendimento e gerenciamento de reservas.

Aplicação web para organizar a operação de uma barbearia: o cliente escolhe o profissional, o serviço e um horário disponível; o estabelecimento gerencia reservas, equipe, catálogo e disponibilidade em um painel administrativo.

Este repositório apresenta o código do sistema para fins de portfólio. A aplicação atende a um negócio real; as capturas de tela e os dados de teste são demonstrativos, não registros de clientes da produção. O objetivo é apresentar decisões de engenharia, modelagem de processos de negócio, segurança e qualidade de software.

## Demonstração

- [Página pública de agendamento](https://alquimista-barbearia.onrender.com/)
- [Área administrativa](https://alquimista-barbearia.onrender.com/admin/login) — acesso restrito a usuários autorizados.

As capturas abaixo foram produzidas em ambiente local de homologação com API simulada e dados fictícios. Elas representam a implementação do repositório, que pode estar à frente da versão publicada.

### Agendamento — desktop

![Página de agendamento em desktop, com catálogo, expediente e contato comercial](docs/screenshots/agendamento-desktop-atual.png)

### Interface responsiva — celular

<table>
  <tr>
    <th>Agendamento</th>
    <th>Comprovante persistente</th>
  </tr>
  <tr>
    <td><img src="docs/screenshots/agendamento-mobile-atual.png" width="390" alt="Página de agendamento responsiva"></td>
    <td><img src="docs/screenshots/comprovante-mobile.png" width="390" alt="Comprovante salvo no navegador"></td>
  </tr>
</table>

### Painel administrativo

![Agenda administrativa em desktop, calendário e ações de reserva](docs/screenshots/painel-agenda-atual.png)

### Reagendamento e comunicação com o cliente

![Reagendamento com mensagem pré-preenchida para WhatsApp](docs/screenshots/painel-reagendamento-atual.png)

<details>
<summary>Ver painel administrativo responsivo no celular</summary>

<img src="docs/screenshots/painel-mobile-atual.png" width="390" alt="Formulário administrativo responsivo de reagendamento">

</details>

## Visão geral

| Área pública | Área administrativa |
| --- | --- |
| Catálogo dinâmico de profissionais e serviços | Agenda e acompanhamento das reservas |
| Seleção de data e disponibilidade real | Reagendamento transacional e cancelamento |
| Validação de dados, resumo do serviço e confirmação pela API | Gestão de profissionais, funcionários e serviços |
| Feedback durante indisponibilidade temporária | Bloqueios, liberações e acompanhamento de contatos |
| Interface responsiva, temas claro/escuro e contato opcional pelo WhatsApp | Permissões por perfil e escopo de profissional |
| Comprovantes locais de reservas confirmadas e exportação para calendário | Mensagens de reagendamento pré-preenchidas via WhatsApp |
| Localização, mapa e resumo datado das avaliações do Google | Consulta de horários antes de confirmar reagendamento |

### Jornada de agendamento e comunicação

A reserva só é confirmada após a resposta de sucesso da API. O navegador guarda os comprovantes de serviço, barbeiro, data e horário até o fim do dia seguinte ao atendimento (UTC-3). Não armazena nome nem telefone do cliente no comprovante. A remoção local não cancela a reserva, e alterações administrativas posteriores não são sincronizadas com esse registro.

O painel administrativo permite negociar uma nova data pelo WhatsApp antes de modificar a reserva e, após sucesso do reagendamento, preparar uma mensagem com os dados atualizados. O link `wa.me` abre o aplicativo com o texto pronto; o operador confirma o envio manualmente. Não há disparo automático nem dependência de API paga.

## Tecnologias

| Camada | Stack |
| --- | --- |
| Frontend | Angular 21, TypeScript, Angular Material, RxJS |
| Backend | Java 17 (build com JDK 21), Spring Boot 4, Spring MVC |
| Persistência | PostgreSQL, Spring Data JPA, Hibernate |
| Segurança | Spring Security, JWT, BCrypt, DTOs e autorização por perfil |
| Qualidade | JUnit, Mockito, Vitest; cenários de integração PostgreSQL |
| Infraestrutura | Docker multi-stage, Render e Neon PostgreSQL |

## Arquitetura

A aplicação utiliza um monólito modular em camadas, com separação clara entre apresentação, regras de negócio e persistência. A SPA comunica-se com a API REST, e o backend permanece responsável pela integridade dos dados.

```mermaid
flowchart LR
    U[Cliente / Equipe] --> A[Angular]
    A -->|HTTP / JWT| C[Controllers e DTOs]
    C --> S[Services e regras de negócio]
    S --> R[Repositories / JPA]
    R --> P[(PostgreSQL)]
```

### Decisões de engenharia

- **Concorrência:** locks pessimistas por profissional coordenam operações concorrentes. O servidor verifica novamente a disponibilidade antes de gravar a reserva.
- **Integridade:** reagendamentos são transacionais; o cancelamento original e a nova reserva devem ocorrer em conjunto. Reservas canceladas não ocupam a agenda.
- **Segurança:** os perfis ADMIN e FUNCIONARIO têm escopos distintos. Endpoints públicos usam DTOs reduzidos; credenciais são externas ao código. A validação do JWT considera o estado da conta.
- **Resiliência:** a API sinaliza indisponibilidade temporária; o frontend repete somente leituras em falhas transitórias, sem reenviar automaticamente reservas.
- **Custo operacional:** a hospedagem estática da SPA permite abrir a interface enquanto a API e o banco retomam a operação. Pool pequeno, conexões sob demanda e ausência de keep-alive artificial respeitam os limites dos planos gratuitos.

## Regras de negócio

| Dia | Expediente |
| --- | --- |
| Segunda, quarta, quinta e sexta | 09h–12h e 14h–19h |
| Terça | 14h–19h |
| Sábado | 09h–18h |
| Domingo | Fechado por padrão |

A grade padrão de início é 09:00, 09:30, 10:00, 10:30, 11:00, 11:15, 14:00, 14:30, 15:00, 15:30, 16:00, 16:30, 17:00, 17:30, 18:00 e 18:15, limitada ao expediente de cada dia. As reservas novas ocupam 30 minutos, independentemente do serviço selecionado; o cadastro administrativo não exige duração individual. Os horários próximos (11:00/11:15 e 18:00/18:15) são opções alternativas: reservar um torna o outro indisponível quando houver sobreposição. Bloqueios e reservas existentes prevalecem sobre o expediente; liberações explícitas permitem exceções. O backend rejeita horários passados, conflitos e profissionais ou serviços inativos.

## API REST

| Método | Rota | Acesso |
| --- | --- | --- |
| GET | /api/barbeiros, /api/servicos | Público |
| GET | /api/agendamentos/disponiveis | Público |
| POST | /api/agendamentos | Público |
| POST | /api/auth/login | Público |
| GET | /api/agendamentos | Autenticado, conforme perfil |
| PATCH | /api/agendamentos/{id}/cancelar | Autenticado, conforme perfil |
| POST | /api/agendamentos/{id}/reagendar | Autenticado, conforme perfil |
| GET, POST, DELETE | /api/bloqueios | Administração |
| POST, DELETE | /api/dias-disponiveis | Administração |

## Estrutura do repositório

```text
agendamentos/          # Backend e testes Java
barbearia-frontend/   # SPA Angular e testes
docs/                  # Migrations revisadas e guia de hospedagem
Dockerfile             # Imagem multi-stage
render.yaml            # Blueprint gratuito
```

## Executar localmente

Pré-requisitos: JDK 21, Node.js 24, npm e PostgreSQL. Use exclusivamente um banco de desenvolvimento vazio. Os scripts em `docs/migrations-proposta` devem ser revisados e aplicados na ordem V1, V2 e V4.5; a aplicação valida o schema e não executa migrations automaticamente. O catálogo e a primeira conta administrativa precisam ser configurados de forma segura; não há credenciais padrão distribuídas.

Configure as variáveis de ambiente antes de iniciar o backend:

| Variável | Exemplo / finalidade |
| --- | --- |
| DB_URL | jdbc:postgresql://localhost:5432/alquimista_dev |
| DB_USERNAME | Usuário do banco de desenvolvimento |
| DB_PASSWORD | Senha definida localmente |
| JWT_SECRET | Chave aleatória forte, mantida fora do Git |
| CORS_ORIGINS | http://localhost:4200 |
| PORT | 8080 (padrão) |

**Backend — Windows**

```powershell
cd agendamentos
.\mvnw.cmd spring-boot:run
```

**Frontend**

```bash
cd barbearia-frontend
npm ci
npm start
```

Abra `http://localhost:4200`. O proxy Angular encaminha as rotas /api para o backend local.

## Testes e qualidade

```bash
# Frontend
npm test -- --watch=false
npm run build
```

A exportação de portfólio passou anteriormente em 130 testes direcionados Java. A revisão de 02/12/2026 passou em 45 testes Angular (8 arquivos), no build e em cenários de navegador com API simulada, incluindo persistência e expiração do comprovante e reagendamento com mensagens pré-preenchidas. No backend, use o Maven Wrapper para testes unitários e de controllers. As suítes PostgreSQL são opt-in e exigem um cluster isolado de testes; nunca apontar para produção. O projeto foi exercitado em rodadas de integração real, concorrência, regras de agenda, permissões, navegador e recuperação do banco. A homologação anterior também validou o Docker sob limite de 512 MiB e a restauração de backup em ambiente descartável. Evidências e resultados devem ser interpretados conforme a versão e o ambiente testados.

## Hospedagem e limitações

O [guia de hospedagem gratuita](docs/NEON_FREE_DEPLOY.md) descreve Neon Free, Render Free, o modo estático, variáveis privadas e os cuidados com backup e cold start. O plano gratuito pode suspender serviços ociosos: a interface pode abrir antes da API estar pronta, mas nenhuma reserva recebe confirmação antes da resposta do servidor.

A aplicação está publicada em produção, com frontend no Render Static Sites, API Spring Boot no Render e PostgreSQL no Neon. A configuração do ambiente de produção é mantida separadamente do código; novas instalações dependem de schema, credenciais, catálogo, CORS/TLS e homologação no destino. A versão publicada pode diferir do código mais recente até a conclusão do deploy. Nenhuma credencial administrativa é distribuída por este repositório.

## O que este projeto demonstra

Modelagem de um processo comercial, APIs REST, integração full-stack, regras de disponibilidade, consistência transacional, controle de acesso, tratamento de falhas, testes automatizados, documentação e decisões de infraestrutura orientadas a custo.

## Licença

Consulte [LICENSE](LICENSE). O ícone WhatsApp utiliza Bootstrap Icons sob licença MIT; consulte [avisos de terceiros](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt).

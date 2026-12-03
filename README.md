# Alquimista Barbearia

<img src="barbearia-frontend/public/alquimista-logo.webp" width="180" alt="Alquimista Barbearia">

**Sistema full-stack de agendamentos em produção | Projeto de portfólio**

> **Projeto real:** desenvolvido para a Alquimista Barbearia, em Teresina (PI), e utilizado pelo barbeiro na rotina de atendimento e gerenciamento de reservas.

Aplicação web para organizar a operação de uma barbearia: o cliente escolhe o profissional, o serviço e um horário disponível; o estabelecimento gerencia reservas, equipe, catálogo e disponibilidade em um painel administrativo.

Este repositório apresenta o código do sistema para fins de portfólio. A aplicação atende a um negócio real; as capturas de tela e os dados de teste são demonstrativos, não registros de clientes da produção. O objetivo é apresentar decisões de engenharia, modelagem de processos de negócio, segurança e qualidade de software.

## Impacto real e feedback do estabelecimento

O sistema foi desenvolvido para uma barbearia real, com o objetivo de reduzir o trabalho manual de organizar horários, disponibilizar a agenda aos clientes e facilitar a rotina de atendimento. A evolução do catálogo e da identidade visual foi guiada pelo diálogo com o estabelecimento, incluindo o pedido de utilização da sua logo.

Durante o acompanhamento do projeto em dezembro de 2026, o barbeiro compartilhou um agradecimento espontâneo pelo trabalho realizado, ao solicitar a aplicação da identidade visual da barbearia. Esse retorno documenta a relação entre a entrega técnica e a utilidade percebida pelo usuário final, sem representar uma medição quantitativa de resultados.

<p align="center">
  <img src="docs/screenshots/depoimento-barbeiro.webp" width="400" alt="Depoimento do barbeiro agradecendo pelo desenvolvimento do sistema, com o conteúdo anterior da conversa ocultado">
</p>

*Registro de feedback do estabelecimento: versão da captura enviada pelo usuário editada digitalmente com IA para ocultar o conteúdo das mensagens anteriores. Não é uma captura bruta de produção nem contém registros de agendamento de clientes.*

## Demonstração

- [Página pública de agendamento](https://alquimista-barbearia.onrender.com/)
- [Área administrativa](https://alquimista-barbearia.onrender.com/admin/login) — acesso restrito a usuários autorizados.

As capturas abaixo foram produzidas em ambiente local de homologação com API simulada e dados fictícios. As capturas de agendamento e login refletem a nova marca; os comprovantes e telas administrativas adicionais são registros da homologação anterior. O código desta branch pode estar à frente da versão publicada.

### Agendamento — desktop

![Página de agendamento em desktop, com catálogo, expediente e contato comercial](docs/screenshots/agendamento-duracoes-desktop.png)

### Interface responsiva — celular

<table>
  <tr>
    <th>Agendamento</th>
    <th>Comprovante persistente</th>
  </tr>
  <tr>
    <td><img src="docs/screenshots/agendamento-duracoes-mobile.png" width="390" alt="Página de agendamento responsiva"></td>
    <td><img src="docs/screenshots/comprovante-mobile.png" width="390" alt="Comprovante salvo no navegador"></td>
  </tr>
</table>

### Login administrativo — celular

<img src="docs/screenshots/login-logo-mobile.png" width="390" alt="Login administrativo com a nova marca">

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

A reserva só é confirmada após a resposta de sucesso da API. O navegador guarda os comprovantes de serviço, barbeiro, data, horário e duração efetivamente confirmada até o fim do dia seguinte ao atendimento (UTC-3). Não armazena nome nem telefone do cliente no comprovante. A remoção local não cancela a reserva, e alterações administrativas posteriores não são sincronizadas com esse registro.

O painel administrativo permite negociar uma nova data pelo WhatsApp antes de modificar a reserva e, após sucesso do reagendamento, preparar uma mensagem com os dados atualizados. O link `wa.me` abre o aplicativo com o texto pronto; o operador confirma o envio manualmente. Não há disparo automático nem dependência de API paga.

### Notificações de agenda no celular

A branch de desenvolvimento inclui uma PWA administrativa com Web Push e VAPID, cadastro/revogação de dispositivos, preferências e envio de teste. Os eventos de agenda confirmados originam avisos genéricos, sem dados pessoais na tela bloqueada. O envio não exige pings nem hospedagem adicional. A ativação em produção depende da migration, chaves privadas, homologação da imagem nativa e teste nos aparelhos. Consulte [o guia de configuração e validação](docs/WEB_PUSH.md).

## Tecnologias

| Camada | Stack |
| --- | --- |
| Frontend | Angular 21, TypeScript, Angular Material, RxJS |
| Backend | Java 17 (build com JDK 21), Spring Boot 4, Spring MVC; execução nativa GraalVM |
| Persistência | PostgreSQL, Spring Data JPA, Hibernate |
| Segurança | Spring Security, JWT, BCrypt, DTOs e autorização por perfil |
| Qualidade | JUnit, Mockito, Vitest; cenários de integração PostgreSQL |
| Infraestrutura | Docker, GitHub Actions/GHCR públicos, Render Free e Neon Free |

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

A grade de início é de 5 minutos, limitada ao expediente de cada dia. Cada nova reserva ocupa exatamente a duração cadastrada do serviço, registrada no próprio agendamento. Exemplo: um corte de 45 minutos às 09h00 ocupa [09h00, 09h45); o próximo atendimento pode começar às 09h45 se couber no expediente e não houver conflito. O servidor valida o intervalo completo, inclusive almoço, fechamento, bloqueios e liberações administrativas (cada horário liberado anteriormente continua representando 30 minutos). Não se altera retroativamente a duração de reservas existentes. O cadastro administrativo permite ajustar a duração; a tela pública exibe duração e horário de término. O backend rejeita horários passados, conflitos e profissionais ou serviços inativos.

### Catálogo de referência

| Serviço | Duração | Preço |
| --- | ---: | ---: |
| Corte social ou degradê | 45 min | R$ 35,00 |
| Barba completa | 30 min | R$ 35,00 |
| Sombrancelha | 15 min | R$ 10,00 |
| Corte+barba (máquina) | 50 min | R$ 55,00 |
| Corte+barba (completa) | 50 min | R$ 60,00 |
| Corte+barba+sombrancelha | 55 min | R$ 65,00 |
| Botox (a partir) | 80 min | R$ 80,00 |
| Selagem (a partir de) | 90 min | R$ 90,00 |
| Platinado | 120 min | R$ 90,00 |
| Luzes | 120 min | R$ 70,00 |
| Hidratação | 20 min | R$ 20,00 |
| Limpeza facial com máscara Black | 25 min | R$ 20,00 |
| Penteado | 30 min | R$ 30,00 |
| Manutenção da barba | 25 min | R$ 25,00 |

O script [V5 de atualização do catálogo](docs/migrations-proposta/V5__duracao_real_servicos.sql) valida nomes e preços e altera somente as durações. É destinado ao catálogo comercial existente, não à instalação vazia. Aplicar somente na janela de atualização, após revisão das reservas futuras e homologação da nova imagem.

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
Dockerfile             # Imagem nativa publicada fixada por digest
Dockerfile.native      # Build reproduzível da API nativa
Dockerfile.jvm         # Alternativa JVM para contingência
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

A aplicação está publicada em produção, com frontend no Render Static Sites, API Spring Boot compilada nativamente com GraalVM no Render Free e PostgreSQL no Neon Free. Consulte [o processo de compilação nativa](native/README.md). Alterações do backend exigem reconstrução, homologação e atualização do digest antes de deploy. O cold start da API após suspensão natural foi medido em 12,64 s em 03/12/2026, na versão anterior a esta mudança de agenda; esse valor não é garantia de latência. A configuração do ambiente de produção é mantida separadamente do código; novas instalações dependem de schema, credenciais, catálogo, CORS/TLS e homologação no destino. A versão publicada pode diferir do código mais recente até a conclusão do deploy. Nenhuma credencial administrativa é distribuída por este repositório.

## O que este projeto demonstra

Modelagem de um processo comercial, APIs REST, integração full-stack, regras de disponibilidade, consistência transacional, controle de acesso, tratamento de falhas, testes automatizados, documentação e decisões de infraestrutura orientadas a custo.

## Licença

Consulte [LICENSE](LICENSE). O ícone WhatsApp utiliza Bootstrap Icons sob licença MIT; consulte [avisos de terceiros](barbearia-frontend/public/THIRD-PARTY-NOTICES.txt).

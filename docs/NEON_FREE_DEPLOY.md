# Operação sem mensalidade — Alquimista Barbearia

Revisão em 02/12/2026. Meta: operar uma barbearia de aproximadamente 9–10 reservas/dia, sem contratação de planos pagos. Não há promessa de SLA ou disponibilidade ininterrupta no plano gratuito.

## Arquitetura escolhida
- Um projeto PostgreSQL no Neon Free, com banco em região próxima da aplicação.
- Um serviço web Docker no Render Free, servindo Angular estático e Spring Boot no mesmo domínio HTTPS. O Neon hospeda o PostgreSQL, não o processo Java.
- O frontend usa /api, sem localhost incorporado na distribuição. Durante o desenvolvimento, ng serve encaminha /api ao backend 127.0.0.1:8080 por proxy.conf.json.
- O Dockerfile usa Node 24 para compilar o Angular, Maven/Java 21 para empacotar e JRE 21 para executar. Render.yaml define explicitamente plan: free, sem banco Render ou dependências pagas.
- O plano Render Free pode suspender a instância após 15 minutos sem tráfego e reiniciá-la sob demanda; o primeiro acesso pode demorar. Não usar pings artificiais para impedir a suspensão.

## Orçamento do Neon
Documentação oficial consultada em 02/12/2026:
- https://neon.com/docs/introduction/plans
- https://neon.com/docs/introduction/scale-to-zero
- https://neon.com/docs/connect/connection-pooling
- https://neon.com/blog/neon-free-plan-1-gb-per-project
- https://render.com/docs/free

Limites consultados: 100 CU-h por projeto por mês, 1 GB de armazenamento de banco por projeto, suspensão automática após 5 minutos sem atividade e 5 GB de transferência pública por projeto/mês. A franquia e condições podem mudar; conferir o painel antes da publicação. No plano Free, atingir a franquia de compute ou transferência pode interromper o serviço até o reset mensal; não há solução de software que garanta disponibilidade depois que a cota acabar.

Dimensionamento (estimativas, não consumo medido):
- 26 dias x 10 reservas = 260 reservas/mês; aproximadamente 3.120/ano.
- A 0,25 CU, 100 CU-h equivalem a 400 h de compute.
- 260 sessões isoladas com 1 min de uso + 5 min até suspensão: 26 h = 6,5 CU-h. Não inclui visitantes sem reserva, login administrativo ou outras consultas.
- 50 sessões isoladas por dia, 26 dias, 6 min/sessão: 130 h = 32,5 CU-h.
- Compute ativo durante todo o expediente semanal (46 h/semana): aproximadamente 200 h/mês = 50 CU-h a 0,25 CU, antes de atividade fora do horário.
- Compute ativo 24 h/dia em 31 dias: 186 CU-h a 0,25 CU, acima do limite. Não manter banco artificialmente acordado.

Começar com compute fixo 0,25 CU se disponível no console. Se latência/carga exigirem ajuste, permitir 0,5 CU apenas após medir o consumo. O consumo é CU x tempo ativo real. Evitar réplicas, branches persistentes de teste e consultas de monitoramento que acordem o banco. Fazer QA em PostgreSQL local.

## Configuração do projeto
1. Criar/selecionar projeto Neon Free após autorização; confirmar plano, região, versão e limite no console.
2. Banco novo e vazio: usar as migrations propostas e já exercitadas em QA (docs/migrations-proposta/V1, V2 e V4.5), na ordem, com conexão direta e transação por arquivo; verificar identidade e ausência de tabelas antes. Para banco existente, **não aplicar V1** nem reaplicar migrations: revisar schema, histórico, dados e backup, decidir alterações com autorização.
3. Criar primeiro administrador por procedimento seguro, hash BCrypt e credenciais fortes. Não usar os dados fictícios dos testes em produção. O catálogo deve ser criado com dados reais confirmados.
4. Variáveis de ambiente privadas no Render:
   - SPRING_PROFILES_ACTIVE=neon
   - DB_URL=jdbc:postgresql://HOST-NEON/DATABASE?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory
   - DB_USERNAME=usuário da aplicação
   - DB_PASSWORD=senha secreta
   - JWT_SECRET=valor aleatório forte, com pelo menos 32 bytes; não registrar nem versionar.
   - PORT=variável fornecida pelo Render.
   - CORS_ORIGINS somente se usar frontend de origem diferente; mesmo domínio dispensa a configuração de CORS externa.
   Não usar credenciais embutidas na URL; não reduzir sslmode em produção. Usar conexão direta com pool Hikari de 4 conexões para a pequena carga (sem dependência de PgBouncer); para backup/migrations sempre conexão direta. A confiança TLS depende do trust store Java e da cadeia válida do endpoint real, ainda a verificar na publicação.
5. Publicar uma única instância gratuita pelo Dockerfile/render.yaml após revisão e autorização; não criar plano pago, serviço adicional, cartão ou upgrade automático.
6. Sonda /healthz verifica somente que o processo HTTP responde, sem DB; não é comprovação da saúde do banco. Testar catálogo e reserva fictícia em ambiente de homologação, não em agenda de produção sem autorização.

## Resiliência
Perfil application-neon.yml: minimum-idle=0, maximum-pool-size=4, idle-timeout=60s (mais a variação interna do Hikari), keepalive-time=0, max-lifetime=10min, connection-timeout=20s, validation-timeout=5s, socketTimeout=30s. A conexão e o schema são verificados no startup; indisponibilidade prolongada durante a inicialização pode impedir o servidor de subir. Em execução, Hikari descarta conexões quebradas e volta a abrir conexões sob demanda. A API retorna 503 sem detalhes internos em erros conhecidos de disponibilidade, inclusive durante a validação JWT.
O Angular aguarda até 90s por requisição; consultas de catálogo têm recuperação estendida com limite global de 180s, e demais GET repetem uma única vez em falhas transitórias. Nenhum POST/PUT/PATCH/DELETE é repetido automaticamente. Falha de transporte após confirmação pode ter resultado ambíguo: verificar agenda/contatar a barbearia antes de reservar outro horário. Bloqueio pessimista por barbeiro impede duas reservas sobrepostas. Não armazenar agenda local como fonte de verdade nem inventar confirmação offline.

## Operação e prevenção de interrupções
- Conferir painel Neon nas primeiras semanas e semanalmente depois. Alvos operacionais: 70 CU-h/70% armazenamento/70% transferência = revisar tendência; 85% = investigar tráfego, histórico, consultas e branches; 95% = plano de contingência e comunicação aos clientes. Sem upgrade automático. Não usar vários projetos para repartir artificialmente as quotas.
- Medir tempo da primeira consulta após 5+ minutos de inatividade e primeira abertura após suspensão do Render. Medir memória RSS no destino; o limite da instância Free deve ser confirmado no painel. Não confundir Xmx com memória total.
- Manter backup exportado via pg_dump em conexão direta; armazenamento local protegido e teste de restauração em instância local. Não enviar dumps, segredos ou informações de clientes para repositório/armazenamento público. Definir retenção e recuperação de acordo com as necessidades da barbearia e LGPD; não apagar histórico automaticamente.
- Medir tamanho no painel e via pg_database_size(current_database()), com acesso autorizado; o tamanho local não inclui todas as métricas de storage do Neon. Se necessário, avaliar índices e consultas com EXPLAIN e reduzir listagem de históricos; não fazer limpeza destrutiva automática.
- Conferir registros preexistentes de dias_disponiveis: horário nulo libera toda a janela de 08–19; as exceções antigas podem expandir o novo expediente. Revisar com o responsável antes de importar ou remover.
- Manter um canal de contato/manual de contingência para períodos de indisponibilidade, sem confirmar duplicatas quando a conexão voltar.
- Revisar fonte/licença da imagem externa e links de mapa/avaliação com o responsável antes do lançamento.

## Checklist de aceite de destino
- [ ] Projeto Neon Free e Render Free confirmados, sem custos.
- [ ] Schema/backup e usuário de aplicação revisados; dados reais confirmados.
- [ ] Docker build e teste em contêiner; memória dentro da franquia.
- [ ] HTTPS/TLS real, credenciais privadas, sem dados sensíveis em logs.
- [ ] Cold start de ambos os serviços medido, recuperação observada, nenhuma reserva duplicada.
- [ ] Teste de ponta a ponta no destino em ambiente homologado.
- [ ] Monitoramento de cotas e backup/restauração acordados.
- [ ] Aprovação do responsável antes de publicar.

A configuração local e o roteiro não equivalem à contratação, configuração do Neon, deploy ou validação em nuvem. Não executar os scripts de QA em banco existente. As credenciais/portas deles são exclusivas de fixtures temporárias.

## Validação adicional de contêiner — 02/12/2026
Build Docker local e E2E Linux com 0,1 CPU/512 MiB PASS. Startup 134 s, memória 236,4–271,1 MiB, sem OOM; pg_dump/restore local PASS. Esses valores não são medições de Render/Neon. O tempo de partida real pode ser maior que o minuto típico informado pelo Render. Publicação ainda não executada; rever TLS, catálogo, arquivos destinados ao Git público, segurança e recursos externos antes do aceite no destino.


## Alternativa recomendada: frontend CDN e backend separados
Para reduzir cold start percebido, Angular pode ser publicado como Render Static Site gratuito (não suspende por inatividade) e manter o mesmo backend Docker Web Service Free e PostgreSQL Neon Free. Sem alterações nas regras de negócio, sem fila de reservas e sem manter compute artificialmente acordado. Static Sites consomem as franquias de banda e pipeline do workspace. Referências: https://render.com/docs/static-sites e https://render.com/docs/free.

1. Verificar workspace Render escolhido e serviço web Free; conferir o projeto Neon de destino (não reaplicar migrations sobre tabelas existentes nem importar dados fictícios). Antes de produção, revisar schema em modo somente leitura mediante autorização, backup e catálogo real.
2. Criar backend Docker Free com as variáveis privadas já descritas neste documento, healthCheckPath /healthz. Confirmar a URL HTTPS pública real do backend.
3. Criar Static Site separado no mesmo repositório/branch de release, root directory barbearia-frontend, build command `npm ci && npm run build:static`, publish directory `dist/barbearia-frontend/browser`, env público `API_ORIGIN` igual à origem HTTPS do backend (sem /api, credenciais ou query string). Configurar rewrite `/*` -> `/index.html` (Rewrite); arquivos existentes têm precedência. Não publicar origem QA .invalid. Confirmar a URL pública do frontend.
4. Configurar no backend `CORS_ORIGINS` com a origem HTTPS exata do Static Site (sem barra final). Não usar wildcard. URLs relativas continuam funcionando no modo integrado e dev. Interceptor de autenticação age antes de reescrever origem, token somente para endpoints administrativos da origem configurada. Manter segredos exclusivamente no backend.
5. Validar entrada do site após inatividade, CORS/preflight e login/consulta/reserva com persistência em homologação, medir latência real e cotas. A disponibilidade de CDN não elimina espera para catálogo/horários enquanto backend suspenso.

Implementação: meta alquimista-api-origin vazia por padrão; script scripts/configurar-api-estatica.cjs injeta somente origem HTTPS no index.html compilado via npm run build:static. Catálogo público consultado na entrada, tentativas GET transitórias com backoff limitado e prazo global 180 s, demais GET apenas uma repetição, POST/PUT/PATCH/DELETE sem retry automático. Nome e telefone permanecem no formulário durante espera e tentativa manual. Não persistir dados pessoais em cache/localStorage ou mostrar disponibilidade desatualizada como real. O usuário só recebe confirmação após sucesso da API. Em falha ambígua após POST, conferir agenda antes de repetir. A política de cache deve servir index.html atualizado e chunks com hash.

Validação local: 27/27 Angular, build estático compilado e origem de QA injetada após ajuste da minificação; Playwright com SPA estática real em loopback e API HTTPS simulada retornando 503 seguido de atraso de 4,5s. Campos disponíveis em 237ms local (não é previsão cloud), nome/telefone mantidos, botão bloqueado durante carregamento, dois GET por catálogo, um POST, sucesso somente após resposta simulada, zero page errors e overflow. Cinco capturas inspecionadas. Backend e Neon reais ainda precisam de teste CORS/TLS no destino. O ambiente de destino deve ser confirmado e inspecionado antes de executar qualquer DDL. A configuração privada do ambiente não integra o repositório. Não houve provisionamento, deploy nem alteração em banco real.

### Localização comercial
Defina `MAPS_URL` no ambiente de build do Static Site com o link HTTPS compartilhado pelo Google Maps (`https://maps.app.goo.gl/IDENTIFICADOR`). O build injeta a configuração pública no HTML; sem a variável, o portfólio mostra o estado demonstrativo. Não versionar o endereço comercial no código. O botão abre a localização em outra aba; o cliente seleciona Rotas no Google Maps. Não é necessário usar API key. Para exibir o mapa interativo, defina também `MAPS_EMBED_URL` com o atributo `src` do iframe oficial obtido em Google Maps → Compartilhar → Incorporar um mapa (origem `https://www.google.com`, caminho `/maps/embed`, parâmetro `pb`). Sem essa configuração, permanece o botão de rotas. A incorporação é carregada apenas na aba Localização e não requer API key. Não versione a URL real.

### Avaliações comerciais
Opcionalmente configure `MAPS_REVIEWS_SUMMARY` com nota|quantidade|AAAA-MM-DD, por exemplo `4.8|25|2026-01-01` (exemplo fictício). Informe somente dados verificados manualmente no perfil comercial, e mantenha a data real de consulta. A aba apresenta um resumo datado, sem copiar comentários nem prometer atualização automática; o link oficial abre a ficha para leitura e publicação de avaliações. A lista de comentários integrada exigiria uma solução autorizada de dados do Google; não habilitar faturamento sem aprovação.

### Contato comercial pelo WhatsApp
Defina `WHATSAPP_URL` no build estático com um link de contato HTTPS `https://wa.me/NUMERO_INTERNACIONAL` ou `https://wa.me/message/IDENTIFICADOR`; também aceita links oficiais `https://api.whatsapp.com/send/?phone=NUMERO_INTERNACIONAL` sem texto pré-preenchido. Sem configuração válida, o botão não aparece. O botão flutuante no canto inferior esquerdo abre somente o contato escolhido em outra aba; nenhuma mensagem automática, API paga ou integração de terceiros. No painel, a tela Reagendar permite combinar nova data com o cliente via wa.me sem alterar a reserva original. Após sucesso do reagendamento, apresenta mensagem com a nova data, horário, serviço e barbeiro. Em ambos os casos, o envio exige ação no WhatsApp; não registrar envio como confirmado. A URL é pública no HTML servido, mas não deve ser versionada no Git.

### Experiência comercial 2.0
A aba de reservas apresenta catálogo dinâmico, preço inicial quando o nome indica “a partir”, profissional único selecionado ao escolher o serviço, horários disponíveis em botões individuais agrupados por turno, dados do cliente por último e resumo antes da confirmação. O arquivo .ics é gerado somente após sucesso confirmado e não envia dados a outro serviço. Comprovantes locais são exibidos no topo da aba Agendamento após sucesso do POST e recuperados do localStorage do mesmo navegador, com serviço, barbeiro, data e horário, sem nome ou telefone do cliente. Expiram à meia-noite do segundo dia após o atendimento (UTC-3); limpeza ao retornar, recuperar foco ou em verificação periódica com a página aberta. A remoção local não cancela a reserva. Não são uma consulta do estado atual da agenda nem sincronizam reagendamento/cancelamento. Caso o navegador bloqueie armazenamento, o comprovante da sessão permanece e pode ser exportado como .ics. O contato WhatsApp exige número brasileiro internacional (55 + DDD + número) ou link oficial wa.me/message; entradas antigas inválidas são ocultadas sem redirecionar para contato presumido. Configure BUSINESS_ADDRESS e SITE_URL para exibir endereço comercial e metadados canônicos/JSON-LD na hospedagem. A galeria remete à ficha oficial; fotos próprias, biografia, política de cancelamento e aviso jurídico definitivo devem ser fornecidos/validados pelo responsável. Não use fotos ilustrativas como trabalhos reais.

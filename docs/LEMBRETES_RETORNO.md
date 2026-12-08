# Lembretes de retorno — homologação e publicação

## Comportamento

### Ciclo cronológico por cliente e profissional

O último agendamento válido (pela data/hora da reserva, não pela data de criação) é a referência do ciclo. Uma nova reserva posterior com o mesmo barbeiro torna os lembretes anteriores inelegíveis, mesmo se o prazo antigo já tiver vencido. A frequência da nova reserva determina o próximo ciclo, quando informada. Na candidata de marcos, se a nova reserva não tiver frequência, começa um ciclo de avisos internos nos dias 15, 20, 25 e 30 contados da nova data agendada. O cancelamento da reserva posterior permite reavaliar a anterior. O reset é lógico, sem excluir ou atualizar retroativamente o histórico e sem afetar os demais clientes.

Exemplo: 01/12 + 15 dias = 16/12. Em 10/12 o cliente agenda para 12/12, escolhe novamente 15 dias: o ciclo anterior é invalidado e o próximo vencimento é 27/12. Se ele agenda após receber um lembrete, aplica-se a mesma regra. O contato manual é decisão do barbeiro; não há envio automático ao cliente.

- A frequência de corte é opcional (15, 20 ou 30 dias), vinculada ao agendamento. Registros antigos permanecem sem frequência. O painel inclui esses clientes na categoria Sem frequência; a candidata acrescenta marcos sem frequência e exibe o próximo marco e a última aceitação pelo provedor. A consulta agrupa por cliente e profissional e informa a última data agendada válida até a data atual em Fortaleza, mesmo quando existe uma reserva posterior futura; o contador de dias não assume comparecimento. Nenhum preenchimento retroativo ou alteração de histórico é necessário.
- A data de referência é a data agendada, não uma confirmação de comparecimento. Cancelados e clientes com reserva posterior não cancelada com o mesmo barbeiro são excluídos.
- A entrega é Web Push para dispositivos cadastrados do barbeiro responsável. Nome somente conforme a preferência de privacidade do dispositivo.
- Para frequência definida, o primeiro lembrete vence na data agendada + frequência. Enquanto não existir reserva posterior válida com o mesmo barbeiro, o lembrete recorre a cada 15, 20 ou 30 dias, contados da data local da última aceitação pelo provedor. Se houver atraso, envia somente um lembrete elegível, sem acumular os ciclos perdidos. Uma reserva posterior cancelada deixa de suprimir o lembrete antigo.
- A versão publicada em 08/12/2026 inclui a aba Fidelização e o [job autenticado agendável](LEMBRETES_AGENDADOS.md); o job permanece desativado sem segredo/cron, e o processamento depende da atividade normal da API, sem keep-alive. A candidata dos marcos ainda não foi publicada.
- A aceitação pelo provedor não comprova recebimento no aparelho. A candidata reduz a janela de nova tentativa de 24h para 6h. A proteção persistente reduz duplicidades, mas não garante entrega exatamente uma vez.

## Marcos sem frequência — versão candidata

- Dias corridos exatos 15, 20, 25 e 30, em Fortaleza, desde a última reserva válida por cliente e profissional. A data agendada é a referência; não se presume presença.
- Uma nova reserva posterior válida, mesmo futura, invalida o ciclo anterior. Cancelamentos não contam; empate de data/hora é resolvido pelo ID. Se a nova reserva for cancelada, a anterior volta a ser avaliada somente se elegível.
- O claim persistente reutiliza retorno_tentativa_em e retorno_notificado_em da V10. Aceitação no dia impede nova emissão desse marco; falhas respeitam a janela de seis horas para nova tentativa no mesmo dia. Não há envio retroativo nem novos marcos após o dia 30.
- Reavaliação imediatamente antes do envio reduz a corrida com uma nova reserva; a chamada externa e a gravação não são atômicas, portanto não se garante entrega exatamente uma vez. Os marcos com prazo de um dia têm prioridade na fila.
- O aviso é destinado exclusivamente aos dispositivos vinculados ao profissional ativo, com identificação do cliente conforme a preferência de privacidade do dispositivo. Não envia mensagem ao cliente. A opção pública foi renomeada para Não informar frequência, com nota sobre avisos internos.
- Não há migração nova, preenchimento retroativo de frequência ou alteração direta dos agendamentos. O agendador ainda precisa ser ativado para não depender do tráfego normal. Limites e indisponibilidade podem impedir um marco no dia exato.
- QA local: 76 testes Angular e build; 163 testes JVM aprovados, 27 ignorados por ambiente; 1 integração PostgreSQL 17 descartável executada à parte, incluindo os quatro marcos, isolamento, privacidade, cancelamento, reserva posterior, empate, supressão, tentativa após falha e recorrência; teste de service worker aprovado. Homologação nativa e recebimento físico pendentes.

## Evidências da versão recorrente (08/12/2026)

- Regressão JVM: 154 testes aprovados, sem falhas (suítes de integração PostgreSQL separadas).
- Teste dedicado com PostgreSQL 17 descartável e provedor simulado: 3 testes aprovados (2 unitários já incluídos nos 154 e 1 de integração), incluindo os três intervalos, novo ciclo após reserva posterior, mudança de frequência, supressão da reserva antiga, cancelamento, isolamento, atraso e nova tentativa após falha.
- Imagem GraalVM local `alquimista-barbearia:retorno-recorrente-20261208`: build e suíte nativa concluídos com sucesso. 125 cenários de regressão, 14 de retorno e 8 de recorrência, totalizando 147 verificações nessas três suítes; criptografia, persistência e TLS também aprovados. Não equivale a recebimento em aparelho físico.
- Nenhuma migração ou teste em produção foi realizado.

## Evidências locais da versão inicial de lembrete único (08/12/2026)

Os resultados abaixo são históricos e descrevem a primeira versão antes da recorrência.
- 154 testes de backend sem falhas, excluídas as suítes de integração com banco que exigem configuração própria.
- 69 testes de frontend sem falhas após corrigir a interceptação do clique pelo rótulo do seletor; compilação estática aprovada.
- LembreteRetornoPostgresTest: banco PostgreSQL 17 descartável em loopback, WebPushSender simulado. Valida isolamento, elegibilidade, privacidade, persistência e supressão de repetição após recriar serviço.
- Migração V10 exercitada anteriormente em banco descartável, sem perda de dados legados; reexecução idempotente.
- node --test native/qa/retorno-service-worker.test.cjs: valida título, corpo e destino do clique com APIs simuladas.
- Edge headless com API fictícia e servidor local: inspeção visual e interação com o seletor em 390x844 e 1440x900; seleção de 20 dias e retorno à opção sem lembrete aprovados. Nenhuma reserva enviada.
- 26 testes adicionais de integração com PostgreSQL 17.9 descartável (25 agendamentos/concorrência e 1 cadeia histórica de migrações): PASS.
- Imagem local GraalVM CE 25.0.2 linux/amd64 `alquimista-barbearia:retorno-candidate-20261208`, ID `sha256:10e47c190379c89ef40b32186ae04878bef98ef71a9cfd6217d15e933eb6c302`: build PASS. `native/qa/run.sh` PASS, 125 cenários de regressão e 14 novos cenários de retorno, persistência de frequência no reagendamento, elegibilidade e entrega criptografada confirmadas pelo provedor fictício, TLS verify-full positivo e hostname incorreto rejeitado. Memória amostrada no início local: 77,1 MiB/512 MiB; inicialização medida pelo Spring: 1,702 s (ambiente local, não equivale a produção).
- Pendente: entrega em aparelho físico e confirmação de backup protegido. Nenhum teste utiliza produção. Verificar se o dispositivo está inscrito com chaves de conteúdo (detalhes disponíveis); uma inscrição antiga sem chaves pode receber somente a mensagem genérica do service worker. Não confundir aceitação do provedor com recebimento específico.

## Referências de produção conferidas em 08/12/2026 (somente metadados)
- Frontend: deploy `dep-dcbapi3rjlhs73ck4pag`, commit `eeac5828917e29d98d73c1f318304289bf60f64f`, live, publicação automática na main.
- API: deploy `dep-dc9cjul9el5s73bb4f5g`, commit `444dca513eefae89a79f0f576a5194cbcca3ed84`, live, publicação automática desabilitada. Dockerfile do commit referencia `ghcr.io/ltompson/alquimista-barbearia-native@sha256:c10a71f9378362193ffda45865d4261eeca6cfb7843117e4f4af2656a4672ebe`.
- Rollback homologado localmente em 08/12: a imagem anterior, baixada pelo digest exato do Dockerfile publicado, passou os 125 cenários de regressão, persistência de duração, Web Push e TLS em PostgreSQL descartável já migrado para V10 (`QA_ROLLBACK_ONLY=1`). O modo não valida novos lembretes, indisponíveis no backend anterior. Não é teste sobre produção. Um reagendamento durante rollback pode perder a frequência na nova reserva; avaliar antes da retomada.
- Não mesclar o frontend na main antes de homologar a nova imagem e preparar a publicação coordenada: o auto deploy pode publicar o formulário antes da API nova. O digest da imagem candidata local não equivale a um digest já publicado no GHCR.
- Backup: o documento ENTREGA_E_OPERACAO.md registra ensaio aprovado com dados fictícios em 03/12, mas primeiro backup real, certificado, destino e agendamento ainda pendentes de confirmação. Não solicitar chaves privadas ou credenciais no chat.

## Imagem candidata publicada (08/12/2026)
- Quality checks [48076102543](https://github.com/ltompson/alquimista-barbearia/actions/runs/48076102543): PASS.
- GraalVM Native [48082682655](https://github.com/ltompson/alquimista-barbearia/actions/runs/48082682655), commit `8b471ae03cd049fbac4f2c7566aea5b0927acf32`: compilação, homologação (125 + 14 + 8 cenários, TLS), auditoria e publicação PASS.
- Imagem publicada: `ghcr.io/ltompson/alquimista-barbearia-native@sha256:24e4787281a8f1f41b9655c9db64473863258137805672560bdc77bac79f7555`. Dockerfile candidato fixado nesse digest; não corresponde a deploy comercial.
- Teste de V10 em PostgreSQL descartável: transação única com lock_timeout 750 ms e statement_timeout 15 s; contenção simulada abortou em 812 ms sem alterações parciais; execução sem contenção e reexecução preservaram registros anteriores. Em produção, DDL pode adquirir bloqueios breves e não há garantia de indisponibilidade zero.

## Portão de publicação
1. Backup de produção permanece recomendado, mas foi retirado do escopo por decisão do responsável pela atividade. Sem backup confirmado, não há garantia de recuperação de dados; rollback da aplicação não substitui recuperação de dados.
2. Branch candidata e imagem publicadas; confirmar digest e referências de rollback. Não mesclar na main antes de preparar a sequência de publicação.
3. Com autorização específica, revisar schema de produção e aplicar somente V10, em transação controlada, sem seeds, DELETE, TRUNCATE ou preenchimento retroativo; verificar contagem e integridade sem expor registros.
4. Publicar backend compatível primeiro, depois frontend. Preservar VAPID e inscrições atuais.
5. Validar versão, logs e comportamento sem criar reservas fictícias de produção. Testar recebimento em ambiente de homologação/dispositivo autorizado.
6. Se houver regressão, retornar às versões anteriores, mantendo colunas aditivas; não remover dados ou colunas automaticamente. Investigar antes de qualquer mudança corretiva em produção.

A publicação e a migração de produção não foram executadas nesta etapa.

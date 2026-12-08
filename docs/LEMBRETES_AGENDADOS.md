# Processamento agendado de lembretes — proposta de homologação

## Custo e funcionamento

O Render Free suspende a API após inatividade. O processamento apenas por atividade do sistema não assegura o dia de vencimento. A opção proposta usa Cloudflare Workers Free, Cron Triggers, sem manter o Render acordado continuamente. O Neon e o Render continuam nos planos gratuitos existentes.

- 08:00, 14:30 e 20:45 no horário de Fortaleza (UTC-3): três verificações diárias.
- O job chama exclusivamente POST /api/jobs/retornos. Não lê dados de clientes fora da API nem acessa o banco diretamente. O segredo exclusivo fica nas configurações privadas do Render e do Worker. Sem segredo válido a rota não processa; um token de login comum não autoriza o job.
- A API localiza barbeiros com ciclo vencido e dispositivo cadastrado, mantendo o filtro por profissional, limite de 10 barbeiros por job e de 20 lembretes por barbeiro. O mecanismo de claim persistente limita novas tentativas a uma por seis horas e impede reenvio de ciclos já aceitos. A seleção segue as regras de retorno: frequência escolhida com recorrência e, na candidata de marcos, frequência não informada com avisos nos dias exatos 15, 20, 25 e 30 desde a última reserva válida. Marcos têm prioridade e não são acumulados se perderem o dia previsto.
- O Worker faz uma tentativa por horário; uma falha transitória de transporte pode gerar uma única repetição. Não é um ping de keep-alive. Sem alterações de plano, pagamento, cobrança por uso adicional ou conexão externa direta ao Neon.
- Em 31 dias, são 93 verificações agendadas (até 186 chamadas contando a única repetição por execução). Se todos os 93 eventos reativarem uma API que permanecer inativa após a execução, a janela de 15 minutos de Render corresponde a aproximadamente 23,25 horas adicionais, fora o tempo efetivo de processamento. A medição real depende da sobreposição com tráfego normal e das políticas do provedor. Não representa garantia de franquia; monitorar consumo mensal.
- A meta é o dia previsto, não uma garantia de segundo exato. Falhas de rede, suspensão, quota esgotada e aparelho offline podem atrasar o recebimento. Aceitação pelo provedor não comprova recebimento no aparelho.

Referências oficiais:
- https://render.com/docs/free
- https://developers.cloudflare.com/workers/platform/limits/
- https://developers.cloudflare.com/workers/configuration/cron-triggers/
- https://developers.cloudflare.com/workers/platform/pricing/

## Ativação (somente após homologação e autorização)

O arquivo de Worker fica em `ops/retorno-worker`. O serviço deve permanecer em Workers Free. Não ativar enquanto o backend novo não estiver homologado e publicado. Usar um segredo aleatório de 256 bits representado em 64 dígitos hexadecimais, exclusivo do job, configurado de forma privada como RETURN_JOB_TOKEN no Render e no Worker; nunca incluir o segredo no código, logs, repositório ou chat. O Worker não possui rota HTTP pública. Antes da ativação, validar o endpoint em ambiente descartável e conferir consumo/limites; conferir o plano e as permissões da conta Cloudflare. Depois, verificar o resultado dos três primeiros ciclos de execução e as notificações no dispositivo autorizado. O job não está habilitado em produção nesta versão de desenvolvimento.

## Homologação e imagem candidata (08/12/2026)

- Quality checks [48092754248](https://github.com/ltompson/alquimista-barbearia/actions/runs/48092754248): PASS, commit `75a58d262aa534967760da72b45653773947fff5`.
- GraalVM Native [48097693701](https://github.com/ltompson/alquimista-barbearia/actions/runs/48097693701), segunda tentativa: compilação, PostgreSQL descartável e TLS, auditoria e publicação PASS. A primeira tentativa falhou por HTTP 429 do Maven Central, antes da compilação.
- Imagem candidata: `ghcr.io/ltompson/alquimista-barbearia-native@sha256:0ed51f643fcc349593faa495bb87e604e4ddf869098511d64164c8c69b85d70b`. Manifesto conferido no GHCR; Dockerfile candidato fixado ao digest. Sem alteração de schema para esta versão.
- Publicação comercial e ativação do agendador ainda pendentes; o digest candidato não representa a versão em produção. Validação física do recebimento pendente.

Para desativar, remover Cron Triggers e o segredo da configuração privada do Worker; manter os lembretes por atividade normal da API.

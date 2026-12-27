#!/usr/bin/env bash
set -euo pipefail
# Homologação somente local/CI, banco descartável e TLS verify-full.
cd "$(dirname "$0")/../.."
export MSYS_NO_PATHCONV=1
image="${1:-alquimista-barbearia:native-candidate}"
suffix="$$"
network="alq-native-qa-$suffix"
db="alq-native-db-$suffix"
app="alq-native-api-$suffix"
bad="alq-native-tls-negative-$suffix"
push="alq-native-push-$suffix"
certs="alq-native-certs-$suffix"
pw="$(openssl rand -hex 24)"
jwt="$(openssl rand -hex 32)"
cleanup() {
  docker rm -f "$push" "$bad" "$app" "$db" >/dev/null 2>&1 || true
  docker volume rm "$certs" >/dev/null 2>&1 || true
  docker network rm "$network" >/dev/null 2>&1 || true
}
trap cleanup EXIT
docker network create --internal "$network" >/dev/null
docker volume create "$certs" >/dev/null
docker run --rm --network none --user 0 -v "$certs:/certs" --entrypoint sh postgres:17 -ec '
  cd /certs
  openssl req -x509 -newkey rsa:2048 -nodes -days 1 -subj /CN=Alquimista-QA-CA -keyout ca.key -out ca.crt >/dev/null 2>&1
  openssl req -newkey rsa:2048 -nodes -subj /CN=db -keyout server.key -out server.csr >/dev/null 2>&1
  printf "subjectAltName=DNS:db,DNS:fcm.googleapis.com\nextendedKeyUsage=serverAuth\n" > ext
  openssl x509 -req -in server.csr -CA ca.crt -CAkey ca.key -CAcreateserial -days 1 -extfile ext -out server.crt >/dev/null 2>&1
  chown postgres:postgres server.key
  chmod 600 server.key
  rm -f ca.key server.csr ca.srl ext
'
docker run --rm --network none --user 0 -v "$certs:/certs" --entrypoint sh eclipse-temurin:25-jdk -ec '
  keytool -importcert -noprompt -alias qa-ca -file /certs/ca.crt -keystore /certs/qa.p12 -storepass changeit -storetype PKCS12 >/dev/null 2>&1
  chmod 644 /certs/qa.p12
'
docker run -d --name "$db" --network "$network" --network-alias db --network-alias wrong-host \
  --tmpfs /var/lib/postgresql/data -v "$certs:/certs:ro" -e "POSTGRES_PASSWORD=$pw" -e POSTGRES_DB=bench \
  postgres:17 -c ssl=on -c ssl_cert_file=/certs/server.crt -c ssl_key_file=/certs/server.key >/dev/null
for i in $(seq 1 60); do
  if docker exec "$db" pg_isready -h 127.0.0.1 -U postgres -d bench >/dev/null 2>&1; then break; fi
  sleep 1
done
docker exec "$db" pg_isready -h 127.0.0.1 -U postgres -d bench >/dev/null
for f in V1__estrutura_inicial.sql V2__adiciona_duracao_agendamentos.sql V4_5__bloqueios_intervalo_e_afetados.sql V6__notificacoes_push.sql V7__push_conteudo.sql V8__recuperacao_conta.sql V9__catalogo_por_barbeiro.sql V10__lembretes_retorno.sql V11__cartao_fidelidade.sql; do
  docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < "docs/migrations-proposta/$f" >/dev/null
done
docker exec "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench -c "CREATE EXTENSION pgcrypto; INSERT INTO barbeiros(nome,telefone) VALUES ('QA Barbeiro','11900000001'),('QA Outro','11900000002'); INSERT INTO admins(nome,usuario,senha,role,barbeiro_id) VALUES ('QA Admin','qa-admin',crypt('qa-fixture-pass',gen_salt('bf',10)),'ADMIN',2),('QA Staff','qa-staff',crypt('qa-fixture-pass',gen_salt('bf',10)),'FUNCIONARIO',1),('QA Global','qa-global',crypt('qa-fixture-pass',gen_salt('bf',10)),'ADMIN',NULL);" >/dev/null
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < native/qa/catalogo-fixture.sql >/dev/null
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < docs/migrations-proposta/V5__duracao_real_servicos.sql >/dev/null
# Idempotência e conferência do catálogo completo (apenas banco descartável).
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < docs/migrations-proposta/V5__duracao_real_servicos.sql >/dev/null
durations=$(docker exec "$db" psql -At -U postgres -d bench -c "SELECT string_agg(duracao_minutos::text, ',' ORDER BY id) FROM servicos;")
[[ "$durations" == '45,30,15,50,50,55,80,90,120,120,20,25,30,25' ]]
echo PASS_CATALOGO_V5
# Catalogo original pertence ao barbeiro 1; servico equivalente do barbeiro 2.
docker exec "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench -c "UPDATE servicos SET barbeiro_id=1; INSERT INTO servicos(nome,preco,duracao_minutos,ativo,barbeiro_id) SELECT nome,preco,duracao_minutos,ativo,2 FROM servicos WHERE id=1;" >/dev/null
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < docs/migrations-proposta/V9__catalogo_por_barbeiro.sql >/dev/null
echo PASS_MIGRATION_V9
# Chaves efêmeras de teste, nunca utilizadas em produção.
read -r push_public push_private <<< "$(node -e 'const c=require("node:crypto");const {publicKey,privateKey}=c.generateKeyPairSync("ec",{namedCurve:"prime256v1"});const j=publicKey.export({format:"jwk"});console.log(Buffer.concat([Buffer.from([4]),Buffer.from(j.x,"base64url"),Buffer.from(j.y,"base64url")]).toString("base64url")+" "+privateKey.export({format:"der",type:"pkcs8"}).toString("base64url"));')"
[[ -n "$push_public" && -n "$push_private" ]]
docker run -d --name "$push" --network "$network" --network-alias fcm.googleapis.com \
  --user 0 -v "$certs:/certs:ro" -e "QA_PUSH_PUBLIC=$push_public" \
  --entrypoint node node:24-bookworm-slim -e "$(cat native/qa/push-provider.cjs)" >/dev/null
# V6 idempotente, sem alterações nas reservas.
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < docs/migrations-proposta/V6__notificacoes_push.sql >/dev/null
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < docs/migrations-proposta/V7__push_conteudo.sql >/dev/null
echo PASS_MIGRATION_V7
echo PASS_MIGRATION_V6
echo FIXTURE_TLS_READY
run_app() {
  local name="$1" host="$2"
  shift 2
  docker run -d --name "$name" --network "$network" --cpus "${QA_CPU:-0.15}" --memory 512m --memory-swap 512m \
    -v "$certs:/qa-tls:ro" -e "DB_URL=jdbc:postgresql://$host:5432/bench?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory" \
    -e DB_USERNAME=postgres -e "DB_PASSWORD=$pw" -e "JWT_SECRET=$jwt" \
    -e "PUSH_PUBLIC_KEY=$push_public" -e "PUSH_PRIVATE_KEY=$push_private" \
    -e SPRING_DATASOURCE_HIKARI_CONNECTIONTIMEOUT=5000 -e SPRING_DATASOURCE_HIKARI_INITIALIZATIONFAILTIMEOUT=5000 \
    --entrypoint /app/alquimista "$image" -Xmx230m -Duser.timezone=America/Fortaleza \
    -Djavax.net.ssl.trustStore=/qa-tls/qa.p12 -Djavax.net.ssl.trustStorePassword=changeit "$@" >/dev/null
}
start=$(date +%s)
run_app "$app" db
ready=false
for i in $(seq 1 120); do
  if [[ "$(docker inspect --format '{{.State.Status}}' "$app")" != running ]]; then
    docker logs --tail 30 "$app"; exit 1
  fi
  if docker logs "$app" 2>&1 | grep -q 'Started AgendamentosApplication in'; then ready=true; break; fi
  sleep 1
done
[[ "$ready" == true ]] || { echo STARTUP_TIMEOUT; exit 1; }
echo "STARTUP_WALL_SECONDS=$(( $(date +%s)-start ))"
docker logs "$app" 2>&1 | grep 'Started AgendamentosApplication in'
docker stats --no-stream --format '{{.MemUsage}}' "$app"
if ! docker run --rm -i --network "container:$app" --entrypoint node node:24-bookworm-slim - < native/qa/qa-native.cjs; then
  docker logs --tail 35 "$app" 2>&1 | grep -E "Erro não tratado|Erro n.o tratado|Banco temporariamente|Falha|WARN|ERROR" || true
  exit 1
fi
# A resposta administrativa permanece reduzida; confirme a duração persistida diretamente no banco de QA.
snapshots=$(docker exec "$db" psql -At -U postgres -d bench -c "SELECT count(*) FROM agendamentos WHERE duracao_minutos IS DISTINCT FROM 45;")
[[ "$snapshots" == 0 ]]
echo PASS_DURACAO_PERSISTIDA
# Modo explícito de rollback: somente a regressão compatível com a versão anterior.
if [[ "${QA_ROLLBACK_ONLY:-0}" != 1 ]]; then
# Reiniciar somente o contêiner descartável de QA: zera o rate limit da suíte anterior.
docker rm -f "$app" >/dev/null
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < native/qa/retorno-fixture.sql >/dev/null
run_app "$app" db
ready=false
for i in $(seq 1 120); do
  if [[ "$(docker inspect --format '{{.State.Status}}' "$app")" != running ]]; then docker logs --tail 30 "$app"; exit 1; fi
  if docker logs "$app" 2>&1 | grep -q 'Started AgendamentosApplication in'; then ready=true; break; fi
  sleep 1
done
[[ "$ready" == true ]] || { echo STARTUP_RETORNO_TIMEOUT; exit 1; }
docker run --rm -i --network "container:$app" --entrypoint node node:24-bookworm-slim - < native/qa/retorno-native.cjs
sent=$(docker exec "$db" psql -At -U postgres -d bench -c "SELECT string_agg(c.nome, ',' ORDER BY c.nome) FROM agendamentos a JOIN clientes c ON c.id=a.cliente_id WHERE a.retorno_notificado_em IS NOT NULL;")
[[ "$sent" == 'Cliente Retorno A,Cliente Retorno B' ]]
echo PASS_RETORNO_ELEGIBILIDADE_PERSISTIDA
freq=$(docker exec "$db" psql -At -U postgres -d bench -c "SELECT string_agg(a.status || ':' || a.frequencia_retorno_dias, ',' ORDER BY a.status) FROM agendamentos a JOIN clientes c ON c.id=a.cliente_id WHERE c.nome='Cliente QA Frequencia';")
[[ "$freq" == 'AGENDADO:20,CANCELADO:20' ]]
echo PASS_RETORNO_FREQUENCIA_PERSISTIDA
mocklogs="$(docker logs "$push" 2>&1)"
[[ "$(grep -c 'MOCK_RETORNO_PASS /fcm/send/retorno-a' <<< "$mocklogs")" == 1 ]]
[[ "$(grep -c 'MOCK_RETORNO_PASS /fcm/send/retorno-b' <<< "$mocklogs")" == 1 ]]
echo PASS_RETORNO_PUSH_CRIPTOGRAFADO
# Simular o próximo vencimento exclusivamente nas marcas de controle da fixture.
docker rm -f "$app" >/dev/null
docker exec "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench -c "UPDATE agendamentos SET retorno_notificado_em=(now() AT TIME ZONE 'America/Fortaleza') - frequencia_retorno_dias * interval '1 day', retorno_tentativa_em=NULL WHERE retorno_notificado_em IS NOT NULL; UPDATE push_dispositivos SET ultimo_status=NULL WHERE endpoint LIKE '%/retorno-a' OR endpoint LIKE '%/retorno-b';" >/dev/null
run_app "$app" db
ready=false
for i in $(seq 1 120); do
  if [[ "$(docker inspect --format '{{.State.Status}}' "$app")" != running ]]; then docker logs --tail 30 "$app"; exit 1; fi
  if docker logs "$app" 2>&1 | grep -q 'Started AgendamentosApplication in'; then ready=true; break; fi
  sleep 1
done
[[ "$ready" == true ]] || { echo STARTUP_RECORRENCIA_TIMEOUT; exit 1; }
docker run --rm -i --network "container:$app" --entrypoint node node:24-bookworm-slim - --recorrencia < native/qa/retorno-native.cjs
mocklogs="$(docker logs "$push" 2>&1)"
[[ "$(grep -c 'MOCK_RETORNO_PASS /fcm/send/retorno-a' <<< "$mocklogs")" == 2 ]]
[[ "$(grep -c 'MOCK_RETORNO_PASS /fcm/send/retorno-b' <<< "$mocklogs")" == 2 ]]
echo PASS_RECORRENCIA_PUSH_CRIPTOGRAFADO
# Marco exato de 25 dias em cliente legado; demais ciclos já aceitos hoje.
docker rm -f "$app" >/dev/null
docker exec "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench -c "UPDATE agendamentos SET data_hora=(now() AT TIME ZONE 'America/Fortaleza')::date - 25 + time '09:00' WHERE cliente_id=(SELECT id FROM clientes WHERE nome='Cliente Retorno Legado'); UPDATE push_dispositivos SET ultimo_status=NULL WHERE endpoint LIKE '%/retorno-a' OR endpoint LIKE '%/retorno-b';" >/dev/null
run_app "$app" db
ready=false
for i in $(seq 1 120); do
  if [[ "$(docker inspect --format '{{.State.Status}}' "$app")" != running ]]; then docker logs --tail 30 "$app"; exit 1; fi
  if docker logs "$app" 2>&1 | grep -q 'Started AgendamentosApplication in'; then ready=true; break; fi
  sleep 1
done
[[ "$ready" == true ]] || { echo STARTUP_MARCOS_TIMEOUT; exit 1; }
docker run --rm -i --network "container:$app" --entrypoint node node:24-bookworm-slim - --marcos < native/qa/retorno-native.cjs
mocklogs="$(docker logs "$push" 2>&1)"
[[ "$(grep -c 'MOCK_MARCO_PASS /fcm/send/retorno-a' <<< "$mocklogs")" == 1 ]]
[[ "$(grep -c 'MOCK_MARCO_PASS /fcm/send/retorno-b' <<< "$mocklogs" || true)" == 0 ]]
echo PASS_MARCO_PUSH_CRIPTOGRAFADO
# Suíte de fidelidade: fixtures e nova instância isoladas, sem reservas reais.
docker rm -f "$app" >/dev/null
docker exec -i "$db" psql -v ON_ERROR_STOP=1 -U postgres -d bench < native/qa/fidelidade-fixture.sql >/dev/null
run_app "$app" db
ready=false
for i in $(seq 1 120); do
  if [[ "$(docker inspect --format '{{.State.Status}}' "$app")" != running ]]; then docker logs --tail 30 "$app"; exit 1; fi
  if docker logs "$app" 2>&1 | grep -q 'Started AgendamentosApplication in'; then ready=true; break; fi
  sleep 1
done
[[ "$ready" == true ]] || { echo STARTUP_FIDELIDADE_TIMEOUT; exit 1; }
docker run --rm -i --network "container:$app" --entrypoint node node:24-bookworm-slim - < native/qa/fidelidade-native.cjs
auditoria=$(docker exec "$db" psql -At -U postgres -d bench -c "SELECT count(*) FROM fidelidade_correcoes WHERE decisao_anterior='NAO_REALIZADO' AND decisao_nova='REALIZADO' AND corrigido_por='qa-global' AND registrado_por_anterior='qa-staff';")
[[ "$auditoria" == 1 ]]
echo PASS_FIDELIDADE_AUDITORIA_PERSISTIDA
else
  echo QA_ROLLBACK_ONLY: cenarios exclusivos da nova funcionalidade nao se aplicam
fi
mocklogs="$(docker logs "$push" 2>&1)"
if grep -q MOCK_VAPID_FAIL <<< "$mocklogs"; then echo FAIL_MOCK_VAPID; exit 1; fi
grep -q "MOCK_VAPID_PASS" <<< "$mocklogs"
grep -q "MOCK_ENCRYPTED_PASS" <<< "$mocklogs"
# O barbeiro anterior nao recebe notificacao do reagendamento.
if grep -q "MOCK_VAPID_PASS /fcm/send/staff-reag" <<< "$mocklogs"; then echo FAIL_PUSH_WRONG_RECIPIENT; exit 1; fi
grep -q "MOCK_VAPID_PASS /fcm/send/admin-reag" <<< "$mocklogs"
echo PASS_PUSH_RECIPIENT_SCOPE
echo PASS_MOCK_ENCRYPTED
echo PASS_MOCK_VAPID
tls_count=$(docker exec "$db" psql -At -U postgres -d bench -c "SELECT count(*) FROM pg_stat_ssl s JOIN pg_stat_activity a ON s.pid=a.pid WHERE s.ssl AND a.datname='bench';")
[[ "$tls_count" -gt 0 ]]
echo "PASS conexao PostgreSQL com TLS verify-full ($tls_count conexoes)"
# Mesmo CA, host que não consta no SAN: deve falhar, não apenas emitir aviso.
run_app "$bad" wrong-host
for i in $(seq 1 60); do
  if [[ "$(docker inspect --format '{{.State.Status}}' "$bad")" == exited ]]; then break; fi
  if docker logs "$bad" 2>&1 | grep -q 'Started AgendamentosApplication in'; then echo FAIL_TLS_HOSTNAME; exit 1; fi
  sleep 1
done
[[ "$(docker inspect --format '{{.State.Status}}' "$bad")" == exited ]]
[[ "$(docker inspect --format '{{.State.ExitCode}}' "$bad")" != 0 ]]
badlogs="$(docker logs "$bad" 2>&1)"
if ! grep -Eiq 'hostname|host name|does not match|could not be verified' <<< "$badlogs"; then
  echo FAIL_TLS_NEGATIVE_INCONCLUSIVE
  docker logs --tail 25 "$bad"; exit 1
fi
echo PASS_TLS_HOSTNAME_REJECTED
echo NATIVE_TLS_QA_PASS

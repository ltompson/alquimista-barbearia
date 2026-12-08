# Demonstração local descartável

O ambiente de portfólio usa PostgreSQL, Spring Boot JVM e Angular via Nginx. Não usa o Neon, o Render, credenciais comerciais ou notificações externas. Somente o Nginx é publicado, em 127.0.0.1:8090; banco e API estão na rede interna. O banco fica em memória/armazenamento temporário do contêiner e é reinicializado ao recriar o serviço.

## Executar

Pré-requisito: Docker com Compose v2 e acesso às imagens e repositórios de dependências no primeiro build.

```sh
docker compose -f compose.demo.yml up -d --build
docker compose -f compose.demo.yml ps
```

Abra http://127.0.0.1:8090/ . O painel fica em http://127.0.0.1:8090/admin/login . Se a API ainda estiver inicializando, aguarde a resposta 200 de http://127.0.0.1:8090/healthz.

| Usuário **fictício** | Senha exclusivamente local | Escopo |
| --- | --- | --- |
| demo-admin | demo-local-only | Agenda e catálogo do Profissional A; gestão da equipe |
| demo-staff | demo-local-only | Agenda e catálogo do Profissional B |
| demo-manutencao | demo-local-only | Manutenção global |

Use somente nomes e telefones fictícios na demonstração. Não exponha a porta, não hospede esta configuração publicamente e não reutilize senhas ou chaves da demonstração. O WhatsApp comercial e o Web Push estão desabilitados no demo. O ambiente local usa HTTP e JDBC sem TLS exclusivamente na rede descartável; **produção mantém HTTPS e TLS verify-full**.

Para parar e remover apenas a demonstração:

```sh
docker compose -f compose.demo.yml down
```

## Esquema e evolução

O Compose inicializa um banco vazio com a cadeia V1, V2, V4.5, V6, V7, V8, V9 e V10 e a massa fictícia `demo/seed.sql`. V5 é uma atualização de catálogo comercial, não uma alteração estrutural; não é necessária para a massa demo, que já tem durações. O Flyway continua desativado no ambiente comercial para evitar alterações automáticas não autorizadas. Não execute estes seeds na produção.

## Testes e cobertura

```sh
cd agendamentos
bash mvnw -B verify
# relatório: target/site/jacoco/index.html
cd ../barbearia-frontend
npm ci
npm test -- --watch=false --coverage --coverage-reporters=html --coverage-reporters=text-summary --coverage-reporters=lcov
npm run build
# relatório: coverage/
```

No Windows, substitua `bash mvnw` por `mvnw.cmd` (PowerShell: `.\mvnw.cmd`). Os testes PostgreSQL opt-in exigem o cluster temporário protegido descrito nos testes. A homologação nativa usa o script `native/qa/run.sh` e banco TLS descartável, não o Compose demo.

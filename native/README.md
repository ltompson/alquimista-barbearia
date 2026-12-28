# GraalVM Native Image — homologação experimental

Esta branch não substitui a versão em produção. O frontend permanece no Static Site; a imagem nativa contém somente a API. Nenhuma migração ou credencial real é usada nos builds/testes.

## Build e teste local (Docker Linux/amd64)
```sh
docker build --platform linux/amd64 -f Dockerfile.native -t alquimista-barbearia:native-candidate .
bash native/qa/run.sh alquimista-barbearia:native-candidate
```

O build gera Spring AOT com configuração fictícia, compila com GraalVM CE 25.0.2 e empacota um runtime Oracle Linux 10 slim sem JDK/compilador. O binário é compilado com `-march=compatibility`, roda como UID 10001 e tem heap limitado a 230 MiB. Os metadados foram coletados usando o Tracing Agent e os cenários de homologação, inclusive JDBC com TLS. A exclusão específica do recurso ServiceLoader do BytecodeProvider evita a carga indevida do Byte Buddy (Spring Framework #35118). O modo nativo não deve ser promovido após alterações de dependências ou modelos sem repetir os testes e, se necessário, renovar os metadados.

O teste cria uma rede interna, um PostgreSQL 17 descartável, uma CA de teste e um certificado de servidor com SAN DNS:db. A conexão usa sslmode=verify-full e DefaultJavaSSLFactory; a CA de teste fica apenas no ambiente QA. Testa 20 cenários HTTP, confirma TLS no PostgreSQL e exige rejeição de hostname incompatível. Nenhuma reserva fictícia deve ser feita na agenda real. O script remove seus próprios contêineres, volumes e rede ao terminar.

## Evidência de homologação local — 02/12/2026

Build integral aprovado, compilação nativa de 3m13s e imagem Linux/amd64 de 368425299 bytes (aproximadamente 351 MiB). ID local: `sha256:2e149dd6dbb6d8a64d4a99e4202b67739abee737df21e620557a8b18763f9cce`. Inicialização total 4 s, Spring 1,789 s, memória 74,04 MiB em 0,15 CPU/512 MiB. Os 20 testes HTTP passaram, PostgreSQL confirmou duas conexões TLS e o hostname incorreto foi rejeitado. Runtime não contém JDK, compilador ou variáveis DB_URL/JWT_SECRET. Nenhum recurso de teste remanescente. O TLS usa CA fictícia exclusivamente na homologação; a conexão efetiva com Neon permanece pendente. A correção da nomenclatura de variáveis de QA do Hikari segue Spring Boot #51363. Não confundir a medição local com a reativação real do Render.

## Pipeline gratuito (proposto)
- Workflow `.github/workflows/graalvm-native.yml`: build e homologação em executor padrão ubuntu-24.04, somente na branch experimental. Não dispara deploy.
- GitHub Actions padrão para repositórios públicos é gratuito; GHCR oferece armazenamento e transferência gratuitos atualmente. Confirmar as condições na data de publicação.
- A publicação da imagem GHCR exige autorização explícita e sucesso dos testes. O commit autorizado pode conter o marcador `[publish-native]` para permitir publicação após build/QA; outros pushes executam apenas build/QA. A entrada publish é false por padrão; workflow_dispatch só estará disponível quando o workflow também existir na branch padrão. Não usar PAT ou credencial de produção no build.
- Referenciar a imagem por digest imutável, não latest. Uma imagem nova no GHCR pode nascer privada; revisar visibilidade antes de usar no Render e nunca publicar segredos.

## Release nativa — 02/12/2026

GitHub Actions run 46960247607 (segunda tentativa): build 4m56s, pico 6,09 GB, startup 3 s (Spring 1,466 s), 72,2 MiB em 0,15 CPU/512 MiB, 20/20 verificações HTTP e TLS com hostname incorreto rejeitado. Imagem publicada e manifesto público confirmado: `ghcr.io/ltompson/alquimista-barbearia-native@sha256:b578c8606d40a67cc0306c8b88a83ee3c30dcde2ce8f17a6eed66218f41a0ff1`. O Dockerfile de release utiliza esse digest imutável. O Dockerfile.jvm preserva o build anterior para rollback. Alterações futuras no backend exigem novo build, homologação e atualização explícita do digest; o simples push de código Java não recompila a imagem fixada. O frontend público permanece no Static Site; a API nativa não serve a SPA embutida antiga. A franquia disponível foi confirmada pelo usuário (494 min restantes e limite de gasto adicional de pipeline US$ 0). Resultados de produção devem ser verificados separadamente.

## Release de duração real e identidade visual — 03/12/2026

GitHub Actions run [47076845647](https://github.com/ltompson/alquimista-barbearia/actions/runs/47076845647), commit `c2c47a9`: compilação nativa 4m31s, inicialização total 2 s (Spring 1,384 s), memória inicial 72,11 MiB em 0,15 CPU/512 MiB, 23/23 cenários HTTP aprovados, V5 idempotente, duração persistida e TLS verify-full com rejeição do hostname incorreto. Imagem pública homologada: `ghcr.io/ltompson/alquimista-barbearia-native@sha256:e786fb2fe26a0d3420aa0f7c9e1ff2af725955d7f5710ae1cc086bdcdbe0bbdd`. O Dockerfile de release fixa esse digest. A implantação requer aplicar a atualização de catálogo V5 no banco existente depois de verificar a API nova. Não modificar reservas reais anteriores. A validação em produção é separada. Para reversão, preservar o digest anterior e verificar a compatibilidade com reservas criadas após a migração; não restaurar indiscriminadamente o banco.

## Procedimento de implantação e rollback
O backend real é um serviço Free ligado ao repositório Git. A opção preferida é manter a URL e o serviço existentes, usando um Dockerfile de release com apenas FROM apontando para o digest da imagem homologada no GHCR. Não criar outro serviço Free sem recalcular a franquia compartilhada. Alternativamente, Render suporta serviços baseados em imagem; verificar possibilidade de trocar a fonte do serviço existente antes de considerar migração de URL.
Manter variáveis privadas existentes, schema validate, TLS verify-full, healthz, suspensão por inatividade e limites de conexão. Conferir cota de build, banda e limite de gastos antes do deploy; não pressupor saldo suficiente. Não publicar automaticamente a partir do workflow experimental.
Após deploy autorizado, conferir SHA/digest, logs, healthz e catálogos públicos; verificar TLS com o destino, medir o primeiro acesso após suspensão natural e monitorar memória. Não gravar dados de teste em produção. Reverter à versão Java estável se houver regressão.

Referências: https://docs.github.com/en/actions/reference/runners/github-hosted-runners
https://docs.github.com/en/billing/concepts/product-billing/github-packages
https://render.com/docs/deploying-an-image
https://render.com/docs/free
https://github.com/spring-projects/spring-framework/issues/35118

## Release de proteção adicional — 03/12/2026
GitHub Actions [47223604934](https://github.com/ltompson/alquimista-barbearia/actions/runs/47223604934), commit `99f38bf`: build, homologação PostgreSQL descartável/TLS e publicação concluídos com sucesso. QA local: 81 cenários HTTP, inclusive três limites de requisições públicas e continuidade de consultas/admin; TLS verify-full e rejeição de hostname incorreto. Inicialização local 3 s e memória inicial 75,75 MiB de 512 MiB. Imagem publicada acessível sem autenticação prévia, fixada pelo digest `sha256:dbdc7167677cd72e71bca6c14bbcc499090c088140c6b4f0c39a8b86a52e973a`. Trivy 0.76.2, com base de vulnerabilidades local já disponível: 98 pacotes do sistema operacional, zero achados na imagem publicada. O scan não é uma garantia de ausência de vulnerabilidades, nem análise completa das bibliotecas Java. Não requer migration; digest anterior preservado no histórico Git para rollback. Validar separadamente a implantação no Render, sem reservas fictícias em produção.


## Release grade de 45 minutos — 28/12/2026

GitHub Actions [52405672726](https://github.com/ltompson/alquimista-barbearia/actions/runs/52405672726), commit `eba5507ba0aaa8b6efedd008723a07218be00814`: build GraalVM, QA HTTP com PostgreSQL descartável/TLS verify-full (incluindo rejeição de hostname e consulta mensal) e Trivy aprovados. Imagem `ghcr.io/ltompson/alquimista-barbearia-native@sha256:cb858048015cf0f19ee87ec47d66478b7c2cc90c597db8c91d0818d88425ef6b`. Quality checks [52405672713](https://github.com/ltompson/alquimista-barbearia/actions/runs/52405672713): 202 testes JVM (1 ignorado, 0 falhas), 91 testes Angular, build, QA browser e auditoria aprovados. Backup Neon preventivo `backup-pre-grade45-20261228` sem compute. Nenhuma mudança de schema. Digest anterior preservado no histórico para rollback. A implantação e a confirmação de disponibilidade real são etapas separadas.

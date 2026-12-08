# Notificações de agenda (Web Push)

O painel pode ser instalado como aplicativo web e receber avisos mesmo fechado. O envio não exige polling, serviço pago adicional, servidor permanentemente ligado nem API do WhatsApp. Inscrições atualizadas recebem detalhes da reserva criptografados conforme RFC 8291, sem telefone; o nome do cliente é opcional e desativado por padrão. Inscrições antigas recebem aviso genérico até salvar novamente. O aviso abre a área administrativa protegida por login. Cada conta recebe eventos somente do barbeiro vinculado a ela, independentemente do perfil. Um ADMIN sem vínculo (manutenção, por exemplo) não recebe eventos de agenda, mas pode testar seu próprio dispositivo. O acesso administrativo global à agenda é preservado. As preferências de novos agendamentos, cancelamentos e reagendamentos são individuais por dispositivo.

## Lembretes de retorno (versão candidata)

O formulário permite informar uma frequência opcional de 15, 20 ou 30 dias. O lembrete é recorrente nesse intervalo enquanto não houver nova reserva válida com o mesmo barbeiro: primeiro a partir da data agendada, depois a partir da data local do último aviso aceito pelo provedor, sem rajadas de avisos atrasados. É destinado ao barbeiro responsável, com a mesma política de privacidade do dispositivo. A frequência é preservada no reagendamento; reservas canceladas e clientes com reserva posterior não cancelada com o mesmo barbeiro são excluídos. Os lembretes são avaliados na atividade normal da API e podem atrasar durante suspensão. A migration V10 é aditiva e não preenche reservas legadas. Consulte [homologação e publicação](LEMBRETES_RETORNO.md).

## Preparação e ativação

1. Homologue uma nova imagem GraalVM a partir desta branch. O Dockerfile de produção continua fixado ao digest previamente homologado; não o altere antes dos testes nativos.
2. Revise e aplique as migrations [V6](migrations-proposta/V6__notificacoes_push.sql) e [V7](migrations-proposta/V7__push_conteudo.sql) em um banco de homologação e, com backup e autorização, no banco de produção. A aplicação não executa migrations automaticamente.
3. Gere um único par VAPID P-256, mantenha a chave privada em variável secreta do Render. Não publique as chaves privadas no Git. Execute localmente com Node.js:
```js
const { generateKeyPairSync } = require('node:crypto');
const { publicKey, privateKey } = generateKeyPairSync('ec', { namedCurve: 'prime256v1' });
const jwk = publicKey.export({ format: 'jwk' });
console.log('PUSH_PUBLIC_KEY=' + Buffer.concat([Buffer.from([4]), Buffer.from(jwk.x, 'base64url'), Buffer.from(jwk.y, 'base64url')]).toString('base64url'));
console.log('PUSH_PRIVATE_KEY=' + privateKey.export({type:'pkcs8',format:'der'}).toString('base64url'));
```
A chave pública é a chave EC não comprimida de 65 bytes; a privada é PKCS#8 DER em base64url. Use o mesmo par entre deploys. Rotação exige reinscrição dos dispositivos. Sem as variáveis, o envio fica desabilitado e os demais fluxos continuam funcionando.
4. Após homologar e publicar backend e frontend compatíveis, abra o painel em HTTPS. No iOS 16.4+, adicione-o à tela de início pelo navegador, abra o ícone instalado e entre no painel. No Android, instale pelo navegador se desejar. Em Notificações, escolha preferências, nomeie o dispositivo e conceda permissão. Envie um teste. Até três dispositivos por conta.
5. O status ACEITO_PELO_PROVEDOR significa aceitação HTTP, não confirmação de exibição. Valide no aparelho real, inclusive com painel fechado, bloqueio de tela e retomada natural da API. Revogue dispositivos não utilizados. Sair do login não revoga a inscrição; não cadastre aparelhos compartilhados.

## Segurança e operação
- API autenticada, destinatários filtrados pelo vínculo e estado atual da conta. Cadastro aceita endpoints HTTPS de provedores conhecidos, sem redirecionar. Chaves e endpoints não são exibidos em logs nem em respostas públicas.
- Avisos após retorno da transação confirmada, com fila limitada em memória, uma tentativa adicional em erros 5xx explícitos, remoção de inscrições expiradas (404/410). A reserva não depende do envio. Não há fila durável: reinício, saturação ou suspensão podem causar perda do aviso. Falhas são sinalizadas no último status do dispositivo; reenvio manual pelo teste. Não usar como única fonte de verdade da agenda.
- Service worker não intercepta rede nem guarda dados da agenda; nenhuma consulta periódica. A inscrição pode expirar e o navegador pode limitar entregas. O plano gratuito continua sujeito às quotas existentes.
- Testes locais de assinatura VAPID/allowlist e build/testes Angular/JVM não substituem a validação nativa e entrega real Android/iOS. Não ativar em produção antes desta homologação.

Referências: [RFC 8291](https://www.rfc-editor.org/rfc/rfc8291.html), [RFC 8292](https://www.rfc-editor.org/rfc/rfc8292.html), [Push API](https://developer.mozilla.org/en-US/docs/Web/API/Push_API), [WebKit/iOS](https://webkit.org/blog/13878/web-push-for-web-apps-on-ios-and-ipados/).

## Atualização para avisos detalhados

Antes de implantar o novo backend, aplique a [migration V7](migrations-proposta/V7__push_conteudo.sql), após backup e homologação. Mantenha o par VAPID atual. Publique o backend e o frontend compatíveis. No aparelho, abra Notificações, escolha as preferências e toque em **Ativar / salvar neste dispositivo** novamente. O teste usa dados fictícios. O sistema operacional pode truncar ou ocultar o conteúdo conforme a configuração da tela bloqueada. Não habilite nome em dispositivo compartilhado. No reagendamento entre profissionais, somente o profissional de destino recebe o aviso. A mensagem não repete o nome do barbeiro; mantém serviço, data, intervalo e duração, além do nome do cliente se autorizado. O PWA tem escopo /admin/: o agendamento público não possui manifesto. O Android pode mostrar sua própria tela de abertura antes da animação web no aplicativo instalado; não é possível suprimi-la de modo confiável por CSS ou JavaScript.

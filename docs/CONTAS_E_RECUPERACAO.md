# Contas administrativas e recuperação

## Uso no painel

- **Minha conta → Alterar senha:** informe a senha atual, a nova senha e sua confirmação. A nova senha deve ter pelo menos 12 caracteres e no máximo 72 bytes UTF-8. Entre novamente após a troca.
- **Minha conta → Código de recuperação:** confirme a senha atual, gere e guarde o código em um gerenciador de senhas ou local seguro. O código é exibido somente na geração; o servidor armazena apenas seu hash. Um novo código ou uma troca de senha invalida o anterior.
- **Esqueci minha senha:** informe o usuário, o código previamente guardado e a nova senha. O código é consumido em uma transação e não pode ser reutilizado. Gere um novo depois de entrar.
- **Minha conta → Novo administrador:** disponível exclusivamente para ADMIN, exige confirmação da senha atual do administrador que autoriza a criação. O novo administrador tem usuário e senha próprios, sem associação obrigatória a barbeiro. A pessoa titular deve escolher a senha privadamente, sem compartilhá-la pelo chat ou repositório.

Não há senha padrão, código mestre ou recuperação por conhecimento do nome de usuário. Se o código for perdido, contate o responsável autorizado pela manutenção para verificar a identidade e realizar recuperação controlada. A manutenção de contas ADMIN por edição, pausa ou remoção na tela de funcionários é bloqueada, inclusive na API. A revogação administrativa dessas contas exige operação de manutenção autorizada.

## Publicação

1. Homologue o build JVM, a imagem nativa e a migração em banco descartável. Não use contas reais nos testes.
2. Faça backup do banco de produção e, com autorização, aplique [V8](migrations-proposta/V8__recuperacao_conta.sql). É uma alteração aditiva: as contas anteriores permanecem válidas e inicialmente não têm código de recuperação.
3. Publique o backend compatível com V8 (imagem nativa aprovada), confirme healthcheck e autenticação, e depois publique o frontend compatível. Os tokens emitidos antes desta versão não têm o vínculo de credencial necessário; a equipe deve sair e entrar novamente.
4. Com um ADMIN existente, crie a conta de manutenção em Minha conta e confirme o acesso separadamente, sem modificar a conta do barbeiro. Cada titular deve gerar e guardar seu próprio código.
5. Valide recuperação, troca de senha e autorização com conta de homologação; não redefina senhas reais para testes. Não publique hashes, códigos de recuperação, tokens ou senhas.

A migração não é executada automaticamente em produção. Caso seja necessário voltar à versão anterior do aplicativo, a coluna adicional é compatível com o schema antigo e deve ser preservada. Não remova a coluna como parte de um rollback de código: isso destruiria códigos de recuperação já gerados.

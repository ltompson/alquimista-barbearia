# Catálogo e agenda por barbeiro

## Permissões
- ADMIN sem barbeiro vinculado: gestão global de agenda, bloqueios, liberações e catálogo (conta de manutenção). Ao cadastrar serviço, escolhe o barbeiro responsável; o proprietário do serviço não é alterado durante edição.
- ADMIN vinculado e FUNCIONARIO: agenda, bloqueios (inclusive prévia, histórico e acompanhamento dos afetados), liberações e catálogo exclusivos do seu barbeiro vinculado. O ADMIN vinculado mantém a gestão de profissionais e contas. A API valida o vínculo autenticado e não confia no seletor enviado pela interface. Tokens emitidos antes de uma alteração de vínculo deixam de ser aceitos; realizar novo login.
- Cadastro global de clientes (`/api/clientes`): somente ADMIN sem vínculo, para manutenção. ADMIN vinculado e FUNCIONARIO recebem os dados necessários exclusivamente nas reservas permitidas.
- Retirada de serviço próprio: desativação lógica, sem apagar o registro nem reservas vinculadas; permite reativação.
- Push: apenas contas ativas vinculadas ao barbeiro ativo da reserva, conforme preferências por dispositivo. Conta global sem vínculo não recebe eventos de agenda. Em mudança de profissional, apenas o destino recebe.

## Migração V9 (proposta)
A migração acrescenta `servicos.barbeiro_id` (FK e índice) sem alterar reservas, serviços existentes ou contas. Execute e homologue em banco descartável antes de aplicar em produção.

O catálogo legado deve ser atribuído ao profissional responsável, com autorização explícita do estabelecimento e conferência do estado atual. Não atribuir IDs por suposição; preservar serviços e reservas existentes. Para a conta ADMIN do profissional original, estabelecer vínculo com o cadastro do barbeiro responsável, sem mudar o papel, senha ou dispositivos. A conta de manutenção permanece sem vínculo. Não utilizar a conta de teste como destino de serviços reais.

A nova interface, a API e o banco precisam ser publicados de forma coordenada. Antes de disponibilizar a versão, confirmar que não há serviços legados sem vínculo (a implementação mantém compatibilidade transitória com registros legados nulos) e que a conta do profissional original está vinculada corretamente. Não executar reservas de QA em produção. A alteração não requer infraestrutura paga.

## Experiência pública
Com vários profissionais, o cliente escolhe primeiro o barbeiro e vê somente o respectivo catálogo. Com apenas um, o fluxo anterior permanece. A troca de profissional limpa serviço incompatível, data e horário; o backend revalida a oferta no momento da reserva e do reagendamento.

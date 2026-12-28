# Cartão fidelidade digital — Alquimista Barbearia

## Regra e operação
- A reserva permanece AGENDADO/CANCELADO; o comparecimento é um campo independente.
- Agendamentos antigos e novos começam PENDENTE: a data passada não conta como realização.
- Após o fim do horário reservado, o profissional autorizado registra REALIZADO ou NAO_REALIZADO. Uma decisão repetida é idempotente, e decisões conflitantes são recusadas.
- Cada atendimento realizado e pago gera um carimbo, independentemente de quantos serviços compõem o atendimento. Após dez, o profissional pode registrar o 11º corte realizado como resgate, consumindo dez carimbos sem gerar outro. Não há desconto financeiro automático.
- A correção é disponível apenas a ADMIN no seu escopo, com motivo obrigatório (10–500 caracteres), confirmação da versão do registro, e auditoria transacional com autor, data e valores anteriores e novos. O saldo não pode ficar negativo após resgates. Não utilizar edição direta na produção.
- A confirmação em lote usa apenas reservas pendentes já encerradas da data selecionada, com exclusão manual e confirmação explícita. Cada registro passa individualmente pelas validações do backend. Resgates continuam individuais; falhas ficam selecionadas para revisão.
- Nenhum registro já marcado deve ser cancelado ou reagendado. A regra de lembretes de retorno existente é independente do cartão.

## Privacidade
- O cartão não pode ser consultado somente pelo telefone informado no agendamento.
- O profissional com acesso à reserva mostra o cartão individual em Fidelização e, com autorização do cliente, prepara a mensagem. Ela contém um link privado com token aleatório de 256 bits, enviado no fragmento da URL, nunca no parâmetro da requisição.
- Somente o hash SHA-256 e a validade (90 dias) são persistidos; um novo compartilhamento invalida o anterior.
- O cliente abre o link no próprio dispositivo; o token fica somente na sessão do navegador. Uma nova reserva consulta o cartão se houver token válido e o telefone corresponder. Sem token, a confirmação mostra o cartão protegido e orienta a solicitar o link.
- A consulta pública é POST com token no corpo, limitada e sem cache. O cartão não expõe IDs, telefone nem nome do cliente.
- O botão prepara texto e PNG local. Nos navegadores compatíveis, copia a imagem e abre a conversa direta; o barbeiro cola o PNG e confirma o envio. Compartilhamento nativo e download permanecem como alternativas. Não contrata API paga nem envia mensagens sozinho.

## Publicação (não executar antes da homologação)
1. Validar CI Java/Angular e QA nativa; testar comparecimento realizado, ausência, escopo, resgate, concorrência, telefone diferente e modo mobile.
2. Confirmar o serviço/branch de produção e realizar backup verificável do PostgreSQL Neon. Não alterar registros reais no ambiente de teste.
3. Aplicar exclusivamente a migração aditiva V11 em ambiente isolado. Conferir contagens antes/depois, que todos os registros legados continuam pendentes e que a versão anterior continua funcionando.
4. Somente após aprovação do rollout, aplicar V11 em produção sob janela controlada, publicar backend e frontend de forma coordenada. O projeto desabilita Flyway no runtime e Hibernate valida o schema.
5. Validar saúde e agendamento sem criar reservas fictícias, e acompanhar o primeiro uso autorizado pelo barbeiro. Para rollback de aplicação, manter colunas aditivas e não apagar o histórico.

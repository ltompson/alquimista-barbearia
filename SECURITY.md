# Segurança e privacidade

## Comunicação de problemas

Não publique informações de clientes, tokens, senhas, chaves de recuperação, endpoints de inscrição Web Push ou strings de conexão em issues. Descreva problemas de forma não destrutiva, com registros fictícios e passos de reprodução em ambiente descartável. Se a divulgação privada de vulnerabilidades estiver disponível no GitHub, utilize esse canal; caso contrário, combine um canal privado com o responsável antes de enviar detalhes sensíveis.

## Controles e limites

- Autenticação JWT e BCrypt; verificação da conta ativa e vínculo em cada requisição protegida.
- Separação das agendas e catálogos por profissional. Cadastro global de clientes acessível somente à manutenção.
- Respostas públicas minimizadas; HTTPS, TLS verify-full no banco e limites de requisições.
- Inscrições Web Push restritas à conta e profissional; chaves privadas exclusivamente no ambiente.
- Os relatórios de cobertura e auditorias ajudam a encontrar falhas, mas não são certificação de segurança.

A SPA usa JWT no localStorage; código JavaScript malicioso na mesma origem poderia acessá-lo. O risco requer prevenção de XSS, dependências atualizadas e uma futura avaliação de sessão com cookie HttpOnly, Secure e proteção CSRF (frontend/API em origens distintas). Essa troca não deve ser feita sem validar login, logout, expiração, recuperação e PWA.

## Dados pessoais

O formulário público solicita nome e telefone para a reserva e eventual contato. O comprovante local não armazena nome/telefone. O operador deve limitar acesso, definir período de retenção proporcional à finalidade, procedimentos de correção e exclusão, e proteger backups e notificações. Não há uma política de retenção automática validada nesta versão; não afirmar conformidade legal integral apenas por existirem controles técnicos.

Os ambientes de teste e portfólio utilizam dados fictícios. Nunca importe backups comerciais no demo nem exponha senhas de produção para recrutadores.

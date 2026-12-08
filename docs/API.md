# API REST — referência

O contrato [OpenAPI 3.0.3](openapi.json) descreve as operações de saúde, catálogo, agendamentos, autenticação, equipe, disponibilidade, manutenção e Web Push. Ele foi escrito a partir dos controllers e DTOs do repositório, sem expor tokens, senhas reais, chaves ou URLs privadas.

Importe o arquivo no Swagger Editor ou em outra ferramenta compatível com OpenAPI. O servidor padrão é a [demonstração local](DEMO_LOCAL.md). A documentação é estática: mantenha-a sincronizada quando um contrato mudar. A API comercial não ganha um endpoint Swagger público.

Os endpoints públicos não requerem JWT. Para operações autenticadas, use o token de uma conta fictícia do demo em `Authorization: Bearer <token>`. O servidor confere conta ativa, papel, vínculo com profissional e credencial atual. O cadastro global de clientes fica restrito à manutenção. As respostas de reserva pública não incluem nome, telefone ou identificadores administrativos.

| Código | Situação geral |
| --- | --- |
| 200 / 201 / 202 / 204 | Sucesso (conforme operação) |
| 400 | Dados inválidos |
| 401 / 403 | Autenticação ou autorização recusada |
| 404 | Recurso não encontrado |
| 409 | Conflito de negócio |
| 429 | Limite de requisições |
| 503 | Indisponibilidade transitória |

Horários são locais à barbearia. A consulta de disponibilidade não garante reserva; a API revalida no momento da gravação. Não faça chamadas de escrita contra o ambiente comercial para demonstrar o sistema.

Na versão candidata de lembretes, `POST /api/agendamentos` aceita `frequenciaRetornoDias` opcional: `15`, `20`, `30` ou `null` (também pode ser omitido). Outros valores inteiros são rejeitados com HTTP 400. O reagendamento preserva a frequência original; o campo não é necessário na requisição de reagendamento. Consulte [lembretes de retorno](LEMBRETES_RETORNO.md) para as condições de entrega e publicação.

A validação estrutural do contrato não substitui testes HTTP de comportamento. O lint sinaliza sobreposições textuais em rotas com segmentos parametrizados (`/barbeiro/{barbeiroId}` e `/{id}/cancelar`, por exemplo); os verbos e tipos de identificadores distinguem as operações implementadas.

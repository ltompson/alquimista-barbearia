-- Somente banco descartável da rede interna de QA, após a regressão anterior.
INSERT INTO barbeiros(nome,telefone) VALUES ('QA Retorno A','11900000901'),('QA Retorno B','11900000902');
INSERT INTO admins(nome,usuario,senha,role,barbeiro_id)
SELECT nome, 'qa-retorno-' || CASE WHEN nome='QA Retorno A' THEN 'a' ELSE 'b' END,
       crypt('qa-fixture-pass',gen_salt('bf',10)), 'FUNCIONARIO',id
FROM barbeiros WHERE nome IN ('QA Retorno A','QA Retorno B');
INSERT INTO servicos(nome,preco,duracao_minutos,barbeiro_id)
SELECT 'Corte QA retorno',40,45,id FROM barbeiros WHERE nome IN ('QA Retorno A','QA Retorno B');
INSERT INTO clientes(nome,telefone) VALUES
 ('Cliente Retorno A','11900000911'),('Cliente Retorno B','11900000912'),
 ('Cliente Retorno Cancelado','11900000913'),('Cliente Retorno Futuro','11900000914'),
 ('Cliente Retorno Legado','11900000915'),('Cliente Retorno Ja Marcado','11900000916');
INSERT INTO agendamentos(cliente_id,barbeiro_id,servico_id,data_hora,status,duracao_minutos,frequencia_retorno_dias)
SELECT c.id,b.id,s.id, current_date + v.dia + time '09:00' + v.minuto * interval '1 minute', v.status,45,v.frequencia
FROM (VALUES
 ('Cliente Retorno A','QA Retorno A',-40,0,'AGENDADO',15),
 ('Cliente Retorno B','QA Retorno B',-40,0,'AGENDADO',30),
 ('Cliente Retorno Cancelado','QA Retorno A',-39,0,'CANCELADO',20),
 ('Cliente Retorno Futuro','QA Retorno A',-1,0,'AGENDADO',30),
 ('Cliente Retorno Legado','QA Retorno A',-38,0,'AGENDADO',NULL),
 ('Cliente Retorno Ja Marcado','QA Retorno A',-37,0,'AGENDADO',15),
 ('Cliente Retorno Ja Marcado','QA Retorno A',5,0,'AGENDADO',NULL)
) v(cliente,barbeiro,dia,minuto,status,frequencia)
JOIN clientes c ON c.nome=v.cliente JOIN barbeiros b ON b.nome=v.barbeiro
JOIN servicos s ON s.barbeiro_id=b.id AND s.nome='Corte QA retorno';

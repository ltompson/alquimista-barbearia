-- Exclusivamente para a instância local descartável, jamais executar em produção.
CREATE EXTENSION IF NOT EXISTS pgcrypto;
INSERT INTO barbeiros(nome,telefone) VALUES
 ('Profissional A','11900000001'),('Profissional B','11900000002');
INSERT INTO servicos(nome,preco,duracao_minutos,ativo,barbeiro_id) VALUES
 ('Corte demonstrativo',35,45,true,1),('Barba demonstrativa',25,30,true,1),
 ('Corte demonstrativo',40,40,true,2),('Acabamento demonstrativo',15,15,true,2);
INSERT INTO admins(nome,usuario,senha,role,barbeiro_id) VALUES
 ('Admin demonstração','demo-admin',crypt('demo-local-only',gen_salt('bf',10)),'ADMIN',1),
 ('Funcionário demonstração','demo-staff',crypt('demo-local-only',gen_salt('bf',10)),'FUNCIONARIO',2),
 ('Manutenção demonstração','demo-manutencao',crypt('demo-local-only',gen_salt('bf',10)),'ADMIN',NULL);
INSERT INTO clientes(nome,telefone) VALUES ('Cliente fictício A','11900000003'),('Cliente fictício B','11900000004');
-- Reservas fictícias em uma próxima data de funcionamento (segunda-feira).
INSERT INTO agendamentos(cliente_id,barbeiro_id,servico_id,data_hora,status,duracao_minutos)
SELECT 1,1,1,(current_date + (8 - extract(isodow from current_date)::int)) + time '10:00','AGENDADO',45
UNION ALL
SELECT 2,2,3,(current_date + (8 - extract(isodow from current_date)::int)) + time '10:00','AGENDADO',40;

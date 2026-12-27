-- Exclusivamente banco descartável da QA nativa.
INSERT INTO clientes(nome,telefone) VALUES ('Cliente QA Cartao','11900000881');
INSERT INTO agendamentos(cliente_id,barbeiro_id,servico_id,data_hora,status,duracao_minutos)
SELECT c.id,1,1,current_date - n + time '09:00','AGENDADO',45
FROM clientes c CROSS JOIN generate_series(1,11) n WHERE c.nome='Cliente QA Cartao';

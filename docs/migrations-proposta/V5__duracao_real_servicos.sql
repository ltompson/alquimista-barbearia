-- Atualização comercial solicitada em 03/12/2026.
-- Executar somente após backup e homologação da nova API.
-- Não modifica reservas existentes, IDs, preços, status ou nomes.
BEGIN;
LOCK TABLE servicos IN SHARE ROW EXCLUSIVE MODE;
CREATE TEMP TABLE catalogo_duracao_novo (nome text PRIMARY KEY, preco numeric(8,2), minutos integer) ON COMMIT DROP;
INSERT INTO catalogo_duracao_novo VALUES
    ('Corte social ou degradê', 35, 45),
    ('Barba completa', 35, 30),
    ('Sombrancelha', 10, 15),
    ('Corte+barba(máquina)', 55, 50),
    ('Corte+barba(completa)', 60, 50),
    ('Corte+barba+sombrancelha', 65, 55),
    ('Botox (a partir)', 80, 80),
    ('Selagem (a partir de)', 90, 90),
    ('Platinado', 90, 120),
    ('Luzes', 70, 120),
    ('Hidratação', 20, 20),
    ('Limpeza facial com máscara Black', 20, 25),
    ('Penteado', 30, 30),
    ('Manutenção da barba', 25, 25);
DO $$
BEGIN
    IF EXISTS (
        SELECT 1
        FROM catalogo_duracao_novo c
        LEFT JOIN servicos s ON s.nome = c.nome AND s.preco = c.preco
        GROUP BY c.nome
        HAVING count(s.id) <> 1
    ) THEN
        RAISE EXCEPTION 'Catálogo divergente: revisar nomes, preços e duplicatas antes de atualizar.';
    END IF;
    IF EXISTS (SELECT 1 FROM catalogo_duracao_novo c JOIN servicos s ON s.nome = c.nome GROUP BY c.nome HAVING count(*) <> 1) THEN
        RAISE EXCEPTION 'Nome de serviço duplicado: atualização abortada.';
    END IF;
END $$;
UPDATE servicos s
SET duracao_minutos = c.minutos
FROM catalogo_duracao_novo c
WHERE s.nome = c.nome AND s.preco = c.preco
  AND s.duracao_minutos IS DISTINCT FROM c.minutos;
COMMIT;

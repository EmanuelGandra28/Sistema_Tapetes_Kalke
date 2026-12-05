-- Número sequencial da compra (como o número da venda), para a loja identificar cada compra.
-- As compras que já existem recebem números pela ordem em que foram criadas.
CREATE SEQUENCE IF NOT EXISTS compra_numero_seq;
ALTER TABLE compra ADD COLUMN numero_compra BIGINT;
UPDATE compra c SET numero_compra = n.ordem
  FROM (SELECT id, row_number() OVER (ORDER BY created_at, id) AS ordem FROM compra) n
 WHERE c.id = n.id;
SELECT setval('compra_numero_seq', COALESCE((SELECT MAX(numero_compra) FROM compra), 0) + 1, false);
ALTER TABLE compra ALTER COLUMN numero_compra SET DEFAULT nextval('compra_numero_seq');
ALTER TABLE compra ALTER COLUMN numero_compra SET NOT NULL;
ALTER TABLE compra ADD CONSTRAINT uq_compra_numero UNIQUE (numero_compra);

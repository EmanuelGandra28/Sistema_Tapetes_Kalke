-- Tapete sob medida: preço por m² no produto (opcional) e medidas no item da venda.
-- Item sob medida não baixa estoque comercial: a venda abre uma ordem de produção de encomenda ligada a ela.
ALTER TABLE produto ADD COLUMN preco_m2 NUMERIC(15,2) CHECK (preco_m2 IS NULL OR preco_m2 > 0);

ALTER TABLE venda_item ADD COLUMN sob_medida BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE venda_item ADD COLUMN largura_m NUMERIC(6,2) CHECK (largura_m IS NULL OR largura_m > 0);
ALTER TABLE venda_item ADD COLUMN comprimento_m NUMERIC(6,2) CHECK (comprimento_m IS NULL OR comprimento_m > 0);
ALTER TABLE venda_item ADD COLUMN area_m2 NUMERIC(12,4) CHECK (area_m2 IS NULL OR area_m2 > 0);
ALTER TABLE venda_item ADD COLUMN preco_m2 NUMERIC(15,2) CHECK (preco_m2 IS NULL OR preco_m2 > 0);
ALTER TABLE venda_item ADD CONSTRAINT ck_venda_item_sob_medida CHECK (
  NOT sob_medida OR (largura_m IS NOT NULL AND comprimento_m IS NOT NULL AND area_m2 IS NOT NULL AND preco_m2 IS NOT NULL));

-- Ordem de produção criada pela venda (origem VENDA), ligada à venda e ao item.
ALTER TABLE ordem_producao ADD COLUMN id_venda VARCHAR(38);
ALTER TABLE ordem_producao ADD COLUMN id_venda_item VARCHAR(38);
ALTER TABLE ordem_producao ADD CONSTRAINT fk_ordem_X_venda FOREIGN KEY (id_venda) REFERENCES venda(id);
ALTER TABLE ordem_producao ADD CONSTRAINT fk_ordem_X_venda_item FOREIGN KEY (id_venda_item) REFERENCES venda_item(id);
CREATE INDEX IF NOT EXISTS idx_ordem_venda ON ordem_producao(id_venda);

-- A regra de origem (criada na V12 sem nome fixo) passa a aceitar VENDA.
DO $$
DECLARE c record;
BEGIN
  FOR c IN SELECT conname FROM pg_constraint
           WHERE conrelid = 'ordem_producao'::regclass AND contype = 'c' AND pg_get_constraintdef(oid) LIKE '%origem%'
  LOOP
    EXECUTE format('ALTER TABLE ordem_producao DROP CONSTRAINT %I', c.conname);
  END LOOP;
END $$;
ALTER TABLE ordem_producao ADD CONSTRAINT ck_ordem_origem CHECK (origem IN ('MANUAL','AUTOMATICA','VENDA'));

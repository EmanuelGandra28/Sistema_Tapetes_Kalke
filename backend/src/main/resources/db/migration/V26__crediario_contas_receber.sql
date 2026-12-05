-- Crediário da própria loja: a venda é dividida em parcelas mensais e cada recebimento é registrado (inteiro ou parcial).
-- Sem juros nem multa por enquanto (o desenho de como funcionariam está no guia do sistema).
INSERT INTO utilitarios.forma_pagamento(codigo,nome) VALUES ('CREDIARIO','Crediário da loja') ON CONFLICT (codigo) DO NOTHING;

-- Limite de crédito opcional por cliente (vazio = sem limite).
ALTER TABLE cliente ADD COLUMN limite_credito NUMERIC(15,2);
ALTER TABLE cliente ADD CONSTRAINT ck_cliente_limite_credito CHECK (limite_credito IS NULL OR limite_credito >= 0);

CREATE TABLE parcela (
    id VARCHAR(38) PRIMARY KEY,
    id_venda VARCHAR(38) NOT NULL REFERENCES venda(id),
    id_cliente VARCHAR(38) NOT NULL REFERENCES cliente(id),
    numero INTEGER NOT NULL,
    total_parcelas INTEGER NOT NULL,
    valor NUMERIC(15,2) NOT NULL,
    valor_pago NUMERIC(15,2) NOT NULL DEFAULT 0,
    vencimento DATE NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ABERTA',
    pago_em DATE,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(38),
    updated_by VARCHAR(38),
    CONSTRAINT uq_parcela_venda_numero UNIQUE (id_venda, numero),
    CONSTRAINT ck_parcela_numero CHECK (numero >= 1 AND numero <= total_parcelas),
    CONSTRAINT ck_parcela_valor CHECK (valor > 0),
    CONSTRAINT ck_parcela_valor_pago CHECK (valor_pago >= 0 AND valor_pago <= valor),
    CONSTRAINT ck_parcela_status CHECK (status IN ('ABERTA','PAGA','CANCELADA'))
);
CREATE INDEX idx_parcela_status_vencimento ON parcela(status, vencimento);
CREATE INDEX idx_parcela_cliente ON parcela(id_cliente);
CREATE INDEX idx_parcela_venda ON parcela(id_venda);

-- Cada recebimento de uma parcela. Estorno não apaga: marca o recebimento como estornado, com o motivo.
CREATE TABLE parcela_pagamento (
    id VARCHAR(38) PRIMARY KEY,
    id_parcela VARCHAR(38) NOT NULL REFERENCES parcela(id),
    valor NUMERIC(15,2) NOT NULL,
    forma_recebimento VARCHAR(30) NOT NULL,
    data_pagamento DATE NOT NULL,
    observacoes VARCHAR(500),
    estornado BOOLEAN NOT NULL DEFAULT false,
    estornado_em TIMESTAMPTZ,
    estornado_por VARCHAR(38),
    motivo_estorno VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(38),
    updated_by VARCHAR(38),
    CONSTRAINT ck_parcela_pagamento_valor CHECK (valor > 0)
);
CREATE INDEX idx_parcela_pagamento_parcela ON parcela_pagamento(id_parcela);
CREATE INDEX idx_parcela_pagamento_data ON parcela_pagamento(data_pagamento);

ALTER TABLE parcela ENABLE ROW LEVEL SECURITY;
ALTER TABLE parcela_pagamento ENABLE ROW LEVEL SECURITY;

-- Tela Contas a receber: dono e gerente. Receber e estornar: dono e gerente. Vender acima do limite de crédito: só o dono.
INSERT INTO permissao_pagina(cargo_codigo,pagina,permitido)
SELECT c.codigo,'contas_receber',c.codigo IN ('DONO','GERENTE') FROM cargo c
ON CONFLICT (cargo_codigo,pagina) DO NOTHING;

INSERT INTO permissao_acao(cargo_codigo,acao,permitido)
SELECT c.codigo,a.acao,CASE WHEN a.acao='crediario_exceder_limite' THEN c.codigo='DONO' ELSE c.codigo IN ('DONO','GERENTE') END
FROM cargo c CROSS JOIN (VALUES ('contas_receber_receber'),('contas_receber_estornar'),('crediario_exceder_limite')) a(acao)
ON CONFLICT (cargo_codigo,acao) DO NOTHING;

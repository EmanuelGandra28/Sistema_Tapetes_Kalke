-- Rastreio manual de envios (Fase 1 do planejamento): a loja cadastra o envio da venda, o código de rastreio e a postagem,
-- e registra à mão cada movimentação. Não há consulta automática aos Correios. A página pública usa um token aleatório.
CREATE TABLE envio (
    id VARCHAR(38) PRIMARY KEY,
    id_venda VARCHAR(38) NOT NULL REFERENCES venda(id),
    id_cliente VARCHAR(38) NOT NULL REFERENCES cliente(id),
    destinatario VARCHAR(150) NOT NULL,
    transportadora VARCHAR(30) NOT NULL DEFAULT 'CORREIOS',
    codigo_rastreio VARCHAR(40),
    situacao VARCHAR(30) NOT NULL DEFAULT 'AGUARDANDO_POSTAGEM',
    finalizado BOOLEAN NOT NULL DEFAULT false,
    data_postagem DATE,
    data_entrega TIMESTAMPTZ,
    ultima_movimentacao_em TIMESTAMPTZ,
    valor_frete NUMERIC(15,2) NOT NULL DEFAULT 0,
    observacoes TEXT,
    token_publico VARCHAR(64) UNIQUE,
    cancelled_at TIMESTAMPTZ,
    cancelled_by VARCHAR(38),
    motivo_cancelamento TEXT,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(38),
    updated_by VARCHAR(38),
    CONSTRAINT ck_envio_transportadora CHECK (transportadora IN ('CORREIOS','OUTRA')),
    CONSTRAINT ck_envio_situacao CHECK (situacao IN ('AGUARDANDO_POSTAGEM','POSTADO','EM_TRANSITO','SAIU_PARA_ENTREGA','AGUARDANDO_RETIRADA','OCORRENCIA','EM_DEVOLUCAO','ENTREGUE','DEVOLVIDO','CANCELADO')),
    CONSTRAINT ck_envio_frete CHECK (valor_frete >= 0),
    CONSTRAINT uq_envio_codigo UNIQUE (transportadora, codigo_rastreio)
);
CREATE INDEX idx_envio_finalizado ON envio(finalizado, situacao);
CREATE INDEX idx_envio_venda ON envio(id_venda);
CREATE INDEX idx_envio_cliente ON envio(id_cliente);

CREATE TABLE envio_evento (
    id VARCHAR(38) PRIMARY KEY,
    id_envio VARCHAR(38) NOT NULL REFERENCES envio(id),
    origem VARCHAR(20) NOT NULL DEFAULT 'MANUAL',
    situacao VARCHAR(30),
    descricao VARCHAR(255) NOT NULL,
    local VARCHAR(120),
    data_evento TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    created_by VARCHAR(38),
    updated_by VARCHAR(38),
    CONSTRAINT ck_envio_evento_origem CHECK (origem IN ('MANUAL','SISTEMA'))
);
CREATE INDEX idx_envio_evento_envio ON envio_evento(id_envio, data_evento);

-- Tabelas novas precisam do RLS ligado (não ficam expostas pela API REST do Supabase).
ALTER TABLE envio ENABLE ROW LEVEL SECURITY;
ALTER TABLE envio_evento ENABLE ROW LEVEL SECURITY;

-- Tela Envios e suas ações: por padrão, dono e gerente.
INSERT INTO permissao_pagina(cargo_codigo,pagina,permitido)
SELECT c.codigo,'envios',c.codigo IN ('DONO','GERENTE') FROM cargo c
ON CONFLICT (cargo_codigo,pagina) DO NOTHING;

INSERT INTO permissao_acao(cargo_codigo,acao,permitido)
SELECT c.codigo,a.acao,c.codigo IN ('DONO','GERENTE')
FROM cargo c CROSS JOIN (VALUES ('envios_criar'),('envios_atualizar'),('envios_cancelar')) a(acao)
ON CONFLICT (cargo_codigo,acao) DO NOTHING;

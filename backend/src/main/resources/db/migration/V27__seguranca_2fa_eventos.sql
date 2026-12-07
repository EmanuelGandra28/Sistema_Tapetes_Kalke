-- Reforço de segurança (07/12/2026):
--  * verificação em duas etapas (TOTP, app autenticador) opcional por usuário, com códigos de recuperação (só o hash);
--  * registro de eventos de segurança (login bloqueado, código errado repetido, acesso novo, troca de senha/2FA);
--  * acessos conhecidos (IP + navegador) de cada usuário, para avisar quando aparece um novo;
--  * chave de idempotência no recebimento de parcela (clique duplo não lança o mesmo recebimento duas vezes);
--  * token público da foto: o catálogo do site mostra a foto com marca d'água por este token, sem expor o id da original.

-- O segredo TOTP fica cifrado (AES-GCM) com a chave da variável TOTP_ENCRYPTION_KEY; o banco nunca vê o segredo puro.
ALTER TABLE usuario ADD COLUMN totp_segredo TEXT;
ALTER TABLE usuario ADD COLUMN totp_ativo BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE usuario ADD COLUMN totp_ativado_em TIMESTAMPTZ;
-- Último intervalo de 30 s aceito: o mesmo código não serve duas vezes.
ALTER TABLE usuario ADD COLUMN totp_ultimo_passo BIGINT;

CREATE TABLE usuario_codigo_recuperacao (
  id VARCHAR(38) PRIMARY KEY,
  id_usuario VARCHAR(38) NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  codigo_hash VARCHAR(100) NOT NULL,
  usado_em TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_codigo_recuperacao_usuario ON usuario_codigo_recuperacao(id_usuario);

CREATE TABLE usuario_acesso_conhecido (
  id VARCHAR(38) PRIMARY KEY,
  id_usuario VARCHAR(38) NOT NULL REFERENCES usuario(id) ON DELETE CASCADE,
  ip VARCHAR(64) NOT NULL,
  navegador_hash VARCHAR(64) NOT NULL,
  navegador VARCHAR(120),
  primeiro_acesso TIMESTAMPTZ NOT NULL DEFAULT now(),
  ultimo_acesso TIMESTAMPTZ NOT NULL DEFAULT now(),
  CONSTRAINT uq_acesso_conhecido UNIQUE (id_usuario, ip, navegador_hash)
);

-- id_usuario sem chave estrangeira: o evento continua no histórico mesmo se o usuário for excluído.
CREATE TABLE evento_seguranca (
  id VARCHAR(38) PRIMARY KEY,
  tipo VARCHAR(40) NOT NULL,
  id_usuario VARCHAR(38),
  email VARCHAR(180),
  ip VARCHAR(64),
  navegador VARCHAR(120),
  detalhe VARCHAR(300),
  criado_em TIMESTAMPTZ NOT NULL DEFAULT now(),
  visto_em TIMESTAMPTZ,
  visto_por VARCHAR(38)
);
CREATE INDEX idx_evento_seguranca_criado ON evento_seguranca(criado_em DESC);
CREATE INDEX idx_evento_seguranca_pendente ON evento_seguranca(criado_em DESC) WHERE visto_em IS NULL;

ALTER TABLE parcela_pagamento ADD COLUMN idempotency_key VARCHAR(80);
CREATE UNIQUE INDEX uq_parcela_pagamento_idempotency ON parcela_pagamento(idempotency_key) WHERE idempotency_key IS NOT NULL;

ALTER TABLE produto_imagem ADD COLUMN token_publico VARCHAR(38) NOT NULL DEFAULT gen_random_uuid()::text;
CREATE UNIQUE INDEX uq_produto_imagem_token_publico ON produto_imagem(token_publico);

-- Tabelas novas precisam do RLS ligado, senão ficam expostas pela API REST do Supabase.
ALTER TABLE usuario_codigo_recuperacao ENABLE ROW LEVEL SECURITY;
ALTER TABLE usuario_acesso_conhecido ENABLE ROW LEVEL SECURITY;
ALTER TABLE evento_seguranca ENABLE ROW LEVEL SECURITY;

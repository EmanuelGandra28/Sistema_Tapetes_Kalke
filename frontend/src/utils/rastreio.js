// Regras do rastreio manual usadas nas telas (as mesmas do servidor, que continua sendo quem decide).

export const SITUACOES = {
  AGUARDANDO_POSTAGEM: { rotulo: 'Aguardando postagem', badge: 'atencao' },
  POSTADO: { rotulo: 'Postado', badge: 'baixo' },
  EM_TRANSITO: { rotulo: 'Em trânsito', badge: 'baixo' },
  SAIU_PARA_ENTREGA: { rotulo: 'Saiu para entrega', badge: 'baixo' },
  AGUARDANDO_RETIRADA: { rotulo: 'Aguardando retirada', badge: 'atencao' },
  OCORRENCIA: { rotulo: 'Ocorrência', badge: 'esgotado' },
  EM_DEVOLUCAO: { rotulo: 'Em devolução', badge: 'esgotado' },
  ENTREGUE: { rotulo: 'Entregue', badge: '' },
  DEVOLVIDO: { rotulo: 'Devolvido', badge: 'inativo' },
  CANCELADO: { rotulo: 'Cancelado', badge: 'inativo' }
};

// Situações que a loja pode escolher ao registrar uma movimentação (cancelar tem botão próprio).
export const SITUACOES_MOVIMENTACAO = ['POSTADO', 'EM_TRANSITO', 'SAIU_PARA_ENTREGA', 'AGUARDANDO_RETIRADA', 'OCORRENCIA', 'EM_DEVOLUCAO', 'ENTREGUE', 'DEVOLVIDO'];

export const rotuloSituacao = (s) => SITUACOES[s]?.rotulo ?? s;

export const normalizarCodigo = (codigo) => String(codigo ?? '').replace(/[^A-Za-z0-9-]/g, '').toUpperCase();

const PESOS = [8, 6, 4, 2, 3, 5, 9, 7];

// Código S10 dos Correios (ex.: AA123456785BR) com o dígito verificador conferido.
export function codigoCorreiosValido(codigo) {
  const c = normalizarCodigo(codigo);
  if (!/^[A-Z]{2}[0-9]{9}[A-Z]{2}$/.test(c)) return false;
  const soma = PESOS.reduce((s, peso, i) => s + Number(c[2 + i]) * peso, 0);
  let dv = 11 - (soma % 11);
  if (dv === 10) dv = 0;
  else if (dv === 11) dv = 5;
  return Number(c[10]) === dv;
}

// Mensagem de erro do código (null = ok). Código vazio é permitido: entra depois da postagem.
export function erroCodigo(transportadora, codigo) {
  const c = normalizarCodigo(codigo);
  if (!c) return null;
  if (transportadora === 'CORREIOS') return codigoCorreiosValido(c) ? null : 'Código dos Correios inválido: ele tem 13 caracteres, como AA123456785BR. Confira as letras e os números.';
  return /^[A-Z0-9-]{4,40}$/.test(c) ? null : 'Use de 4 a 40 letras, números ou hífen.';
}

// Página pública do rastreio, no mesmo endereço do sistema (ex.: https://.../Sistema_Tapetes_Kalke/rastreio/<token>).
export function linkPublico(token, origem, base = import.meta.env.BASE_URL) {
  if (!token) return null;
  origem ??= window.location.origin;
  const raiz = base.endsWith('/') ? base : `${base}/`;
  return `${origem}${raiz}rastreio/${token}`;
}

// "há 3 dias", "hoje" — para saber há quanto tempo o envio não se mexe.
export function diasParado(dataHora, agora = new Date()) {
  if (!dataHora) return null;
  const dias = Math.floor((agora - new Date(dataHora)) / 86400000);
  return dias <= 0 ? 'hoje' : dias === 1 ? 'há 1 dia' : `há ${dias} dias`;
}

export const dataHora = (valor) => valor ? new Intl.DateTimeFormat('pt-BR', { timeZone: 'America/Sao_Paulo', dateStyle: 'short', timeStyle: 'short' }).format(new Date(valor)) : '—';

// Valor inicial do campo datetime-local: agora, no fuso da loja.
export function agoraLocal(agora = new Date()) {
  const p = Object.fromEntries(new Intl.DateTimeFormat('en-CA', { timeZone: 'America/Sao_Paulo', year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit', hourCycle: 'h23' })
    .formatToParts(agora).map((x) => [x.type, x.value]));
  return `${p.year}-${p.month}-${p.day}T${p.hour}:${p.minute}`;
}

// O campo datetime-local vem sem fuso; a loja fica em Brasília (UTC-3, sem horário de verão desde 2019).
export const comFusoDaLoja = (local) => (local ? `${local}:00-03:00` : null);

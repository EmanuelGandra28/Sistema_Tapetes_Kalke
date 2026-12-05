// Crediário da loja: prévia das parcelas na tela (o servidor refaz a conta e é quem grava).
import { money } from './format';

export const MAXIMO_PARCELAS = 24;

// Divide em centavos inteiros; os centavos que sobram vão na primeira parcela (mesma regra do servidor).
export function dividirParcelas(total, n) {
  const centavos = Math.round(Number(total) * 100);
  const qtd = Math.trunc(Number(n));
  if (!(qtd >= 1) || !(centavos > 0)) return [];
  const base = Math.floor(centavos / qtd);
  const primeira = centavos - base * (qtd - 1);
  return [primeira, ...Array(qtd - 1).fill(base)].map((c) => c / 100);
}

// Soma meses a uma data yyyy-mm-dd; sem o dia no mês (ex.: 31 em fevereiro), usa o último dia (como o servidor).
export function somarMeses(data, meses) {
  const [a, m, d] = data.split('-').map(Number);
  const alvo = new Date(Date.UTC(a, m - 1 + meses, 1));
  const ultimo = new Date(Date.UTC(alvo.getUTCFullYear(), alvo.getUTCMonth() + 1, 0)).getUTCDate();
  alvo.setUTCDate(Math.min(d, ultimo));
  return alvo.toISOString().slice(0, 10);
}

export function previaParcelas(total, n, primeiroVencimento) {
  if (!primeiroVencimento) return [];
  return dividirParcelas(total, n).map((valor, i) => ({ numero: i + 1, valor, vencimento: somarMeses(primeiroVencimento, i) }));
}

// Mensagem de erro dos dados do crediário (null = ok).
export function erroCrediario(total, parcelas, primeiroVencimento, hoje) {
  const n = Number(parcelas);
  if (!Number.isInteger(n) || n < 1 || n > MAXIMO_PARCELAS) return `Escolha de 1 a ${MAXIMO_PARCELAS} parcelas.`;
  if (!primeiroVencimento) return 'Informe o primeiro vencimento.';
  if (primeiroVencimento < hoje) return 'O primeiro vencimento não pode ser antes de hoje.';
  if (primeiroVencimento > somarMeses(hoje, 12)) return 'O primeiro vencimento precisa ser em até 1 ano.';
  if (Math.round(Number(total) * 100) < n) return `O total é pequeno demais para ${n} parcelas.`;
  return null;
}

export const SITUACAO_PARCELA = {
  ABERTA: { rotulo: 'Em aberto', badge: 'atencao' },
  VENCIDA: { rotulo: 'Vencida', badge: 'esgotado' },
  PAGA: { rotulo: 'Paga', badge: '' },
  CANCELADA: { rotulo: 'Cancelada', badge: 'inativo' }
};

const dataBr = (iso) => (iso ? iso.split('-').reverse().join('/') : '');

// Campos do texto "Lembrete de parcela" (Configurações → Mensagens).
export function dadosLembrete(parcela, loja = 'Tapetes Kalke') {
  return {
    nome: String(parcela.cliente ?? '').trim().split(/ +/)[0],
    loja,
    parcela: `${parcela.numero}/${parcela.totalParcelas}`,
    valor: money(parcela.saldo),
    vencimento: dataBr(parcela.vencimento),
    numero_venda: String(parcela.numeroVenda ?? '')
  };
}

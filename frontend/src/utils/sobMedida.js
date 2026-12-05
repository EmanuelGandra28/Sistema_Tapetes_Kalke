// Tapete sob medida: prévia do preço na tela (largura × comprimento × preço por m²), com a mesma conta do servidor
// (área com 4 casas, preço arredondado em centavos). Quem decide o preço final é sempre o servidor.
export const MEDIDA_MAXIMA = 20;

const centesimos = (v) => {
  const n = Number(String(v ?? '').replace(',', '.'));
  if (!Number.isFinite(n)) return NaN;
  const c = Math.round(n * 100);
  return Math.abs(n * 100 - c) < 1e-6 ? c : NaN; // mais de 2 casas decimais
};

// Devolve a mensagem do problema, ou null quando as medidas servem.
export function validarMedidas(largura, comprimento) {
  for (const [nome, v] of [['largura', largura], ['comprimento', comprimento]]) {
    if (v === '' || v === null || v === undefined) return `Informe a ${nome} em metros.`;
    const c = centesimos(v);
    if (Number.isNaN(c)) return `A ${nome} aceita no máximo 2 casas decimais (ex.: 1,55).`;
    if (c <= 0) return `A ${nome} precisa ser maior que zero.`;
    if (c > MEDIDA_MAXIMA * 100) return `A ${nome} passa de ${MEDIDA_MAXIMA} m: confira se digitou em metros.`;
  }
  return null;
}

export function calcularSobMedida(largura, comprimento, precoM2) {
  if (validarMedidas(largura, comprimento)) return null;
  const areaDezMil = centesimos(largura) * centesimos(comprimento); // m² × 10.000 (exato)
  const precoCentavos = Math.round(Number(precoM2) * 100);
  const preco = Math.round((areaDezMil * precoCentavos) / 10000) / 100; // HALF_UP para valores positivos
  return { largura: centesimos(largura) / 100, comprimento: centesimos(comprimento) / 100, area: areaDezMil / 10000, preco };
}

const br = (n) => n.toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
export const descreverMedidas = (largura, comprimento) => `${br(Number(largura))} × ${br(Number(comprimento))} m`;

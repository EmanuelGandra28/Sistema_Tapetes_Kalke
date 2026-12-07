// Apoio às telas de segurança (verificação em duas etapas e avisos de acesso).

// Código digitado no login: 6 dígitos do app (espaços ignorados) ou código de recuperação (XXXXX-XXXXX).
export function normalizarCodigo(texto) {
  const t = (texto ?? '').trim();
  const digitos = t.replace(/\s/g, '');
  if (/^\d{6}$/.test(digitos)) return digitos;
  return t.toUpperCase().replace(/[^A-Z0-9]/g, '').replace(/^(.{5})(.{5})$/, '$1-$2');
}

export const codigoValido = (texto) => {
  const c = normalizarCodigo(texto);
  return /^\d{6}$/.test(c) || /^[A-Z0-9]{5}-[A-Z0-9]{5}$/.test(c);
};

// Chave do app autenticador em grupos de 4, para digitar à mão sem errar.
export const chaveEmGrupos = (segredo) => (segredo ?? '').replace(/(.{4})/g, '$1 ').trim();

// Data e hora curtas do aviso (ex.: 07/12/2026 14:05).
export function dataHora(iso) {
  if (!iso) return '';
  const d = new Date(iso);
  const p = (n) => String(n).padStart(2, '0');
  return `${p(d.getDate())}/${p(d.getMonth() + 1)}/${d.getFullYear()} ${p(d.getHours())}:${p(d.getMinutes())}`;
}

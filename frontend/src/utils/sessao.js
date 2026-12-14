// Lê o vencimento (claim "exp") do token de acesso, sem conferir a assinatura: serve só para a tela saber
// quando mandar o usuário de volta ao login. Quem decide se o token vale continua sendo o servidor.
export function venceEm(token) {
  try {
    const parte = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
    const exp = JSON.parse(globalThis.atob(parte.padEnd(Math.ceil(parte.length / 4) * 4, '='))).exp;
    return typeof exp === 'number' ? exp * 1000 : null;
  } catch {
    return null;
  }
}

// Token sem vencimento legível não é tratado como vencido: o servidor responde 401/403 e a tela sai do mesmo jeito.
export const sessaoVencida = (token, agora = Date.now()) => {
  const vence = venceEm(token);
  return vence !== null && vence <= agora;
};

// Falha de rede (servidor dormindo no Render, sem internet) ou o proxy do Render respondendo enquanto a API sobe.
export const servidorFora = (error) => !error?.response || [502, 503, 504].includes(error.response.status);

// Aviso mostrado uma vez na tela de login (ex.: sessão vencida enquanto a tela estava parada).
const CHAVE_AVISO = 'tk_aviso_login';
export const guardarAvisoLogin = (texto) => { try { globalThis.sessionStorage.setItem(CHAVE_AVISO, texto); } catch { /* sem armazenamento: segue sem aviso */ } };
export const lerAvisoLogin = () => { try { return globalThis.sessionStorage.getItem(CHAVE_AVISO); } catch { return null; } };
export const limparAvisoLogin = () => { try { globalThis.sessionStorage.removeItem(CHAVE_AVISO); } catch { /* nada a limpar */ } };

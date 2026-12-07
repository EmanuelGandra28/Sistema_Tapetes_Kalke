/* global URL */
// Cabeçalhos de segurança do site publicado no GitHub Pages (que não deixa configurar cabeçalhos HTTP):
// vão como <meta> no index.html gerado pelo build. A única origem externa liberada é a da API (VITE_API_URL).
// Sem 'unsafe-eval' e sem script inline: o Vite e o PWA só usam arquivos .js do próprio site.

export function origemDaApi(url) {
  try { return new URL(url).origin; } catch { return null; }
}

export function politicaCsp(apiUrl) {
  const api = origemDaApi(apiUrl);
  const extra = api ? ` ${api}` : '';
  return [
    "default-src 'self'",
    "script-src 'self'",
    // style-src sem 'unsafe-inline': o React aplica style={...} pelo DOM (permitido); não há <style> inline no build.
    "style-src 'self'",
    `img-src 'self' data: blob:${extra}`,
    "font-src 'self' data:",
    `connect-src 'self'${extra}`,
    "worker-src 'self'",
    "manifest-src 'self'",
    "object-src 'none'",
    "base-uri 'self'",
    "form-action 'self'"
  ].join('; ');
}

// Plugin do Vite: só no build (o servidor de desenvolvimento usa script inline para recarregar a tela).
export function cabecalhosSeguranca(apiUrl) {
  return {
    name: 'kalke-cabecalhos-seguranca',
    apply: 'build',
    transformIndexHtml: {
      order: 'post',
      handler: () => [
        { tag: 'meta', attrs: { 'http-equiv': 'Content-Security-Policy', content: politicaCsp(apiUrl) }, injectTo: 'head-prepend' },
        { tag: 'meta', attrs: { name: 'referrer', content: 'strict-origin-when-cross-origin' }, injectTo: 'head-prepend' }
      ]
    }
  };
}

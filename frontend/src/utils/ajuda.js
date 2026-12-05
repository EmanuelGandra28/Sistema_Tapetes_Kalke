import { AJUDA } from '../content/ajuda';

// Ajuda da tela que corresponde ao endereço atual (ou null, como no login e na tela 404).
export function ajudaDaRota(pathname) {
  const limpo = pathname.replace(/\/+$/, '') || '/';
  const id = Object.keys(AJUDA).find((k) => AJUDA[k].rota === limpo);
  return id ? { id, ...AJUDA[id] } : null;
}

// Só os passos que o usuário pode usar: um passo com `acao` exige essa permissão.
export const passosDoUsuario = (ajuda, canAction) => ajuda.passos.filter((p) => !p.acao || canAction(p.acao));

export const chaveVisto = (id) => `ajuda:${id}`;

// Primeira visita a uma tela: ainda não consta entre os "vistos" da conta (e a lista já foi carregada).
export const primeiraVisita = (id, vistos) => Array.isArray(vistos) && !vistos.includes(chaveVisto(id));

// Passeio com balão: um passo com `alvo` aponta para o elemento da tela marcado com data-ajuda="<alvo>".
export const seletorAlvo = (alvo) => (typeof alvo === 'string' && /^[a-z0-9-]+$/.test(alvo) ? `[data-ajuda="${alvo}"]` : null);

// Elemento do passo, só se estiver na tela e visível (pode faltar por permissão, aba fechada ou lista vazia).
export function acharAlvo(alvo, doc = typeof document === 'undefined' ? null : document) {
  const seletor = seletorAlvo(alvo);
  if (!seletor || !doc) return null;
  const el = doc.querySelector(seletor);
  if (!el) return null;
  const r = el.getBoundingClientRect();
  return r.width > 0 && r.height > 0 ? el : null;
}

// Onde desenhar o balão: embaixo do elemento se couber, senão em cima; na horizontal, centralizado e sem sair da tela.
export function posicaoBalao(alvo, balao, tela, margem = 12) {
  const espacoAbaixo = tela.altura - (alvo.top + alvo.height);
  const lado = espacoAbaixo >= balao.altura + margem || espacoAbaixo >= alvo.top ? 'abaixo' : 'acima';
  const topBruto = lado === 'abaixo' ? alvo.top + alvo.height + margem : alvo.top - balao.altura - margem;
  const top = Math.max(margem, Math.min(topBruto, tela.altura - balao.altura - margem));
  const centro = alvo.left + alvo.width / 2;
  const left = Math.max(margem, Math.min(centro - balao.largura / 2, tela.largura - balao.largura - margem));
  const seta = Math.max(16, Math.min(centro - left, balao.largura - 16)); // a ponta do balão fica em cima do elemento
  return { top: Math.round(top), left: Math.round(left), lado, seta: Math.round(seta) };
}

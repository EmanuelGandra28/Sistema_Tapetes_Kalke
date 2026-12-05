import { describe, expect, it } from 'vitest';
import { AJUDA } from '../content/ajuda';
import { acharAlvo, ajudaDaRota, chaveVisto, passosDoUsuario, posicaoBalao, primeiraVisita, seletorAlvo } from './ajuda';

describe('ajudaDaRota', () => {
  it('acha a ajuda pelo endereço, com ou sem barra final', () => {
    expect(ajudaDaRota('/vendas').id).toBe('vendas');
    expect(ajudaDaRota('/ordens-producao/').id).toBe('ordens-producao');
  });
  it('não há ajuda no login nem em endereços desconhecidos', () => {
    expect(ajudaDaRota('/login')).toBeNull();
    expect(ajudaDaRota('/qualquer-coisa')).toBeNull();
  });
  it('todas as telas do menu têm ajuda', () => {
    for (const rota of ['/dashboard', '/clientes', '/funcionarios', '/produtos', '/vendas', '/compras', '/fornecedores', '/ordens-producao', '/entregas', '/despesas', '/reativacao', '/relatorios', '/configuracoes'])
      expect(ajudaDaRota(rota), rota).not.toBeNull();
  });
});

describe('passosDoUsuario', () => {
  const vendas = AJUDA.vendas;
  it('esconde os passos de ações que o cargo não tem', () => {
    const soLeitura = passosDoUsuario(vendas, () => false);
    expect(soLeitura.every((p) => !p.acao)).toBe(true);
    const completo = passosDoUsuario(vendas, () => true);
    expect(completo.length).toBeGreaterThan(soLeitura.length);
  });
  it('mostra só o passo da ação liberada', () => {
    const passos = passosDoUsuario(vendas, (a) => a === 'vendas_cancelar');
    expect(passos.some((p) => p.acao === 'vendas_cancelar')).toBe(true);
    expect(passos.some((p) => p.acao === 'vendas_criar')).toBe(false);
  });
});

describe('conteúdo', () => {
  it('toda tela tem resumo e ao menos um passo sem exigir permissão', () => {
    for (const [id, a] of Object.entries(AJUDA)) {
      expect(a.resumo.length, id).toBeGreaterThan(20);
      expect(a.passos.some((p) => !p.acao), id).toBe(true);
    }
  });
});

describe('primeiraVisita', () => {
  it('só é primeira visita quando a lista chegou e não tem a tela', () => {
    expect(primeiraVisita('vendas', undefined)).toBe(false);
    expect(primeiraVisita('vendas', [])).toBe(true);
    expect(primeiraVisita('vendas', [chaveVisto('vendas')])).toBe(false);
  });
});

describe('passeio com balão', () => {
  it('monta o seletor só com nomes seguros', () => {
    expect(seletorAlvo('clientes-novo')).toBe('[data-ajuda="clientes-novo"]');
    expect(seletorAlvo('x"] , body')).toBeNull();
    expect(seletorAlvo(undefined)).toBeNull();
  });
  it('acha o elemento visível e ignora o que está escondido ou não existe', () => {
    const visivel = { getBoundingClientRect: () => ({ width: 80, height: 30 }) };
    const escondido = { getBoundingClientRect: () => ({ width: 0, height: 0 }) };
    const doc = (el) => ({ querySelector: () => el });
    expect(acharAlvo('a', doc(visivel))).toBe(visivel);
    expect(acharAlvo('a', doc(escondido))).toBeNull();
    expect(acharAlvo('a', doc(null))).toBeNull();
    expect(acharAlvo(undefined, doc(visivel))).toBeNull();
  });
  it('põe o balão embaixo do elemento quando cabe', () => {
    const p = posicaoBalao({ top: 100, left: 400, width: 100, height: 40 }, { largura: 300, altura: 150 }, { largura: 1200, altura: 800 });
    expect(p).toEqual({ top: 152, left: 300, lado: 'abaixo', seta: 150 });
  });
  it('põe o balão em cima quando não cabe embaixo, sem sair da tela', () => {
    const p = posicaoBalao({ top: 700, left: 1150, width: 40, height: 40 }, { largura: 300, altura: 150 }, { largura: 1200, altura: 800 });
    expect(p.lado).toBe('acima');
    expect(p.top).toBe(538);
    expect(p.left).toBe(888);
    expect(p.seta).toBe(282);
  });
  it('todo alvo usado na ajuda tem um nome válido', () => {
    for (const tela of Object.values(AJUDA)) for (const passo of tela.passos) if (passo.alvo) expect(seletorAlvo(passo.alvo), passo.alvo).not.toBeNull();
  });
});

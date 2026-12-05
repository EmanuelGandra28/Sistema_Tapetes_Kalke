import { describe, expect, it } from 'vitest';
import { produtoDefaults, produtoParaForm, produtoParaPayload, situacaoSite } from './produto';

describe('produtoParaPayload', () => {
  it('converte números, inclusive a ordem do portfólio', () => {
    const p = produtoParaPayload({ ...produtoDefaults, estoqueMinimoComercial: '2', precoVenda: '119.9', portfolioOrdem: '3' });
    expect(p.estoqueMinimoComercial).toBe(2);
    expect(p.precoVenda).toBe(119.9);
    expect(p.portfolioOrdem).toBe(3);
  });
  it('envia null nos campos de portfólio em branco', () => {
    const p = produtoParaPayload({ ...produtoDefaults, portfolioLinha: '', portfolioSelo: '', portfolioDescricao: '   ' });
    expect(p.portfolioLinha).toBeNull();
    expect(p.portfolioSelo).toBeNull();
    expect(p.portfolioDescricao).toBeNull();
  });
  it('mantém os campos de portfólio preenchidos', () => {
    const p = produtoParaPayload({ ...produtoDefaults, portfolioModo: 'VENDA', portfolioLinha: 'COZINHA', portfolioSelo: 'Novo', portfolioDescricao: 'Tulipas' });
    expect(p).toMatchObject({ portfolioModo: 'VENDA', portfolioLinha: 'COZINHA', portfolioSelo: 'Novo', portfolioDescricao: 'Tulipas' });
  });
  it('ordem em branco vira 0', () => {
    expect(produtoParaPayload({ ...produtoDefaults, portfolioOrdem: '' }).portfolioOrdem).toBe(0);
  });
});

describe('produtoParaForm', () => {
  it('produto antigo, sem campos de portfólio, abre como "fora do site"', () => {
    const f = produtoParaForm({ id: 'x', nome: 'Tapete' });
    expect(f.portfolioModo).toBe('NENHUM');
    expect(f.portfolioLinha).toBe('');
    expect(f.portfolioOrdem).toBe(0);
  });
  it('traz os valores salvos', () => {
    const f = produtoParaForm({ id: 'x', nome: 'Tapete', portfolioModo: 'GALERIA', portfolioLinha: 'SALA', portfolioSelo: null });
    expect(f.portfolioModo).toBe('GALERIA');
    expect(f.portfolioLinha).toBe('SALA');
    expect(f.portfolioSelo).toBe('');
  });
});

describe('situacaoSite', () => {
  const tapete = { ...produtoDefaults, tipo: 'TAPETE', ativo: true, portfolioModo: 'VENDA', portfolioLinha: 'COZINHA', precoVenda: 119.9 };
  it('aparece quando é tapete ativo marcado para o site, com preço, linha e foto', () => {
    expect(situacaoSite(tapete, true)).toEqual({ aparece: true, motivos: [], avisos: [] });
  });
  it('explica cada motivo de não aparecer', () => {
    const s = situacaoSite({ ...tapete, portfolioModo: 'NENHUM', tipo: 'MALHA', ativo: false }, true);
    expect(s.aparece).toBe(false);
    expect(s.motivos).toHaveLength(3);
    expect(s.motivos[0]).toMatch(/Não aparece/);
    expect(s.motivos[1]).toMatch(/MALHA/);
    expect(s.motivos[2]).toMatch(/inativo/);
  });
  it('avisa sem preço, sem linha e sem foto, mas ainda aparece', () => {
    const s = situacaoSite({ ...tapete, precoVenda: 0, portfolioLinha: '' }, false);
    expect(s.aparece).toBe(true);
    expect(s.avisos.join(' ')).toMatch(/Sob consulta/);
    expect(s.avisos.join(' ')).toMatch(/sem linha/);
    expect(s.avisos.join(' ')).toMatch(/sem imagem/);
  });
  it('na galeria não exige preço nem linha', () => {
    expect(situacaoSite({ ...tapete, portfolioModo: 'GALERIA', precoVenda: 0, portfolioLinha: '' }, true).avisos).toEqual([]);
  });
});

describe('preço por m²', () => {
  it('vazio vira null e preenchido vira número', () => {
    expect(produtoParaPayload({ ...produtoDefaults, precoM2: '' }).precoM2).toBeNull();
    expect(produtoParaPayload({ ...produtoDefaults, precoM2: '80.5' }).precoM2).toBe(80.5);
  });
});

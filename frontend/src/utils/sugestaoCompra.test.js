import { describe, expect, it } from 'vitest';
import { agruparPorFornecedor, itensIniciais, montarPedido, resumoCompras, validarSelecao } from './sugestaoCompra';

const rows = [
  { produtoId: 'm1', nome: 'Malha', unidade: 'KG', falta: 3.0004, custoUnitario: 12.5, fornecedorId: 'f1', fornecedor: 'Fios SA' },
  { produtoId: 'm2', nome: 'Linha', unidade: 'KG', falta: 1.5, custoUnitario: 3, fornecedorId: null, fornecedor: null },
  { produtoId: 'm3', nome: 'Barbante', unidade: 'KG', falta: 2, custoUnitario: 1, fornecedorId: 'f1', fornecedor: 'Fios SA' },
];
const fornecedores = [{ id: 'f1', nomeEmpresa: 'Fios SA' }, { id: 'f2', nomeEmpresa: 'Linhas Ltda' }];

describe('itensIniciais', () => {
  it('vem desmarcado, com a quantidade sugerida e o custo do produto', () => {
    const [malha, linha] = itensIniciais(rows);
    expect(malha).toMatchObject({ marcado: false, quantidade: 3, precoUnitario: 12.5, fornecedorId: 'f1', fornecedorFixo: true });
    expect(linha).toMatchObject({ fornecedorId: '', fornecedorFixo: false });
  });
});

describe('validarSelecao', () => {
  it('exige ao menos um item marcado', () => {
    expect(validarSelecao(itensIniciais(rows))).toMatch(/Marque ao menos um item/);
  });
  it('exige escolher fornecedor para produto sem fornecedor principal', () => {
    const itens = itensIniciais(rows).map((i) => ({ ...i, marcado: true }));
    expect(validarSelecao(itens)).toBe('Escolha o fornecedor de: Linha.');
  });
  it('recusa quantidade zero e custo vazio', () => {
    const base = itensIniciais(rows).map((i, x) => ({ ...i, marcado: x === 0 }));
    expect(validarSelecao(base.map((i, x) => (x === 0 ? { ...i, quantidade: '0' } : i)))).toMatch(/quantidade maior que zero/);
    expect(validarSelecao(base.map((i, x) => (x === 0 ? { ...i, precoUnitario: '' } : i)))).toMatch(/custo válido/);
  });
  it('libera quando tudo está preenchido', () => {
    const itens = itensIniciais(rows).map((i) => ({ ...i, marcado: true, fornecedorId: i.fornecedorId || 'f2' }));
    expect(validarSelecao(itens)).toBeNull();
  });
});

describe('agruparPorFornecedor e montarPedido', () => {
  const itens = itensIniciais(rows).map((i) => ({ ...i, marcado: true, fornecedorId: i.fornecedorId || 'f2' }));
  it('gera uma compra por fornecedor com o total de cada uma', () => {
    const grupos = agruparPorFornecedor(itens, fornecedores);
    expect(grupos.map((g) => g.fornecedor)).toEqual(['Fios SA', 'Linhas Ltda']);
    expect(grupos[0].itens.map((i) => i.nome)).toEqual(['Malha', 'Barbante']);
    expect(grupos[0].total).toBe(39.5);
    expect(grupos[1].total).toBe(4.5);
  });
  it('envia só os itens marcados, com números', () => {
    const pedido = montarPedido(itens.map((i, x) => ({ ...i, marcado: x !== 2, quantidade: String(i.quantidade) })), '2026-12-05');
    expect(pedido).toEqual({ dataCompra: '2026-12-05', itens: [
      { produtoId: 'm1', fornecedorId: 'f1', quantidade: 3, precoUnitario: 12.5 },
      { produtoId: 'm2', fornecedorId: 'f2', quantidade: 1.5, precoUnitario: 3 },
    ] });
  });
  it('resume os números das compras criadas', () => {
    expect(resumoCompras([{ numeroCompra: 7, fornecedor: 'Fios SA' }, { numeroCompra: 8, fornecedor: 'Linhas Ltda' }])).toBe('nº 7 (Fios SA), nº 8 (Linhas Ltda)');
  });
});

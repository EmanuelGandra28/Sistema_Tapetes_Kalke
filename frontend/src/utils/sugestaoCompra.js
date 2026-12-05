// Regras do botão "Gerar compra" da Sugestão de compra: marcar itens, ajustar quantidade e custo,
// escolher fornecedor quando o produto não tem um principal e montar o pedido (uma compra por fornecedor, feita no servidor).

const arred = (n, casas) => Number(Number(n).toFixed(casas));

// Linha da sugestão -> item editável: começa desmarcado, com a quantidade sugerida e o custo do produto.
export function itensIniciais(rows) {
  return (rows ?? []).map((r) => ({
    produtoId: r.produtoId,
    nome: r.nome,
    unidade: r.unidade,
    marcado: false,
    quantidade: arred(r.falta, 3),
    precoUnitario: arred(r.custoUnitario ?? 0, 2),
    fornecedorId: r.fornecedorId ?? '',
    fornecedorFixo: Boolean(r.fornecedorId),
  }));
}

export const marcados = (itens) => itens.filter((i) => i.marcado);

// Devolve a mensagem do primeiro problema encontrado, ou null quando dá para gerar.
export function validarSelecao(itens) {
  const sel = marcados(itens);
  if (!sel.length) return 'Marque ao menos um item para gerar a compra.';
  const semQtd = sel.find((i) => !(Number(i.quantidade) > 0));
  if (semQtd) return `Informe uma quantidade maior que zero para "${semQtd.nome}".`;
  const custo = sel.find((i) => i.precoUnitario === '' || i.precoUnitario === null || !(Number(i.precoUnitario) >= 0));
  if (custo) return `Informe um custo válido (zero ou mais) para "${custo.nome}".`;
  const semForn = sel.filter((i) => !i.fornecedorId);
  if (semForn.length) return `Escolha o fornecedor de: ${semForn.map((i) => i.nome).join(', ')}.`;
  return null;
}

// Prévia: uma compra por fornecedor, na ordem em que os fornecedores aparecem.
export function agruparPorFornecedor(itens, fornecedores = []) {
  const nomes = new Map(fornecedores.map((f) => [f.id, f.nomeEmpresa]));
  const grupos = new Map();
  for (const i of marcados(itens)) {
    if (!i.fornecedorId) continue;
    if (!grupos.has(i.fornecedorId)) grupos.set(i.fornecedorId, { fornecedorId: i.fornecedorId, fornecedor: nomes.get(i.fornecedorId) ?? i.fornecedorNome ?? '—', itens: [], total: 0 });
    const g = grupos.get(i.fornecedorId);
    g.itens.push(i);
    g.total = arred(g.total + Number(i.quantidade) * Number(i.precoUnitario), 2);
  }
  return [...grupos.values()];
}

export function montarPedido(itens, dataCompra) {
  return {
    dataCompra: dataCompra || null,
    itens: marcados(itens).map((i) => ({ produtoId: i.produtoId, fornecedorId: i.fornecedorId, quantidade: Number(i.quantidade), precoUnitario: Number(i.precoUnitario) })),
  };
}

export const resumoCompras = (compras) => (compras ?? []).map((c) => `nº ${c.numeroCompra} (${c.fornecedor})`).join(', ');

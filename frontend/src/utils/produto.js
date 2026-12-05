// Valores iniciais e conversões do formulário de produto (inclui os campos do portfólio/site).
export const produtoDefaults = {
  nome: '', tipo: 'TAPETE', categoria: '', cor: '', tamanho: '', unidadeMedida: 'UNIDADE', podeSerVendido: true, podeSerMateriaPrima: false,
  estoqueMinimoComercial: 1, estoqueMinimoProducao: 1, precoCusto: 0, precoVenda: 0, precoM2: '', codigoBarras: '', fornecedorPrincipalId: '', observacoes: '', ativo: true,
  portfolioModo: 'NENHUM', portfolioLinha: '', portfolioDescricao: '', portfolioOrdem: 0, portfolioSelo: '',
};

// Produtos antigos não têm os campos novos: caem nos valores padrão (fora do site).
export const produtoParaForm = (p) => Object.fromEntries(Object.keys(produtoDefaults).map((k) => [k, p[k] ?? produtoDefaults[k]]));

const nuloSeVazio = (v) => (String(v ?? '').trim() === '' ? null : String(v).trim());

export const produtoParaPayload = (d) => ({
  ...d,
  estoqueMinimoComercial: Number(d.estoqueMinimoComercial),
  estoqueMinimoProducao: Number(d.estoqueMinimoProducao),
  precoCusto: Number(d.precoCusto),
  precoVenda: Number(d.precoVenda),
  precoM2: String(d.precoM2 ?? '').trim() === '' ? null : Number(d.precoM2),
  portfolioOrdem: Number(d.portfolioOrdem) || 0,
  portfolioLinha: nuloSeVazio(d.portfolioLinha),
  portfolioDescricao: nuloSeVazio(d.portfolioDescricao),
  portfolioSelo: nuloSeVazio(d.portfolioSelo),
});

// Situação do produto no site (portfólio), com as mesmas regras do servidor (PortfolioService): só aparecem tapetes
// ativos, do tipo TAPETE e marcados como "à venda" ou "galeria". `motivos` = por que NÃO aparece; `avisos` = aparece, mas com ressalva.
export function situacaoSite(d, temFotos) {
  const motivos = [];
  const avisos = [];
  const modo = d.portfolioModo ?? 'NENHUM';
  if (modo === 'NENHUM') motivos.push('Em "Aparece no site?" está marcado "Não aparece".');
  if (d.tipo !== 'TAPETE') motivos.push(`O tipo do produto é ${d.tipo || 'vazio'}: só produtos do tipo Tapete vão para o site.`);
  if (!d.ativo) motivos.push('O produto está inativo (caixa "Ativo" desmarcada).');
  if (modo === 'VENDA' && !(Number(d.precoVenda) > 0)) avisos.push('Está sem preço de venda: no site aparece "Sob consulta".');
  if (modo === 'VENDA' && !String(d.portfolioLinha ?? '').trim()) avisos.push('Está sem linha (Banheiro, Cozinha...): não entra no filtro por linha do site.');
  if (!temFotos) avisos.push('Ainda não tem foto: no site aparece sem imagem. Use o botão "Fotos" na lista de produtos.');
  return { aparece: motivos.length === 0, motivos, avisos };
}

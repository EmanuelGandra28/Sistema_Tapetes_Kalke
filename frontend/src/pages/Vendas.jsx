import { Fragment, useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, createKey } from '../services/api';
import { ask, useCodigos } from '../services/codigos';
import { Loading, Failure, Empty } from '../components/State';
import SearchSelect from '../components/SearchSelect';
import { date, money, today } from '../utils/format';
import { useAuth } from '../contexts/AuthContext';
import { useExportar } from '../hooks/useExportar';
import PixModal from '../components/PixModal';
import Paginacao from '../components/Paginacao';
import { calcularSobMedida, descreverMedidas, validarMedidas } from '../utils/sobMedida';
import { erroCrediario, MAXIMO_PARCELAS, previaParcelas, SITUACAO_PARCELA, somarMeses } from '../utils/crediario';

// Parcelas do crediário de uma venda do histórico.
function ParcelasVenda({ id }) {
  const q = useQuery({ queryKey: ['vendas', id, 'parcelas'], queryFn: () => api.get(`/vendas/${id}/parcelas`) });
  if (q.isPending) return <Loading />;
  if (q.isError) return <Failure error={q.error} />;
  return <ul className="itens-venda parcelas-venda">{q.data.data.map((p) => <li key={p.id}><span>Parcela {p.numero}/{p.totalParcelas} · vence {date(p.vencimento)}</span>
    <span>{money(p.valor)}{Number(p.valorPago) > 0 && p.situacao !== 'PAGA' && <small> (pago {money(p.valorPago)})</small>} <span className={`badge ${SITUACAO_PARCELA[p.situacao]?.badge ?? ''}`}>{SITUACAO_PARCELA[p.situacao]?.rotulo ?? p.situacao}</span></span></li>)}</ul>;
}

// Itens de uma venda do histórico, com as medidas do sob medida e a ordem de produção ligada.
function ItensVenda({ id, crediario }) {
  const q = useQuery({ queryKey: ['vendas', id, 'itens'], queryFn: () => api.get(`/vendas/${id}/itens`) });
  if (q.isPending) return <Loading />;
  if (q.isError) return <Failure error={q.error} />;
  if (crediario) return <><ItensVenda id={id} /><ParcelasVenda id={id} /></>;
  return <ul className="itens-venda">{q.data.data.map((i, x) => <li key={x}><span>{i.produto}{i.medidas && <small> · sob medida {i.medidas}</small>}{i.numeroOrdem && <small> · ordem nº {i.numeroOrdem} ({i.statusOrdem === 'ABERTA' ? 'em produção' : i.statusOrdem === 'FINALIZADA' ? 'pronta' : 'cancelada'})</small>}</span><span>{i.quantidade} × {money(i.precoUnitario)} = <strong>{money(i.subtotal)}</strong></span></li>)}</ul>;
}

export default function Vendas() {
  const queryClient = useQueryClient();
  const { canAction } = useAuth();
  const { formasPagamento } = useCodigos();
  const [pagina, setPagina] = useState(0);
  const sales = useQuery({ queryKey: ['vendas', 'pagina', pagina], queryFn: () => api.get('/vendas', { params: { page: pagina, size: 20 } }), placeholderData: keepPreviousData });
  const [cliente, setCliente] = useState(null);
  const [produto, setProduto] = useState(null);
  const [quantity, setQuantity] = useState(1);
  const [sobMedida, setSobMedida] = useState(false);
  const [medidas, setMedidas] = useState({ largura: '', comprimento: '' });
  const [erroItem, setErroItem] = useState(null);
  const vendePorM2 = Number(produto?.precoM2) > 0;
  const previa = sobMedida && vendePorM2 ? calcularSobMedida(medidas.largura, medidas.comprimento, produto.precoM2) : null;
  const [items, setItems] = useState([]);
  const [payment, setPayment] = useState('PIX');
  const [desconto, setDesconto] = useState(0);
  const [crediario, setCrediario] = useState(() => ({ parcelas: 3, primeiroVencimento: somarMeses(today(), 1), excederLimite: false }));
  const exportar = useExportar();
  const [pix, setPix] = useState(null);
  const [detalhe, setDetalhe] = useState(null);
  const [exp, setExp] = useState(() => ({ inicio: today().slice(0, 8) + '01', fim: today() }));
  // Mesma chave enquanto a venda não for concluída: repetir o envio não duplica a venda.
  const [saleKey, setSaleKey] = useState(createKey);
  const subtotal = useMemo(() => items.reduce((sum, i) => sum + i.quantidade * i.preco, 0), [items]);
  const refresh = () => ['vendas', 'dashboard', '/produtos', '/clientes'].forEach((key) => queryClient.invalidateQueries({ queryKey: [key] }));
  const checkout = useMutation({
    mutationFn: () => api.post('/vendas', { clienteId: cliente.id, dataVenda: today(), desconto: Number(desconto) || 0, formaPagamento: payment, itens: items.map(({ produtoId, quantidade, larguraM, comprimentoM }) => ({ produtoId, quantidade, larguraM: larguraM ?? null, comprimentoM: comprimentoM ?? null })), observacoes: '',
      crediario: payment === 'CREDIARIO' ? { parcelas: Number(crediario.parcelas), primeiroVencimento: crediario.primeiroVencimento, excederLimite: crediario.excederLimite } : null }, { headers: { 'Idempotency-Key': saleKey } }),
    onSuccess: (r) => { if (payment === 'PIX') setPix(r.data); setSaleKey(createKey()); setItems([]); setCliente(null); setDesconto(0); setCrediario({ parcelas: 3, primeiroVencimento: somarMeses(today(), 1), excederLimite: false }); refresh(); queryClient.invalidateQueries({ queryKey: ['contas-receber'] }); }
  });
  const cancel = useMutation({ mutationFn: ({ id, motivo }) => api.post(`/vendas/${id}/cancelar`, { motivo }), onSuccess: refresh });
  const add = () => {
    if (!produto || Number(quantity) <= 0) return;
    if (sobMedida && vendePorM2) {
      const erro = validarMedidas(medidas.largura, medidas.comprimento);
      if (erro) { setErroItem(erro); return; }
      const m = calcularSobMedida(medidas.largura, medidas.comprimento, produto.precoM2);
      setItems((old) => [...old, { produtoId: produto.id, nome: produto.nome, quantidade: Number(quantity), preco: m.preco, larguraM: m.largura, comprimentoM: m.comprimento, area: m.area }]);
    } else {
      if (!(Number(produto.precoVenda) > 0)) { setErroItem(vendePorM2 ? 'Este produto não tem preço por peça: marque "Sob medida" e informe as medidas.' : 'Produto sem preço de venda cadastrado.'); return; }
      setItems((old) => [...old, { produtoId: produto.id, nome: produto.nome, quantidade: Number(quantity), preco: Number(produto.precoVenda) }]);
    }
    setErroItem(null); setProduto(null); setQuantity(1); setSobMedida(false); setMedidas({ largura: '', comprimento: '' });
  };
  // Produto vendido só por m² (sem preço de venda por peça) já abre com "Sob medida" marcado: senão o item entraria por R$ 0,00.
  const escolherProduto = (p) => { setProduto(p); setSobMedida(Number(p?.precoM2) > 0 && !(Number(p?.precoVenda) > 0)); setErroItem(null); };
  const rotuloPreco = (p) => [Number(p.precoVenda) > 0 || !(Number(p.precoM2) > 0) ? money(p.precoVenda) : null, Number(p.precoM2) > 0 ? `${money(p.precoM2)}/m²` : null].filter(Boolean).join(' ou ');
  const cancelar = (s) => { const motivo = ask(`Motivo do cancelamento da venda #${s.numeroVenda}:`); if (motivo) cancel.mutate({ id: s.id, motivo }); };
  const total = Math.max(0, subtotal - (Number(desconto) || 0));
  const noCrediario = payment === 'CREDIARIO';
  const erroParcelas = noCrediario ? erroCrediario(total, crediario.parcelas, crediario.primeiroVencimento, today()) : null;
  const parcelasPrevia = noCrediario && !erroParcelas ? previaParcelas(total, crediario.parcelas, crediario.primeiroVencimento) : [];
  const acimaDoLimite = checkout.error?.errorCode === 'LIMITE_CREDITO_EXCEDIDO';
  return <>
    <section className="page-heading"><div><h1>Vendas</h1><p>O servidor recalcula preço, subtotal e total antes de finalizar.</p></div></section>
    {canAction('vendas_criar') && <section className="panel sale"><h2>Nova venda</h2>
      <div className="form-row">
        <SearchSelect label="Cliente" endpoint="/clientes" value={cliente?.id} onChange={setCliente} describe={(c) => `${c.nome} · ${c.telefone}`} />
        <SearchSelect label="Produto" endpoint="/produtos" value={produto?.id} onChange={escolherProduto} filter={(p) => p.ativo && p.podeSerVendido} describe={(p) => `${p.nome} · ${rotuloPreco(p)} · ${p.estoqueComercial} disponível`} />
        <label>Quantidade<input type="number" min="0.001" step="0.001" value={quantity} onChange={(e) => setQuantity(e.target.value)} /></label>
        {vendePorM2 && <label className="check"><input type="checkbox" checked={sobMedida} onChange={(e) => setSobMedida(e.target.checked)} /> Sob medida ({money(produto.precoM2)}/m²)</label>}
        {vendePorM2 && sobMedida && <>
          <label>Largura (m)<input type="number" min="0.01" max="20" step="0.01" placeholder="1,50" value={medidas.largura} onChange={(e) => setMedidas({ ...medidas, largura: e.target.value })} /></label>
          <label>Comprimento (m)<input type="number" min="0.01" max="20" step="0.01" placeholder="2,00" value={medidas.comprimento} onChange={(e) => setMedidas({ ...medidas, comprimento: e.target.value })} /></label>
          <span className="hint">{previa ? `${previa.area.toLocaleString('pt-BR', { minimumFractionDigits: 2, maximumFractionDigits: 4 })} m² × ${money(produto.precoM2)} = ${money(previa.preco)} por peça` : 'Informe as medidas em metros'}</span>
        </>}
        <button type="button" className="secondary" onClick={add} disabled={!produto}>Adicionar item</button>
      </div>
      {erroItem && <p className="error" role="alert">{erroItem}</p>}
      {vendePorM2 && sobMedida && <p className="hint">Tapete sob medida não sai do estoque: ao finalizar a venda, o sistema abre uma ordem de produção de encomenda para ele.</p>}
      {items.length > 0 && <>
        <ul className="cart">{items.map((i, index) => <li key={`${i.produtoId}-${index}`}><span>{i.nome}{i.larguraM ? ` (sob medida ${descreverMedidas(i.larguraM, i.comprimentoM)})` : ''} × {i.quantidade}</span><span>{money(i.preco * i.quantidade)} <button className="link danger" aria-label="Remover item" onClick={() => setItems(items.filter((_, x) => x !== index))}>Remover</button></span></li>)}</ul>
        <div className="checkout">
          <label>Pagamento<select value={payment} onChange={(e) => setPayment(e.target.value)}>{(formasPagamento.length ? formasPagamento : [{ codigo: 'PIX', nome: 'PIX' }]).map((f) => <option key={f.codigo} value={f.codigo}>{f.nome}</option>)}</select></label>
          <label>Desconto (R$)<input type="number" min="0" step="0.01" value={desconto} onChange={(e) => setDesconto(e.target.value)} /></label>
          <span>Subtotal: {money(subtotal)}</span>
          <strong>Total: {money(total)}</strong>
          <button data-ajuda="vendas-finalizar" disabled={!cliente || items.length === 0 || checkout.isPending || Boolean(erroParcelas)} onClick={() => checkout.mutate()}>{checkout.isPending ? 'Finalizando…' : 'Finalizar venda'}</button>
        </div>
        {noCrediario && <div className="crediario-venda" data-ajuda="vendas-crediario">
          <div className="form-row">
            <label>Parcelas<input type="number" min="1" max={MAXIMO_PARCELAS} step="1" value={crediario.parcelas} onChange={(e) => setCrediario({ ...crediario, parcelas: e.target.value })} /></label>
            <label>1º vencimento<input type="date" min={today()} value={crediario.primeiroVencimento} onChange={(e) => setCrediario({ ...crediario, primeiroVencimento: e.target.value })} /></label>
            <span className="hint">As outras vencem no mesmo dia dos meses seguintes. Sem juros.</span>
          </div>
          {erroParcelas ? <p className="error">{erroParcelas}</p> : <ul className="parcelas-previa">{parcelasPrevia.map((p) => <li key={p.numero}>{p.numero}ª · {date(p.vencimento)} · <strong>{money(p.valor)}</strong></li>)}</ul>}
        </div>}
        {checkout.isError && <p className="error" role="alert">{checkout.error.message}</p>}
        {noCrediario && acimaDoLimite && canAction('crediario_exceder_limite') && <label className="check"><input type="checkbox" checked={crediario.excederLimite} onChange={(e) => setCrediario({ ...crediario, excederLimite: e.target.checked })} /> Confirmo vender no crediário acima do limite deste cliente</label>}
      </>}
    </section>}
    <section className="panel"><div className="panel-heading"><h2>Histórico</h2>
      <div className="filters compact"><label>De<input type="date" value={exp.inicio} onChange={(e) => setExp({ ...exp, inicio: e.target.value })} /></label>
        <label>Até<input type="date" value={exp.fim} onChange={(e) => setExp({ ...exp, fim: e.target.value })} /></label>
        <button type="button" className="secondary" disabled={!exp.inicio || !exp.fim || exp.inicio > exp.fim} onClick={() => exportar('/vendas/exportar', exp, 'vendas')}>Exportar Excel</button></div></div>
      {cancel.isError && <p className="error">{cancel.error.message}</p>}
      {sales.isPending ? <Loading /> : sales.isError ? <Failure error={sales.error} /> : sales.data.data.content.length ? <div className="table-wrap"><table><thead><tr><th>Número</th><th>Cliente</th><th>Data</th><th>Desconto</th><th>Total</th><th>Status</th><th></th></tr></thead><tbody>
        {sales.data.data.content.map((s) => <Fragment key={s.id}><tr><td>#{s.numeroVenda}</td><td>{s.cliente}</td><td>{date(s.dataVenda)}</td><td>{money(s.desconto)}</td><td>{money(s.total)}</td><td><span className={`badge ${s.status === 'CANCELADA' ? 'inativo' : ''}`}>{s.status}</span></td>
          <td className="row-actions"><button className="link" aria-expanded={detalhe === s.id} onClick={() => setDetalhe(detalhe === s.id ? null : s.id)}>{detalhe === s.id ? 'Fechar itens' : 'Itens'}</button>{s.status === 'FINALIZADA' && s.formaPagamento === 'PIX' && <button className="link" onClick={() => setPix(s)}>QR PIX</button>}{canAction('envios_criar') && s.status === 'FINALIZADA' && <Link className="link" to={`/envios?venda=${s.id}`}>Enviar</Link>}{canAction('vendas_cancelar') && s.status === 'FINALIZADA' && <button className="link danger" onClick={() => cancelar(s)} disabled={cancel.isPending}>Cancelar venda</button>}</td></tr>
          {detalhe === s.id && <tr className="linha-detalhe"><td colSpan={7}><ItensVenda id={s.id} crediario={s.formaPagamento === 'CREDIARIO'} /></td></tr>}</Fragment>)}
      </tbody></table></div> : <Empty />}
      <Paginacao page={pagina} data={sales.data?.data} onChange={setPagina} />
    </section>
    {pix && <PixModal venda={pix} onClose={() => setPix(null)} />}
  </>;
}

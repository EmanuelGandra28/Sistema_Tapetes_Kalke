import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../../services/api';
import { Loading, Failure, Empty } from '../../components/State';
import { useAuth } from '../../contexts/AuthContext';
import { money, today } from '../../utils/format';
import { agruparPorFornecedor, itensIniciais, montarPedido, resumoCompras, validarSelecao } from '../../utils/sugestaoCompra';

// Botão "Gerar compra": quem pode criar compra marca os itens, ajusta quantidade e custo e gera uma compra por fornecedor.
function GerarCompra({ rows, onGerado }) {
  const queryClient = useQueryClient();
  const fornecedores = useQuery({ queryKey: ['fornecedores'], queryFn: () => api.get('/fornecedores') });
  const listaFornecedores = fornecedores.data?.data ?? [];
  const [itens, setItens] = useState(() => itensIniciais(rows));
  const [dataCompra, setDataCompra] = useState(today());
  const [aviso, setAviso] = useState(null);
  const gerar = useMutation({
    mutationFn: () => api.post('/estoque/sugestao-compra/gerar', montarPedido(itens, dataCompra)),
    onSuccess: (resposta) => {
      onGerado(resposta.data ?? []);
      queryClient.invalidateQueries({ queryKey: ['compras'] });
      queryClient.invalidateQueries({ queryKey: ['/produtos'] });
      queryClient.invalidateQueries({ queryKey: ['sugestao-compra'] });
    },
  });
  const muda = (idx, campo, valor) => { setAviso(null); setItens((old) => old.map((i, x) => (x === idx ? { ...i, [campo]: valor } : i))); };
  const todosMarcados = itens.length > 0 && itens.every((i) => i.marcado);
  const grupos = agruparPorFornecedor(itens, listaFornecedores);
  const confirmar = () => {
    const erro = validarSelecao(itens);
    if (erro) { setAviso(erro); return; }
    const texto = grupos.map((g) => `• ${g.fornecedor}: ${g.itens.length} ${g.itens.length === 1 ? 'item' : 'itens'}, ${money(g.total)}`).join('\n');
    if (window.confirm(`Gerar ${grupos.length === 1 ? '1 compra' : `${grupos.length} compras`} e dar entrada no estoque de produção?\n\n${texto}`)) gerar.mutate();
  };

  return <>
    <div className="table-wrap"><table><thead><tr>
      <th><input type="checkbox" aria-label="Marcar todos" checked={todosMarcados} onChange={(e) => { setAviso(null); setItens((old) => old.map((i) => ({ ...i, marcado: e.target.checked }))); }} /></th>
      <th>Matéria-prima</th><th>Em estoque</th><th>Ordens abertas</th><th>Mínimo</th><th>Comprar</th><th>Custo unit.</th><th>Fornecedor</th><th>Subtotal</th>
    </tr></thead><tbody>
      {rows.map((r, idx) => { const i = itens[idx]; if (!i) return null; return <tr key={r.produtoId} className={i.marcado ? 'linha-marcada' : undefined}>
        <td><input type="checkbox" aria-label={`Marcar ${r.nome}`} checked={i.marcado} onChange={(e) => muda(idx, 'marcado', e.target.checked)} /></td>
        <td>{r.nome}<small>{r.unidade}</small></td><td>{r.saldo}</td><td>{r.comprometido}</td><td>{r.minimo}</td>
        <td><input className="input-curto" type="number" min="0.001" step="0.001" aria-label={`Quantidade de ${r.nome}`} value={i.quantidade} onChange={(e) => muda(idx, 'quantidade', e.target.value)} /> {r.unidade}</td>
        <td><input className="input-curto" type="number" min="0" step="0.01" aria-label={`Custo unitário de ${r.nome}`} value={i.precoUnitario} onChange={(e) => muda(idx, 'precoUnitario', e.target.value)} /></td>
        <td>{i.fornecedorFixo ? r.fornecedor : <select aria-label={`Fornecedor de ${r.nome}`} value={i.fornecedorId} onChange={(e) => muda(idx, 'fornecedorId', e.target.value)}>
          <option value="">Escolha o fornecedor</option>{listaFornecedores.map((f) => <option key={f.id} value={f.id}>{f.nomeEmpresa}</option>)}
        </select>}</td>
        <td>{money((Number(i.quantidade) || 0) * (Number(i.precoUnitario) || 0))}</td>
      </tr>; })}
    </tbody></table></div>
    <div className="gerar-compra form-row">
      <label>Data da compra<input type="date" value={dataCompra} onChange={(e) => setDataCompra(e.target.value)} /></label>
      <p className="hint grow">{grupos.length ? `Vai gerar ${grupos.length === 1 ? '1 compra' : `${grupos.length} compras`} (uma por fornecedor): ${grupos.map((g) => `${g.fornecedor} ${money(g.total)}`).join(' · ')}` : 'Marque os itens que quer comprar. Produto sem fornecedor principal pede a escolha de um.'}</p>
      <button type="button" data-ajuda="gerar-compra" disabled={gerar.isPending} onClick={confirmar}>{gerar.isPending ? 'Gerando…' : 'Gerar compra'}</button>
    </div>
    {aviso && <p className="error" role="alert">{aviso}</p>}
    {gerar.isError && <p className="error" role="alert">{gerar.error.message}</p>}
    {fornecedores.isError && <p className="hint">Não foi possível carregar os fornecedores: {fornecedores.error.message}</p>}
  </>;
}

// Lista do que comprar de matéria-prima: ordens abertas + estoque mínimo de produção − saldo.
export default function SugestaoCompra({ exportar }) {
  const { canAction, canPage } = useAuth();
  const [criadas, setCriadas] = useState(null);
  const q = useQuery({ queryKey: ['sugestao-compra'], queryFn: () => api.get('/estoque/sugestao-compra') });
  const rows = q.data?.data ?? [];
  const total = rows.reduce((s, r) => s + Number(r.custoEstimado), 0);
  const podeGerar = canAction('compras_criar');
  return <>
    <section className="panel filters">
      <p className="hint grow">Soma o que as ordens de produção abertas vão consumir com o estoque mínimo de produção e desconta o que já existe. Só aparece o que falta.{podeGerar && ' Marque os itens e use "Gerar compra" para registrar a compra sem digitar tudo de novo.'}</p>
      {exportar && <button type="button" className="secondary" onClick={() => exportar('/estoque/sugestao-compra/exportar', {}, 'sugestao-compra')}>Exportar Excel</button>}
    </section>
    {criadas && <section className="panel sucesso-compra" role="status">
      <strong>{criadas.length === 1 ? "Compra gerada" : `${criadas.length} compras geradas`}: {resumoCompras(criadas)}.</strong>
      <p>As quantidades já entraram no estoque de produção.{canPage("compras") && <> <Link to="/compras">Ver em Compras</Link></>}</p>
    </section>}
    <section className="panel">{q.isPending ? <Loading /> : q.isError ? <Failure error={q.error} /> : rows.length ? <>
      {podeGerar ? <GerarCompra key={q.dataUpdatedAt} rows={rows} onGerado={setCriadas} /> : <div className="table-wrap"><table><thead><tr><th>Matéria-prima</th><th>Em estoque</th><th>Ordens abertas</th><th>Mínimo</th><th>Comprar</th><th>Fornecedor</th><th>Custo estimado</th></tr></thead><tbody>
        {rows.map((r) => <tr key={r.produtoId}><td>{r.nome}<small>{r.unidade}</small></td><td>{r.saldo}</td><td>{r.comprometido}</td><td>{r.minimo}</td>
          <td className="qtd-saida">{Number(Number(r.falta).toFixed(3))} {r.unidade}</td><td>{r.fornecedor ?? '—'}</td><td>{money(r.custoEstimado)}</td></tr>)}
      </tbody></table></div>}
      <p className="total-line"><strong>Total estimado: {money(total)}</strong></p>
    </> : <Empty>Nada para comprar agora: as matérias-primas cobrem as ordens abertas e o estoque mínimo.</Empty>}</section>
  </>;
}

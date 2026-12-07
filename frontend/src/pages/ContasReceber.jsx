import { useState } from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api, createKey } from '../services/api';
import { useCodigos } from '../services/codigos';
import { Loading, Failure, Empty } from '../components/State';
import Modal from '../components/Modal';
import Abas from '../components/Abas';
import Paginacao from '../components/Paginacao';
import SearchSelect from '../components/SearchSelect';
import { useAuth } from '../contexts/AuthContext';
import { useExportar } from '../hooks/useExportar';
import { date, money, today } from '../utils/format';
import { linkWhatsapp, preencher } from '../utils/whatsapp';
import { dadosLembrete, SITUACAO_PARCELA } from '../utils/crediario';

const ABAS = [{ id: 'ABERTAS', rotulo: 'Em aberto' }, { id: 'VENCIDAS', rotulo: 'Vencidas' }, { id: 'PAGAS', rotulo: 'Pagas' }, { id: 'CANCELADAS', rotulo: 'Canceladas' }, { id: 'TODAS', rotulo: 'Todas' }];
const LEMBRETE_PADRAO = 'Olá, {nome}! Aqui é da {loja}. Passando para lembrar da parcela {parcela} do seu crediário, no valor de {valor}, com vencimento em {vencimento}. Se já pagou, desconsidere esta mensagem. Obrigado!';
const Situacao = ({ s }) => <span className={`badge ${SITUACAO_PARCELA[s]?.badge ?? ''}`}>{SITUACAO_PARCELA[s]?.rotulo ?? s}</span>;

function Receber({ parcela, onClose, onFeito }) {
  const { formasPagamento } = useCodigos();
  const formas = formasPagamento.filter((f) => f.codigo !== 'CREDIARIO');
  const [form, setForm] = useState({ valor: Number(parcela.saldo).toFixed(2), formaRecebimento: 'PIX', data: today(), observacoes: '' });
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const valor = Number(form.valor);
  const erro = !(valor > 0) ? 'Informe o valor recebido.' : Math.round(valor * 100) > Math.round(Number(parcela.saldo) * 100) ? `O valor passa do que falta (${money(parcela.saldo)}).` : null;
  // Uma chave por recebimento: clique duplo ou reenvio depois de queda de internet não lançam o valor duas vezes.
  const [chave] = useState(createKey);
  const save = useMutation({ mutationFn: () => api.post(`/contas-receber/${parcela.id}/receber`, { ...form, valor, observacoes: form.observacoes.trim() || null }, { headers: { 'Idempotency-Key': chave } }), onSuccess: () => { onFeito(); onClose(); } });
  return <Modal title={`Receber parcela ${parcela.numero}/${parcela.totalParcelas} · ${parcela.cliente}`} onClose={onClose}>
    <form className="form-grid" onSubmit={(e) => { e.preventDefault(); if (!erro) save.mutate(); }}>
      <p className="full hint">Venda #{parcela.numeroVenda} · vence {date(parcela.vencimento)} · valor {money(parcela.valor)}{Number(parcela.valorPago) > 0 ? ` · já pago ${money(parcela.valorPago)}` : ''} · <strong>falta {money(parcela.saldo)}</strong></p>
      <label>Valor recebido (R$)<input type="number" min="0.01" step="0.01" required value={form.valor} onChange={set('valor')} /></label>
      <label>Forma de recebimento<select value={form.formaRecebimento} onChange={set('formaRecebimento')}>{(formas.length ? formas : [{ codigo: 'PIX', nome: 'PIX' }]).map((f) => <option key={f.codigo} value={f.codigo}>{f.nome}</option>)}</select></label>
      <label>Data do recebimento<input type="date" max={today()} required value={form.data} onChange={set('data')} /></label>
      <label className="full">Observação<input value={form.observacoes} onChange={set('observacoes')} maxLength={500} /></label>
      {valor > 0 && !erro && Math.round(valor * 100) < Math.round(Number(parcela.saldo) * 100) && <p className="hint full">Pagamento parcial: a parcela continua em aberto com {money(Number(parcela.saldo) - valor)}.</p>}
      {erro && <p className="error full">{erro}</p>}
      {save.isError && <p className="error full" role="alert">{save.error.message}</p>}
      <footer><button type="button" className="secondary" onClick={onClose}>Fechar</button><button disabled={save.isPending || Boolean(erro)}>{save.isPending ? 'Salvando…' : 'Registrar recebimento'}</button></footer>
    </form>
  </Modal>;
}

function Recebimentos({ parcela, onClose, onFeito }) {
  const { canAction } = useAuth();
  const { formasPagamento } = useCodigos();
  const nomeForma = (c) => formasPagamento.find((f) => f.codigo === c)?.nome ?? c;
  const queryClient = useQueryClient();
  const q = useQuery({ queryKey: ['contas-receber', parcela.id, 'pagamentos'], queryFn: () => api.get(`/contas-receber/${parcela.id}/pagamentos`) });
  const estornar = useMutation({ mutationFn: ({ id, motivo }) => api.post(`/contas-receber/pagamentos/${id}/estornar`, { motivo }), onSuccess: () => { queryClient.invalidateQueries({ queryKey: ['contas-receber'] }); onFeito(); } });
  const pedir = (x) => { const motivo = window.prompt(`Estornar o recebimento de ${money(x.valor)} de ${date(x.dataPagamento)}?\nO valor volta a ficar em aberto na parcela. Escreva o motivo:`); if (motivo?.trim()) estornar.mutate({ id: x.id, motivo: motivo.trim() }); };
  const lista = q.data?.data ?? [];
  return <Modal title={`Recebimentos · parcela ${parcela.numero}/${parcela.totalParcelas} · ${parcela.cliente}`} onClose={onClose}>
    {q.isPending ? <Loading /> : q.isError ? <Failure error={q.error} /> : lista.length ? <div className="table-wrap"><table><thead><tr><th>Data</th><th>Valor</th><th>Forma</th><th>Observação</th><th></th></tr></thead><tbody>
      {lista.map((x) => <tr key={x.id} className={x.estornado ? 'linha-estornada' : undefined}>
        <td>{date(x.dataPagamento)}</td><td>{money(x.valor)}</td><td>{nomeForma(x.formaRecebimento)}</td>
        <td>{x.observacoes ?? '—'}{x.estornado && <small>Estornado: {x.motivoEstorno}</small>}</td>
        <td className="row-actions">{x.estornado ? <span className="badge inativo">Estornado</span> : canAction('contas_receber_estornar') && <button className="link danger" disabled={estornar.isPending} onClick={() => pedir(x)}>Estornar</button>}</td>
      </tr>)}
    </tbody></table></div> : <Empty>Nenhum recebimento registrado nesta parcela.</Empty>}
    {estornar.isError && <p className="error" role="alert">{estornar.error.message}</p>}
  </Modal>;
}

// Contas a receber do crediário da loja: parcelas em aberto, vencidas e pagas; recebimento inteiro ou parcial; estorno com motivo.
export default function ContasReceber() {
  const { canAction } = useAuth();
  const queryClient = useQueryClient();
  const exportar = useExportar();
  const [filtro, setFiltro] = useState('ABERTAS');
  const [cliente, setCliente] = useState(null);
  const [periodo, setPeriodo] = useState({ de: '', ate: '' });
  const [pagina, setPagina] = useState(0);
  const [receber, setReceber] = useState(null);
  const [historico, setHistorico] = useState(null);
  const params = { filtro, clienteId: cliente?.id || undefined, de: periodo.de || undefined, ate: periodo.ate || undefined };
  const q = useQuery({ queryKey: ['contas-receber', filtro, cliente?.id, periodo.de, periodo.ate, pagina], placeholderData: keepPreviousData,
    queryFn: () => api.get('/contas-receber', { params: { ...params, page: pagina, size: 50 } }) });
  const resumo = useQuery({ queryKey: ['contas-receber', 'resumo'], queryFn: () => api.get('/contas-receber/resumo') });
  const botao = useQuery({ queryKey: ['mensagens', 'botao', 'LEMBRETE_PARCELA'], queryFn: () => api.get('/mensagens/botao/LEMBRETE_PARCELA'), staleTime: 60000 });
  const modelo = botao.isSuccess ? (botao.data.data.texto ?? '') : LEMBRETE_PADRAO;
  const refresh = () => { queryClient.invalidateQueries({ queryKey: ['contas-receber'] }); queryClient.invalidateQueries({ queryKey: ['dashboard'] }); };
  const rows = q.data?.data?.content ?? [];
  const r = resumo.data?.data;
  const muda = (fn) => { fn(); setPagina(0); };
  return <>
    <section className="page-heading"><div><h1>Contas a receber</h1><p>Parcelas do crediário da loja. Registre cada recebimento, inteiro ou parcial.</p></div>
      <button type="button" className="secondary" onClick={() => exportar('/contas-receber/exportar', params, 'contas-a-receber')}>Exportar Excel</button></section>
    {r && <section className="panel resumo-receber" data-ajuda="contas-resumo">
      <div><span>Total em aberto</span><strong>{money(r.totalEmAberto)}</strong></div>
      <button type="button" className="resumo-item" onClick={() => muda(() => setFiltro('VENCIDAS'))}><span>Vencidas</span><strong className={r.vencidas ? 'texto-perigo' : undefined}>{r.vencidas} · {money(r.totalVencido)}</strong></button>
      <div><span>Vencem em até 3 dias</span><strong>{r.venceEm3Dias} · {money(r.totalVenceEm3Dias)}</strong></div>
    </section>}
    <Abas ajuda="contas-abas" abas={ABAS} ativa={filtro} onChange={(a) => muda(() => setFiltro(a))} />
    <section className="panel filters">
      <SearchSelect label="Cliente" endpoint="/clientes" value={cliente?.id} onChange={(c) => muda(() => setCliente(c))} describe={(c) => `${c.nome} · ${c.telefone}`} />
      <label>Vence de<input type="date" value={periodo.de} onChange={(e) => muda(() => setPeriodo({ ...periodo, de: e.target.value }))} /></label>
      <label>até<input type="date" value={periodo.ate} onChange={(e) => muda(() => setPeriodo({ ...periodo, ate: e.target.value }))} /></label>
      {(cliente || periodo.de || periodo.ate) && <button type="button" className="link" onClick={() => muda(() => { setCliente(null); setPeriodo({ de: '', ate: '' }); })}>Limpar filtros</button>}
    </section>
    <section className="panel">{q.isPending ? <Loading /> : q.isError ? <Failure error={q.error} /> : rows.length ? <div className="table-wrap"><table><thead><tr>
      <th>Vencimento</th><th>Cliente</th><th>Venda</th><th>Parcela</th><th>Valor</th><th>Falta</th><th>Situação</th><th></th></tr></thead><tbody>
      {rows.map((p) => { const zap = p.status === 'ABERTA' && modelo ? linkWhatsapp(p.telefone, preencher(modelo, dadosLembrete(p))) : null; return <tr key={p.id}>
        <td>{date(p.vencimento)}{p.diasAtraso > 0 && <small className="texto-perigo">{p.diasAtraso === 1 ? '1 dia de atraso' : `${p.diasAtraso} dias de atraso`}</small>}</td>
        <td>{p.cliente}</td><td>#{p.numeroVenda}</td><td>{p.numero}/{p.totalParcelas}</td>
        <td>{money(p.valor)}{Number(p.valorPago) > 0 && p.status === 'ABERTA' && <small>pago {money(p.valorPago)}</small>}</td>
        <td>{p.status === 'ABERTA' ? <strong>{money(p.saldo)}</strong> : '—'}</td>
        <td><Situacao s={p.situacao} />{p.pagoEm && <small>em {date(p.pagoEm)}</small>}</td>
        <td className="row-actions">
          {p.status === 'ABERTA' && canAction('contas_receber_receber') && <button className="link" data-ajuda="contas-receber" onClick={() => setReceber(p)}>Receber</button>}
          {Number(p.valorPago) > 0 || p.status === 'PAGA' ? <button className="link" onClick={() => setHistorico(p)}>Recebimentos</button> : null}
          {zap && <a className="link" href={zap} target="_blank" rel="noreferrer noopener">Lembrar pelo WhatsApp</a>}
        </td>
      </tr>; })}
    </tbody></table></div> : <Empty>{filtro === 'VENCIDAS' ? 'Nenhuma parcela vencida.' : 'Nenhuma parcela encontrada.'}</Empty>}
      <Paginacao page={pagina} data={q.data?.data} onChange={setPagina} /></section>
    {receber && <Receber parcela={receber} onClose={() => setReceber(null)} onFeito={refresh} />}
    {historico && <Recebimentos parcela={historico} onClose={() => setHistorico(null)} onFeito={refresh} />}
  </>;
}

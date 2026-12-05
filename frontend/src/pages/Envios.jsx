import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { api } from '../services/api';
import { Loading, Failure, Empty } from '../components/State';
import Modal from '../components/Modal';
import Abas from '../components/Abas';
import Paginacao from '../components/Paginacao';
import { useAuth } from '../contexts/AuthContext';
import { useDebounce } from '../hooks/useDebounce';
import { date, money, today } from '../utils/format';
import { linkWhatsapp, preencher } from '../utils/whatsapp';
import { agoraLocal, comFusoDaLoja, dataHora, diasParado, erroCodigo, linkPublico, normalizarCodigo, rotuloSituacao, SITUACOES, SITUACOES_MOVIMENTACAO } from '../utils/rastreio';

const Situacao = ({ s }) => <span className={`badge ${SITUACOES[s]?.badge ?? ''}`}>{rotuloSituacao(s)}</span>;
const TEXTO_WHATSAPP_PADRAO = 'Olá, {nome}! A sua encomenda ({produto}) já foi enviada. Código de rastreio: {codigo_rastreio}. Acompanhe aqui: {link_rastreio}. Qualquer dúvida, estamos à disposição. {loja}';

function NovoEnvio({ vendaInicial, onClose, onCriado }) {
  const vendas = useQuery({ queryKey: ['vendas'], queryFn: () => api.get('/vendas') });
  const [form, setForm] = useState({ vendaId: vendaInicial ?? '', destinatario: '', transportadora: 'CORREIOS', codigoRastreio: '', dataPostagem: '', valorFrete: '', observacoes: '' });
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const disponiveis = (vendas.data?.data ?? []).filter((v) => v.status === 'FINALIZADA');
  const venda = disponiveis.find((v) => v.id === form.vendaId);
  const erro = erroCodigo(form.transportadora, form.codigoRastreio);
  const save = useMutation({
    mutationFn: () => api.post('/envios', { ...form, codigoRastreio: normalizarCodigo(form.codigoRastreio) || null, dataPostagem: form.dataPostagem || null,
      destinatario: form.destinatario.trim() || null, valorFrete: form.valorFrete === '' ? null : Number(form.valorFrete), observacoes: form.observacoes.trim() || null }),
    onSuccess: (r) => onCriado(r.data)
  });
  return <Modal title="Novo envio" onClose={onClose}>
    <form className="form-grid" onSubmit={(e) => { e.preventDefault(); if (!erro) save.mutate(); }}>
      <label className="full">Venda<select required value={form.vendaId} onChange={set('vendaId')}><option value="">{vendas.isPending ? 'Carregando…' : 'Selecione a venda'}</option>{disponiveis.map((v) => <option key={v.id} value={v.id}>#{v.numeroVenda} · {v.cliente} · {date(v.dataVenda)}</option>)}</select></label>
      <label className="full">Destinatário<input value={form.destinatario} onChange={set('destinatario')} maxLength={150} placeholder={venda ? `${venda.cliente} (vazio = nome do cliente)` : 'Vazio = nome do cliente'} /></label>
      <label>Transportadora<select value={form.transportadora} onChange={set('transportadora')}><option value="CORREIOS">Correios</option><option value="OUTRA">Outra</option></select></label>
      <label>Código de rastreio<input value={form.codigoRastreio} onChange={set('codigoRastreio')} maxLength={40} placeholder="Pode ficar vazio" aria-invalid={Boolean(erro)} /></label>
      <label>Data de postagem<input type="date" max={today()} value={form.dataPostagem} onChange={set('dataPostagem')} /></label>
      <label>Frete (R$)<input type="number" min="0" step="0.01" value={form.valorFrete} onChange={set('valorFrete')} /></label>
      <label className="full">Observações (só a loja vê)<input value={form.observacoes} onChange={set('observacoes')} maxLength={2000} /></label>
      {erro && <p className="error full">{erro}</p>}
      <p className="hint full">O código pode entrar depois. Com a data de postagem, o envio já fica como "Postado".</p>
      {save.isError && <p className="error full" role="alert">{save.error.message}</p>}
      <footer><button type="button" className="secondary" onClick={onClose}>Fechar</button><button disabled={save.isPending || !form.vendaId || Boolean(erro)}>{save.isPending ? 'Salvando…' : 'Cadastrar envio'}</button></footer>
    </form>
  </Modal>;
}

function EditarEnvio({ envio, onSalvo, onCancelar }) {
  const [form, setForm] = useState({ destinatario: envio.destinatario, transportadora: envio.transportadora, codigoRastreio: envio.codigoRastreio ?? '', dataPostagem: envio.dataPostagem ?? '', valorFrete: envio.valorFrete ?? 0, observacoes: envio.observacoes ?? '' });
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const erro = erroCodigo(form.transportadora, form.codigoRastreio);
  const save = useMutation({
    mutationFn: () => api.put(`/envios/${envio.id}`, { ...form, codigoRastreio: normalizarCodigo(form.codigoRastreio) || null, dataPostagem: form.dataPostagem || null, valorFrete: Number(form.valorFrete) || 0, observacoes: form.observacoes.trim() || null }),
    onSuccess: (r) => onSalvo(r.data)
  });
  return <form className="form-grid" onSubmit={(e) => { e.preventDefault(); if (!erro) save.mutate(); }}>
    <label className="full">Destinatário<input required value={form.destinatario} onChange={set('destinatario')} maxLength={150} /></label>
    <label>Transportadora<select value={form.transportadora} onChange={set('transportadora')}><option value="CORREIOS">Correios</option><option value="OUTRA">Outra</option></select></label>
    <label>Código de rastreio<input value={form.codigoRastreio} onChange={set('codigoRastreio')} maxLength={40} aria-invalid={Boolean(erro)} /></label>
    <label>Data de postagem<input type="date" max={today()} value={form.dataPostagem} onChange={set('dataPostagem')} /></label>
    <label>Frete (R$)<input type="number" min="0" step="0.01" value={form.valorFrete} onChange={set('valorFrete')} /></label>
    <label className="full">Observações (só a loja vê)<input value={form.observacoes} onChange={set('observacoes')} maxLength={2000} /></label>
    {erro && <p className="error full">{erro}</p>}
    {save.isError && <p className="error full" role="alert">{save.error.message}</p>}
    <footer><button type="button" className="secondary" onClick={onCancelar}>Voltar</button><button disabled={save.isPending || Boolean(erro)}>{save.isPending ? 'Salvando…' : 'Salvar'}</button></footer>
  </form>;
}

function RegistrarMovimentacao({ envio, onSalvo }) {
  const [form, setForm] = useState({ situacao: '', descricao: '', local: '', dataHora: agoraLocal() });
  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });
  const save = useMutation({
    mutationFn: () => api.post(`/envios/${envio.id}/eventos`, { situacao: form.situacao || null, descricao: form.descricao.trim() || null, local: form.local.trim() || null, dataHora: comFusoDaLoja(form.dataHora) }),
    onSuccess: (r) => { setForm({ situacao: '', descricao: '', local: '', dataHora: agoraLocal() }); onSalvo(r.data); }
  });
  return <form className="form-grid movimentacao" data-ajuda="envios-movimentacao" onSubmit={(e) => { e.preventDefault(); save.mutate(); }}>
    <h3 className="full">Registrar movimentação</h3>
    <label>Situação<select value={form.situacao} onChange={set('situacao')}><option value="">Sem mudar a situação</option>{SITUACOES_MOVIMENTACAO.map((s) => <option key={s} value={s}>{rotuloSituacao(s)}</option>)}</select></label>
    <label>Data e hora<input type="datetime-local" required value={form.dataHora} max={agoraLocal()} onChange={set('dataHora')} /></label>
    <label className="full">O que aconteceu (como aparece nos Correios)<input value={form.descricao} onChange={set('descricao')} maxLength={255} placeholder={form.situacao ? 'Vazio = texto padrão da situação' : 'Ex.: Objeto em transferência'} /></label>
    <label className="full">Local (cidade/UF)<input value={form.local} onChange={set('local')} maxLength={120} placeholder="Ex.: Vitória/ES" /></label>
    {save.isError && <p className="error full" role="alert">{save.error.message}</p>}
    <footer><button disabled={save.isPending || (!form.situacao && !form.descricao.trim())}>{save.isPending ? 'Salvando…' : 'Registrar'}</button></footer>
  </form>;
}

function DetalheEnvio({ id, onClose, onMudou }) {
  const { canAction } = useAuth();
  const queryClient = useQueryClient();
  const q = useQuery({ queryKey: ['envios', id], queryFn: () => api.get(`/envios/${id}`) });
  const botao = useQuery({ queryKey: ['mensagens', 'botao', 'ENVIO_ENCOMENDA'], queryFn: () => api.get('/mensagens/botao/ENVIO_ENCOMENDA'), staleTime: 60000 });
  const [editando, setEditando] = useState(false);
  const [copiado, setCopiado] = useState(null);
  const atualizar = (dados) => { queryClient.setQueryData(['envios', id], { data: dados }); onMudou(); };
  const novoLink = useMutation({ mutationFn: () => api.post(`/envios/${id}/novo-link`), onSuccess: (r) => atualizar(r.data) });
  const cancelar = useMutation({ mutationFn: (motivo) => api.post(`/envios/${id}/cancelar`, { motivo }), onSuccess: (r) => atualizar(r.data) });
  const e = q.data?.data;
  const copiar = async (texto, qual) => { try { await navigator.clipboard.writeText(texto); setCopiado(qual); } catch { window.prompt('Copie o texto:', texto); } };
  if (!e) return <Modal title="Envio" onClose={onClose}>{q.isError ? <Failure error={q.error} /> : <Loading />}</Modal>;
  const link = linkPublico(e.token);
  const modelo = botao.isSuccess ? (botao.data.data.texto ?? '') : TEXTO_WHATSAPP_PADRAO;
  const mensagem = modelo && link ? preencher(modelo, { nome: e.destinatario.split(' ')[0], loja: 'Tapetes Kalke', produto: e.produtos, codigo_rastreio: e.codigoRastreio ?? 'ainda não informado', link_rastreio: link }) : '';
  const whatsapp = link ? linkWhatsapp(e.telefone, mensagem) : null;
  const podeAtualizar = canAction('envios_atualizar');
  const pedirCancelamento = () => { const motivo = window.prompt('Motivo do cancelamento do envio:'); if (motivo?.trim()) cancelar.mutate(motivo.trim()); };
  return <Modal title={`Envio da venda #${e.numeroVenda}`} onClose={onClose}>
    <div className="envio-detalhe">
      <dl className="dados-envio">
        <div><dt>Situação</dt><dd><Situacao s={e.situacao} /></dd></div>
        <div><dt>Destinatário</dt><dd>{e.destinatario}{e.destinatario !== e.cliente && <small> (cliente: {e.cliente})</small>}</dd></div>
        <div><dt>Transportadora</dt><dd>{e.transportadora === 'CORREIOS' ? 'Correios' : 'Outra'}</dd></div>
        <div><dt>Código</dt><dd>{e.codigoRastreio ? <>{e.codigoRastreio} <button type="button" className="link" onClick={() => copiar(e.codigoRastreio, 'codigo')}>{copiado === 'codigo' ? 'Copiado!' : 'Copiar'}</button></> : 'Ainda não informado'}</dd></div>
        <div><dt>Postagem</dt><dd>{date(e.dataPostagem)}</dd></div>
        {e.dataEntrega && <div><dt>Entrega</dt><dd>{dataHora(e.dataEntrega)}</dd></div>}
        <div><dt>Produtos</dt><dd>{e.produtos || '—'}</dd></div>
        <div><dt>Frete</dt><dd>{money(e.valorFrete)}</dd></div>
        {e.observacoes && <div><dt>Observações</dt><dd>{e.observacoes}</dd></div>}
        {e.motivoCancelamento && <div><dt>Motivo do cancelamento</dt><dd>{e.motivoCancelamento}</dd></div>}
      </dl>
      <div className="acoes-envio">
        {e.linkCorreios && <a className="button secondary" href={e.linkCorreios} target="_blank" rel="noreferrer noopener" data-ajuda="envios-correios">Abrir nos Correios</a>}
        {link && <button type="button" className="secondary" onClick={() => copiar(link, 'link')}>{copiado === 'link' ? 'Link copiado!' : 'Copiar link de rastreio'}</button>}
        {whatsapp && <a className="button secondary" href={whatsapp} target="_blank" rel="noreferrer noopener">Enviar link pelo WhatsApp</a>}
        {link && !whatsapp && <span className="hint">Cliente sem telefone válido: copie o link e envie.</span>}
        {podeAtualizar && e.situacao !== 'CANCELADO' && !editando && <button type="button" className="secondary" onClick={() => setEditando(true)}>Editar dados</button>}
        {podeAtualizar && link && <button type="button" className="link" disabled={novoLink.isPending} onClick={() => { if (window.confirm('Gerar um link novo? O link enviado antes deixa de abrir.')) novoLink.mutate(); }}>Gerar link novo</button>}
        {canAction('envios_cancelar') && !e.finalizado && <button type="button" className="link danger" disabled={cancelar.isPending} onClick={pedirCancelamento}>Cancelar envio</button>}
      </div>
      {(novoLink.isError || cancelar.isError) && <p className="error" role="alert">{(novoLink.error ?? cancelar.error).message}</p>}
      {e.linkCorreios && <p className="hint">"Abrir nos Correios" mostra a página oficial com o código preenchido; lá, confirme a verificação e copie aqui as movimentações novas.</p>}
      {editando && <EditarEnvio envio={e} onSalvo={(d) => { setEditando(false); atualizar(d); }} onCancelar={() => setEditando(false)} />}
      {podeAtualizar && !e.finalizado && !editando && <RegistrarMovimentacao envio={e} onSalvo={atualizar} />}
      <h3>Linha do tempo</h3>
      {e.eventos.length ? <ol className="linha-tempo">{e.eventos.map((ev) => <li key={ev.id}>
        <time>{dataHora(ev.dataHora)}</time>
        <div><strong>{ev.descricao}</strong>{ev.situacao && <> <Situacao s={ev.situacao} /></>}{ev.local && <small>{ev.local}</small>}</div>
      </li>)}</ol> : <Empty>Nenhuma movimentação ainda.</Empty>}
    </div>
  </Modal>;
}

// Envios por transportadora com rastreio manual: a loja registra o código, a postagem e cada movimentação.
export default function Envios() {
  const { canAction } = useAuth();
  const queryClient = useQueryClient();
  const [params, setParams] = useSearchParams();
  const vendaParam = params.get('venda');
  const [novo, setNovo] = useState(Boolean(vendaParam));
  const [aberto, setAberto] = useState(null);
  const [aba, setAba] = useState('andamento');
  const [situacao, setSituacao] = useState('');
  const [busca, setBusca] = useState('');
  const [pagina, setPagina] = useState(0);
  const termo = useDebounce(busca.trim());
  const q = useQuery({ queryKey: ['envios', aba, situacao, termo, pagina], placeholderData: keepPreviousData,
    queryFn: () => api.get('/envios', { params: { concluidos: aba === 'concluidos', situacao: situacao || undefined, search: termo || undefined, page: pagina, size: 50 } }) });
  const refresh = () => queryClient.invalidateQueries({ queryKey: ['envios'] });
  const rows = q.data?.data?.content ?? [];
  const fecharNovo = () => { setNovo(false); if (vendaParam) setParams({}, { replace: true }); };
  const situacoesDaAba = Object.keys(SITUACOES).filter((s) => (aba === 'concluidos') === ['ENTREGUE', 'DEVOLVIDO', 'CANCELADO'].includes(s));
  return <>
    <section className="page-heading"><div><h1>Envios</h1><p>Rastreio dos tapetes enviados pelos Correios ou outra transportadora. As movimentações são registradas à mão.</p></div>
      {canAction('envios_criar') && <button data-ajuda="envios-novo" onClick={() => setNovo(true)}>Novo envio</button>}</section>
    <Abas ajuda="envios-abas" abas={[{ id: 'andamento', rotulo: 'Em andamento' }, { id: 'concluidos', rotulo: 'Concluídos' }]} ativa={aba} onChange={(a) => { setAba(a); setSituacao(''); setPagina(0); }} />
    <section className="panel filters">
      <input className="grow" aria-label="Buscar envio" placeholder="Buscar por destinatário, código ou nº da venda" value={busca} onChange={(e) => { setBusca(e.target.value); setPagina(0); }} />
      <select aria-label="Situação" value={situacao} onChange={(e) => { setSituacao(e.target.value); setPagina(0); }}><option value="">Todas as situações</option>{situacoesDaAba.map((s) => <option key={s} value={s}>{rotuloSituacao(s)}</option>)}</select>
    </section>
    <section className="panel">{q.isPending ? <Loading /> : q.isError ? <Failure error={q.error} /> : rows.length ? <div className="table-wrap"><table><thead><tr>
      <th>Destinatário</th><th>Venda</th><th>Código</th><th>Postagem</th><th>Situação</th><th>Última movimentação</th><th></th></tr></thead><tbody>
      {rows.map((e) => <tr key={e.id}>
        <td>{e.destinatario}</td><td>#{e.numeroVenda}</td><td>{e.codigoRastreio ?? <span className="hint">sem código</span>}<small>{e.transportadora === 'CORREIOS' ? 'Correios' : 'Outra'}</small></td>
        <td>{date(e.dataPostagem)}</td><td><Situacao s={e.situacao} /></td>
        <td>{e.ultimaDescricao ?? '—'}{e.ultimaMovimentacaoEm && <small>{dataHora(e.ultimaMovimentacaoEm)}{!e.finalizado && ` · ${diasParado(e.ultimaMovimentacaoEm)}`}</small>}</td>
        <td className="row-actions"><button className="link" onClick={() => setAberto(e.id)}>Detalhes</button>{e.linkCorreios && <a className="link" href={e.linkCorreios} target="_blank" rel="noreferrer noopener">Abrir nos Correios</a>}</td>
      </tr>)}
    </tbody></table></div> : <Empty>{aba === 'andamento' ? 'Nenhum envio em andamento.' : 'Nenhum envio concluído.'}</Empty>}
      <Paginacao page={pagina} data={q.data?.data} onChange={setPagina} /></section>
    {novo && <NovoEnvio vendaInicial={vendaParam} onClose={fecharNovo} onCriado={(d) => { fecharNovo(); refresh(); setAberto(d.id); }} />}
    {aberto && <DetalheEnvio id={aberto} onClose={() => setAberto(null)} onMudou={refresh} />}
  </>;
}

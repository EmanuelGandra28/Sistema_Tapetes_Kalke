import {useState} from 'react';
import {useForm} from 'react-hook-form';
import {keepPreviousData, useMutation, useQuery, useQueryClient} from '@tanstack/react-query';
import {useDebounce} from '../hooks/useDebounce';
import {api} from '../services/api';
import {Loading, Failure, Empty} from '../components/State';
import Modal from '../components/Modal';
import Paginacao from '../components/Paginacao';
import AutorizacaoModal from '../components/AutorizacaoModal';
import HistoricoClienteModal from '../components/HistoricoClienteModal';
import {useExportar} from '../hooks/useExportar';
import {useAuth} from '../contexts/AuthContext';
import {date, money} from '../utils/format';
import {linkWhatsapp, MENSAGEM_REATIVACAO_PADRAO, preencher} from '../utils/whatsapp';

const defaults = {
    nome: '',
    telefone: '',
    email: '',
    razaoSocial: '',
    cnpj: '',
    endereco: '',
    bairro: '',
    cidade: '',
    cep: '',
    dataNascimento: '',
    observacoes: '',
    statusCadastral: 'ATIVO',
    limiteCredito: ''
};
const toForm = (c) => Object.fromEntries(Object.keys(defaults).map((k) => [k, c[k] ?? defaults[k]]));
// Campos vazios vão como null (data vazia não é uma data válida para o servidor).
const toPayload = (d) => Object.fromEntries(Object.entries(d).map(([k, v]) => [k, typeof v === 'string' && !v.trim() ? null : v]));

export default function Clientes() {
    const [editing, setEditing] = useState(null); // null = fechado, {} = novo, cliente = edição
    const [historico, setHistorico] = useState(null);
    const exportar = useExportar();
    const [search, setSearch] = useState('');
    const [pagina, setPagina] = useState(0);
    const [autorizando, setAutorizando] = useState(null);
    const termo = useDebounce(search.trim());
    const {canAction} = useAuth();
    const queryClient = useQueryClient();
    const q = useQuery({
        queryKey: ['clientes', termo, pagina],
        queryFn: () => api.get('/clientes', {params: {search: termo, page: pagina, size: 24}}),
        placeholderData: keepPreviousData
    });
    // Texto do botão de WhatsApp vem do modelo editável em Configurações → Mensagens (desativado = abre a conversa em branco).
    const botao = useQuery({queryKey: ['mensagens', 'botao'], queryFn: () => api.get('/mensagens/botao-whatsapp'), staleTime: 60000});
    const modeloBotao = botao.isSuccess ? (botao.data.data.texto ?? '') : MENSAGEM_REATIVACAO_PADRAO;
    const consentimentos = useQuery({queryKey: ['clientes', 'consentimentos'], queryFn: () => api.get('/clientes/consentimentos'), enabled: canAction('clientes_consentimento')});
    const autorizados = new Set(consentimentos.data?.data ?? []);
    const revogar = useMutation({mutationFn: (id) => api.delete(`/clientes/${id}/consentimento`), onSuccess: () => queryClient.invalidateQueries({queryKey: ['clientes']})});
    const form = useForm({defaultValues: defaults});
    const refresh = () => {
        queryClient.invalidateQueries({queryKey: ['clientes']});
        queryClient.invalidateQueries({queryKey: ['/clientes']});
        queryClient.invalidateQueries({queryKey: ['dashboard']});
    };
    const open = (c) => {
        form.reset(c?.id ? toForm(c) : defaults);
        setEditing(c ?? {});
    };
    const close = () => setEditing(null);
    const save = useMutation({
        mutationFn: (data) => editing?.id ? api.put(`/clientes/${editing.id}`, toPayload(data)) : api.post('/clientes', toPayload(data)),
        onSuccess: () => {
            close();
            refresh();
        }
    });
    const remove = useMutation({mutationFn: (id) => api.delete(`/clientes/${id}`), onSuccess: refresh});
    const excluir = (c) => {
        if (window.confirm(`Excluir o cliente "${c.nome}"? O histórico de vendas é mantido.`)) remove.mutate(c.id);
    };
    // Cabeçalho e busca ficam sempre montados; só a lista mostra carregando/erro (senão o campo perde o foco a cada letra).
    const rows = q.data?.data?.content ?? [];
    return <>
        <section className="page-heading">
            <div><h1>Clientes</h1><p>Cadastros e acompanhamento de relacionamento.</p></div>
            <div className="row-actions"><button type="button" className="secondary" onClick={() => exportar('/clientes/exportar', {}, 'clientes')}>Exportar Excel</button>
            {canAction('clientes_criar') && <button data-ajuda="clientes-novo" onClick={() => open(null)}>Novo cliente</button>}</div></section>
        <input data-ajuda="clientes-busca" className="search" placeholder="Buscar por nome, telefone ou cidade" value={search}
               onChange={(e) => { setSearch(e.target.value); setPagina(0); }}/>
        {remove.isError && <p className="error">{remove.error.message}</p>}
        {q.isPending ? <Loading/> : q.isError ? <Failure error={q.error}/> :
        <section className="card-grid">{rows.length ? rows.map((c) => <article className="customer-card" key={c.id}>
            <div><h2>{c.nome}</h2><span
                className={`badge ${c.classificacao.toLowerCase()}`}>{c.classificacao.replace('_', ' ')}</span></div>
            <p>{c.telefone} · {c.cidade ?? 'Cidade não informada'}</p><p>Última compra: {date(c.ultimaCompra)}</p>
            <strong>{money(c.totalCompras)}</strong>{(['ATENCAO_INATIVO', 'INATIVO'].includes(c.classificacao)) && (() => {
                // Só com 2 meses ou mais sem comprar; o link leva o 55 do Brasil e uma mensagem pronta com o nome do cliente.
                const link = linkWhatsapp(c.telefone, preencher(modeloBotao, {nome: c.nome.split(' ')[0], loja: 'Tapetes Kalke'}));
                return link ? <a className="whatsapp" href={link} target="_blank" rel="noreferrer">Chamar no WhatsApp</a>
                    : <span className="whatsapp disabled" title="Cliente sem telefone válido">Chamar no WhatsApp</span>;
            })()}
            {canAction('clientes_consentimento') && <div className="consentimento">{autorizados.has(c.id)
                ? <><span className="badge faixa-boa">Autorizou mensagens</span> <button className="link danger" disabled={revogar.isPending} onClick={() => window.confirm(`Revogar a autorização de ${c.nome}? Ele deixa de receber campanhas.`) && revogar.mutate(c.id)}>Revogar autorização</button></>
                : <button className="link" onClick={() => setAutorizando(c)}>Registrar autorização de WhatsApp</button>}</div>}
            <div className="row-actions">
                <button className="link" onClick={() => setHistorico(c)}>Histórico</button>
                {canAction('clientes_editar') && <button className="link" onClick={() => open(c)}>Editar</button>}
                {canAction('clientes_excluir') && <button className="link danger" onClick={() => excluir(c)} disabled={remove.isPending}>Excluir</button>}
            </div>
        </article>) : <Empty/>}</section>}
        <Paginacao page={pagina} data={q.data?.data} onChange={setPagina}/>
        {autorizando && <AutorizacaoModal cliente={autorizando} onClose={() => setAutorizando(null)} onDone={() => queryClient.invalidateQueries({queryKey: ['clientes']})}/>}
        {historico && <HistoricoClienteModal cliente={historico} onClose={() => setHistorico(null)}/>}
        {editing !== null && <Modal title={editing.id ? 'Editar cliente' : 'Novo cliente'} onClose={close}>
            <form className="form-grid" onSubmit={form.handleSubmit((data) => save.mutate(data))}>
                <label>Nome<input required maxLength="150" {...form.register('nome')}/></label>
                <label>Telefone<input required maxLength="20" {...form.register('telefone')}/></label>
                <label>E-mail<input type="email" {...form.register('email')}/></label>
                <label>Data de nascimento<input type="date" {...form.register('dataNascimento')}/></label>
                <label className="full">Endereço<input {...form.register('endereco')}/></label>
                <label>Bairro<input {...form.register('bairro')}/></label>
                <label>Cidade<input {...form.register('cidade')}/></label>
                <label>CEP<input maxLength="10" {...form.register('cep')}/></label>
                <label>Status<select {...form.register('statusCadastral')}>
                    <option value="ATIVO">Ativo</option>
                    <option value="INATIVO">Inativo</option>
                </select></label>
                <label>Razão social<input maxLength="180" {...form.register('razaoSocial')}/></label>
                <label>CNPJ<input maxLength="18" {...form.register('cnpj')}/></label>
                <label>Limite do crediário (R$)<input type="number" min="0" step="0.01" placeholder="Vazio = sem limite" {...form.register('limiteCredito')}/></label>
                <label className="full">Observações<input {...form.register('observacoes')}/></label>
                {save.isError && <p className="error full">{save.error.message}</p>}
                <footer>
                    <button type="button" className="secondary" onClick={close}>Fechar</button>
                    <button disabled={save.isPending}>{save.isPending ? 'Salvando…' : 'Salvar'}</button>
                </footer>
            </form>
        </Modal>}</>;
}

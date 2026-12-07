import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Bell } from 'lucide-react';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { ehGestor } from '../services/permissoes';
import Modal from './Modal';
import { Loading, Failure } from './State';
import { dataHora } from '../utils/seguranca';

const useResumo = (ativo) => useQuery({ queryKey: ['seguranca', 'resumo'], queryFn: () => api.get('/seguranca/eventos/resumo'), enabled: ativo, refetchInterval: 120_000 });

// Lista dos avisos de segurança com "Fui eu / ok" (o aviso sai da lista, mas continua no histórico).
function ListaAvisos({ onClose }) {
  const queryClient = useQueryClient();
  const [historico, setHistorico] = useState(false);
  const q = useQuery({ queryKey: ['seguranca', 'eventos', historico], queryFn: () => api.get('/seguranca/eventos', { params: { pendentes: !historico } }) });
  const atualizar = () => queryClient.invalidateQueries({ queryKey: ['seguranca'] });
  const ok = useMutation({ mutationFn: (id) => api.post(`/seguranca/eventos/${id}/ok`), onSuccess: atualizar });
  const todos = useMutation({ mutationFn: () => api.post('/seguranca/eventos/ok-todos'), onSuccess: atualizar });
  return <Modal title="Avisos de segurança" onClose={onClose}>
    <p className="muted">Entradas e mudanças que merecem atenção. Se foi você (ou alguém da loja), clique em “Fui eu / ok”. Se não reconhece, troque a senha da pessoa em Configurações &gt; Usuários e ligue a verificação em duas etapas.</p>
    <div className="row-actions"><button type="button" className="secondary" onClick={() => setHistorico(!historico)}>{historico ? 'Só os pendentes' : 'Ver histórico'}</button>
      {!historico && <button type="button" className="secondary" disabled={todos.isPending} onClick={() => todos.mutate()}>Marcar todos como ok</button>}</div>
    {q.isPending ? <Loading /> : q.isError ? <Failure error={q.error} /> : q.data.data.length === 0 ? <p>Nenhum aviso {historico ? 'registrado' : 'pendente'}.</p> :
      <div className="table-wrap"><table><thead><tr><th>Quando</th><th>O que houve</th><th>Usuário</th><th>De onde</th><th></th></tr></thead>
        <tbody>{q.data.data.map((e) => <tr key={e.id}><td>{dataHora(e.criadoEm)}</td><td>{e.descricao}{e.detalhe && <small className="muted"> · {e.detalhe}</small>}</td>
          <td>{e.email ?? '—'}</td><td>{e.ip}<br /><small className="muted">{e.navegador}</small></td>
          <td>{e.vistoEm ? <small className="muted">ok em {dataHora(e.vistoEm)}</small> : <button type="button" className="link" disabled={ok.isPending} onClick={() => ok.mutate(e.id)}>Fui eu / ok</button>}</td></tr>)}</tbody></table></div>}
    {(ok.error ?? todos.error) && <p className="error">{(ok.error ?? todos.error).message}</p>}
  </Modal>;
}

// Sininho no topo (só Dono/Administrador), com a quantidade de avisos pendentes.
export function SinoSeguranca() {
  const { user } = useAuth();
  const gestor = ehGestor(user?.cargo);
  const [aberto, setAberto] = useState(false);
  const r = useResumo(gestor);
  if (!gestor) return null;
  const n = r.data?.data?.pendentes ?? 0;
  return <>
    <button type="button" className="novidades-botao no-print" onClick={() => setAberto(true)} aria-label={`Avisos de segurança${n ? `: ${n} pendente(s)` : ''}`} title="Avisos de segurança">
      <Bell size={16} />{n > 0 && <b className="sino-contador">{n > 99 ? '99+' : n}</b>}</button>
    {aberto && <ListaAvisos onClose={() => setAberto(false)} />}
  </>;
}

// Aviso no Dashboard quando há algo pendente.
export function AvisoSegurancaDashboard() {
  const { user } = useAuth();
  const gestor = ehGestor(user?.cargo);
  const [aberto, setAberto] = useState(false);
  const r = useResumo(gestor);
  const n = r.data?.data?.pendentes ?? 0;
  if (!gestor || n === 0) return null;
  return <section className="panel aviso-seguranca" data-ajuda="dashboard-seguranca">
    <h2><Bell size={18} /> Avisos de segurança</h2>
    <p>{n === 1 ? 'Há 1 aviso' : `Há ${n} avisos`} de acesso para conferir (senha errada repetida, entrada de aparelho novo, mudança de senha ou da verificação em duas etapas).</p>
    <button type="button" onClick={() => setAberto(true)}>Conferir</button>
    {aberto && <ListaAvisos onClose={() => setAberto(false)} />}
  </section>;
}

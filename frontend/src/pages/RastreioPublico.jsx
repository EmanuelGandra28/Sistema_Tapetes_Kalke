import { useEffect, useState } from 'react';
import { useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { api } from '../services/api';
import Logo from '../components/Logo';
import { date } from '../utils/format';
import { dataHora, rotuloSituacao, SITUACOES } from '../utils/rastreio';

// O GitHub Pages não deixa mandar cabeçalhos próprios: as meta tags pedem para buscadores não indexarem e para o link não vazar como referência.
function useMetaPrivada() {
  useEffect(() => {
    const tags = [['robots', 'noindex, nofollow'], ['referrer', 'no-referrer']].map(([name, content]) => {
      const m = document.createElement('meta'); m.name = name; m.content = content; document.head.appendChild(m); return m;
    });
    const tituloAntes = document.title;
    document.title = 'Acompanhe sua encomenda';
    return () => { tags.forEach((m) => m.remove()); document.title = tituloAntes; };
  }, []);
}

// Página pública do rastreio (sem login): o cliente abre pelo link que a loja enviou.
export default function RastreioPublico() {
  const { token } = useParams();
  useMetaPrivada();
  const [copiado, setCopiado] = useState(false);
  const q = useQuery({ queryKey: ['rastreio-publico', token], queryFn: () => api.get(`/publico/rastreio/${encodeURIComponent(token)}`), retry: (n, erro) => !erro?.errorCode && n < 3, retryDelay: 5000 });
  const r = q.data?.data;
  const copiar = async () => { try { await navigator.clipboard.writeText(r.codigoRastreio); setCopiado(true); } catch { /* sem permissão: o código fica visível para copiar à mão */ } };
  return <main className="rastreio-publico">
    <header><Logo /></header>
    {q.isPending ? <p className="state" role="status">Buscando sua encomenda… Na primeira vez pode levar até 1 minuto.</p>
    : q.isError ? <section className="panel">{q.error?.errorCode === 'LINK_INVALIDO'
      ? <><h1>Link inválido ou expirado</h1><p>Fale com a loja para receber um link novo.</p></>
      : <><h1>Não foi possível consultar agora</h1><p>Tente de novo em alguns minutos.</p></>}</section>
    : <section className="panel">
      <h1>{r.nome ? `Olá, ${r.nome}!` : 'Olá!'}</h1>
      <p>Pedido nº {r.numeroVenda}{r.cidade ? ` · entrega em ${r.cidade}` : ''}</p>
      <p className="situacao-atual"><span className={`badge ${SITUACOES[r.situacao]?.badge ?? ''}`}>{rotuloSituacao(r.situacao)}</span></p>
      <dl className="dados-envio">
        <div><dt>Transportadora</dt><dd>{r.transportadora === 'CORREIOS' ? 'Correios' : 'Transportadora'}</dd></div>
        {r.codigoRastreio && <div><dt>Código de rastreio</dt><dd>{r.codigoRastreio} <button type="button" className="link" onClick={copiar}>{copiado ? 'Copiado!' : 'Copiar'}</button></dd></div>}
        {r.dataPostagem && <div><dt>Postado em</dt><dd>{date(r.dataPostagem)}</dd></div>}
        {r.dataEntrega && <div><dt>Entregue em</dt><dd>{dataHora(r.dataEntrega)}</dd></div>}
      </dl>
      {r.linkCorreios && <p><a className="button" href={r.linkCorreios} target="_blank" rel="noreferrer noopener">Ver no site dos Correios</a></p>}
      <h2>Movimentações</h2>
      {r.eventos.length ? <ol className="linha-tempo">{r.eventos.map((ev, i) => <li key={`${ev.dataHora}-${i}`}>
        <time>{dataHora(ev.dataHora)}</time><div><strong>{ev.descricao}</strong>{ev.local && <small>{ev.local}</small>}</div>
      </li>)}</ol> : <p className="hint">Ainda não há movimentações. Assim que a encomenda for postada, ela aparece aqui.</p>}
      <p className="hint">As movimentações são atualizadas pela loja{r.linkCorreios ? '; no site dos Correios elas aparecem primeiro' : ''}.</p>
    </section>}
    <footer className="hint">{r?.loja ?? 'Tapetes Kalke'}</footer>
  </main>;
}

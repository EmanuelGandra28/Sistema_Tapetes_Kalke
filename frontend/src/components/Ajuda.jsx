import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { useLocation } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { CircleHelp, X } from 'lucide-react';
import { api } from '../services/api';
import { useAuth } from '../contexts/AuthContext';
import { useNovidadesPendentes } from '../hooks/useNovidadesPendentes';
import { acharAlvo, ajudaDaRota, chaveVisto, passosDoUsuario, posicaoBalao, primeiraVisita } from '../utils/ajuda';

const FOCAVEIS = 'button:not([disabled]), [href], input, select, textarea, [tabindex]:not([tabindex="-1"])';

// Tab e Shift+Tab ficam dentro da janela de ajuda enquanto ela está aberta.
function prenderFoco(e, caixa) {
  if (e.key !== 'Tab' || !caixa) return;
  const itens = [...caixa.querySelectorAll(FOCAVEIS)];
  if (!itens.length) return;
  const primeiro = itens[0], ultimo = itens[itens.length - 1];
  if (e.shiftKey && document.activeElement === primeiro) { e.preventDefault(); ultimo.focus(); }
  else if (!e.shiftKey && document.activeElement === ultimo) { e.preventDefault(); primeiro.focus(); }
}

// Balão do passeio: escurece a tela, destaca o botão/campo de verdade e mostra o passo ao lado dele.
function Balao({ alvoEl, titulo, passo, total, texto, onPular, onVoltar, onProximo, onCompleta, ultimo }) {
  const balaoRef = useRef(null);
  const [rect, setRect] = useState(null);
  const [tam, setTam] = useState({ largura: 320, altura: 180 });

  useEffect(() => {
    alvoEl.scrollIntoView({ block: 'center', inline: 'nearest' });
    const medir = () => { const r = alvoEl.getBoundingClientRect(); setRect({ top: r.top, left: r.left, width: r.width, height: r.height }); };
    medir();
    window.addEventListener('resize', medir);
    window.addEventListener('scroll', medir, true);
    return () => { window.removeEventListener('resize', medir); window.removeEventListener('scroll', medir, true); };
  }, [alvoEl]);

  useLayoutEffect(() => {
    const b = balaoRef.current;
    if (!b) return;
    const novo = { largura: b.offsetWidth, altura: b.offsetHeight };
    if (novo.largura !== tam.largura || novo.altura !== tam.altura) setTam(novo);
  });

  const posicionado = Boolean(rect);
  useEffect(() => { balaoRef.current?.querySelector('[data-principal]')?.focus(); }, [passo, posicionado]);

  if (!rect) return null;
  const pos = posicaoBalao(rect, tam, { largura: window.innerWidth, altura: window.innerHeight });
  const folga = 6;
  return <div className="ajuda-tour no-print">
    <div className="ajuda-tour-fundo" onClick={onPular} />
    <div className="ajuda-destaque" aria-hidden="true" style={{ top: rect.top - folga, left: rect.left - folga, width: rect.width + folga * 2, height: rect.height + folga * 2 }} />
    <div ref={balaoRef} className={`ajuda-balao ${pos.lado}`} role="dialog" aria-modal="true" aria-labelledby="ajuda-balao-titulo" aria-describedby="ajuda-balao-texto"
      style={{ top: pos.top, left: pos.left, '--seta': `${pos.seta}px` }} onKeyDown={(e) => prenderFoco(e, balaoRef.current)}>
      <header><strong id="ajuda-balao-titulo">{titulo}</strong><button type="button" className="ajuda-fechar" onClick={onPular} aria-label="Fechar ajuda"><X size={18} /></button></header>
      <p className="hint" aria-live="polite">Passo {passo + 1} de {total}</p>
      <p id="ajuda-balao-texto" className="ajuda-balao-texto">{texto}</p>
      <div className="ajuda-acoes">
        <button type="button" className="secondary" onClick={onPular}>Pular</button>
        <button type="button" className="secondary" disabled={passo === 0} onClick={onVoltar}>Voltar</button>
        <button type="button" data-principal onClick={onProximo}>{ultimo ? 'Concluir' : 'Próximo'}</button>
      </div>
      <p className="ajuda-balao-rodape"><button type="button" className="link" onClick={onCompleta}>Ver a ajuda completa</button></p>
    </div>
  </div>;
}

// Ajuda da tela atual: botão "?" sempre à mão. Na primeira visita de cada pessoa a uma tela, abre sozinha como um passeio
// passo a passo (com "Pular"): cada passo aponta, com um balão, para o botão ou campo de verdade da tela; se o elemento não
// estiver na tela (ou o cargo não tiver acesso a ele), o passo aparece no painel lateral, como antes. O que já foi visto fica
// guardado na conta do usuário.
export default function Ajuda() {
  const { pathname } = useLocation();
  const { canPage, canAction, user } = useAuth();
  const queryClient = useQueryClient();
  const ajuda = ajudaDaRota(pathname);
  const [aberta, setAberta] = useState(false);
  const [modo, setModo] = useState('guia'); // 'passeio' (um passo por vez) ou 'guia' (tudo de uma vez)
  const [passo, setPasso] = useState(0);
  const [alvoEl, setAlvoEl] = useState(null);
  const focoAnterior = useRef(null);
  const vistos = useQuery({ queryKey: ['vistos'], queryFn: () => api.get('/vistos'), enabled: Boolean(user), staleTime: Infinity });
  const marcar = useMutation({
    mutationFn: (id) => api.post('/vistos', { chave: chaveVisto(id) }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['vistos'] })
  });
  const novidades = useNovidadesPendentes();
  const aguardaNovidades = novidades.carregando || novidades.pendentes.length > 0; // a janela de Novidades vem primeiro
  const permitida = ajuda && canPage(ajuda.pagina);
  const idAjuda = permitida ? ajuda.id : null;
  const jaVisto = vistos.data?.data;
  const passos = permitida ? passosDoUsuario(ajuda, canAction) : [];
  const emPasseio = aberta && modo === 'passeio' && passos.length > 0; // sem passos liberados para o cargo, mostra a ajuda completa
  const alvoDoPasso = emPasseio ? passos[passo]?.alvo : undefined;

  // Mudou de tela: fecha o painel; se for a primeira visita, abre o passeio.
  useEffect(() => {
    setPasso(0);
    if (idAjuda && !aguardaNovidades && primeiraVisita(idAjuda, jaVisto)) { focoAnterior.current = document.activeElement; setModo('passeio'); setAberta(true); } else { setAberta(false); setModo('guia'); }
    // só reage à troca de tela e à chegada da lista de vistos
  }, [idAjuda, Boolean(jaVisto), aguardaNovidades]); // eslint-disable-line react-hooks/exhaustive-deps

  // Procura o elemento do passo atual; a tela pode ainda estar carregando, então tenta de novo por alguns instantes.
  useEffect(() => {
    setAlvoEl(null);
    if (!alvoDoPasso) return undefined;
    let tentativas = 0;
    let timer;
    const procurar = () => {
      const el = acharAlvo(alvoDoPasso);
      if (el) setAlvoEl(el);
      else if (++tentativas < 8) timer = setTimeout(procurar, 150);
    };
    procurar();
    return () => clearTimeout(timer);
  }, [alvoDoPasso, pathname]);

  const fechar = () => {
    setAberta(false);
    if (ajuda && primeiraVisita(ajuda.id, jaVisto)) marcar.mutate(ajuda.id);
    const anterior = focoAnterior.current;
    if (anterior && typeof anterior.focus === 'function' && document.contains(anterior)) anterior.focus();
  };

  // Esc fecha a ajuda, esteja o foco onde estiver.
  useEffect(() => {
    if (!aberta) return undefined;
    const tecla = (e) => { if (e.key === 'Escape') fechar(); };
    document.addEventListener('keydown', tecla);
    return () => document.removeEventListener('keydown', tecla);
  }); // eslint-disable-line react-hooks/exhaustive-deps

  if (!permitida) return null;
  const ultimo = passo >= passos.length - 1;
  const proximo = () => (ultimo ? fechar() : setPasso(passo + 1));
  const voltar = () => setPasso(Math.max(0, passo - 1));
  const abrirGuia = () => { focoAnterior.current = document.activeElement; setModo('guia'); setAberta(true); };

  return <>
    <button type="button" className="ajuda-botao no-print" onClick={abrirGuia} aria-label={`Ajuda da tela ${ajuda.titulo}`} title="Ajuda desta tela"><CircleHelp size={22} /><span>Ajuda</span></button>
    {emPasseio && alvoEl ? <Balao alvoEl={alvoEl} titulo={`Conhecendo: ${ajuda.titulo}`} passo={passo} total={passos.length} texto={passos[passo].texto}
      ultimo={ultimo} onPular={fechar} onVoltar={voltar} onProximo={proximo} onCompleta={() => setModo('guia')} />
    : aberta && <div className="ajuda-fundo no-print" onClick={fechar}>
      <aside className="ajuda-painel" role="dialog" aria-modal="true" aria-label={`Ajuda: ${ajuda.titulo}`} onClick={(e) => e.stopPropagation()} onKeyDown={(e) => prenderFoco(e, e.currentTarget)}>
        <header><h2>{emPasseio ? `Conhecendo: ${ajuda.titulo}` : `Ajuda — ${ajuda.titulo}`}</h2>
          <button type="button" className="ajuda-fechar" onClick={fechar} aria-label="Fechar ajuda" autoFocus><X size={20} /></button></header>
        <p className="ajuda-resumo">{ajuda.resumo}</p>
        {emPasseio ? <section aria-live="polite">
          <p className="hint">Passo {passo + 1} de {passos.length}</p>
          <p className="ajuda-passo">{passos[passo].texto}</p>
          <div className="ajuda-acoes">
            <button type="button" className="secondary" onClick={fechar}>Pular</button>
            <button type="button" className="secondary" disabled={passo === 0} onClick={voltar}>Voltar</button>
            <button type="button" onClick={proximo}>{ultimo ? 'Concluir' : 'Próximo'}</button>
          </div>
          <p><button type="button" className="link" onClick={() => setModo('guia')}>Ver a ajuda completa</button></p>
        </section> : <>
          <h3>Passo a passo</h3>
          <ol>{passos.map((p) => <li key={p.texto}>{p.texto}</li>)}</ol>
          {ajuda.exemplos.length > 0 && <><h3>Exemplo</h3>{ajuda.exemplos.map((e) => <p key={e} className="ajuda-exemplo">{e}</p>)}</>}
          {ajuda.duvidas.length > 0 && <><h3>Dúvidas comuns</h3><dl>{ajuda.duvidas.map((d) => <div key={d.p}><dt>{d.p}</dt><dd>{d.r}</dd></div>)}</dl></>}
        </>}
      </aside>
    </div>}
  </>;
}

import { useEffect, useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import QRCode from 'qrcode';
import { api } from '../services/api';
import { Loading, Failure } from './State';
import { chaveEmGrupos, codigoValido, normalizarCodigo } from '../utils/seguranca';

// Lista dos códigos de recuperação: aparece uma única vez, logo depois de gerar.
function CodigosRecuperacao({ codigos, onFechar }) {
  const [copiado, setCopiado] = useState(false);
  const copiar = async () => { try { await navigator.clipboard.writeText(codigos.join('\n')); setCopiado(true); } catch { setCopiado(false); } };
  return <div className="codigos-recuperacao">
    <p><strong>Guarde estes códigos de recuperação</strong> num lugar seguro (papel na gaveta, gerenciador de senhas). Cada um serve <strong>uma vez</strong> para entrar se você perder o celular. Eles não aparecem de novo.</p>
    <ol>{codigos.map((c) => <li key={c}><code>{c}</code></li>)}</ol>
    <div className="row-actions"><button type="button" className="secondary" onClick={copiar}>{copiado ? 'Copiado!' : 'Copiar códigos'}</button>
      <button type="button" className="secondary" onClick={() => window.print()}>Imprimir</button>
      <button type="button" onClick={onFechar}>Já guardei</button></div>
  </div>;
}

// Meu perfil > Verificação em duas etapas: além da senha, um código de 6 dígitos do app autenticador do celular
// (Google Authenticator, Microsoft Authenticator...). Opcional para todos e recomendada ao Dono/Administrador.
export default function DoisFatores() {
  const queryClient = useQueryClient();
  const q = useQuery({ queryKey: ['2fa'], queryFn: () => api.get('/auth/2fa') });
  const [etapa, setEtapa] = useState(null); // null | 'senha' | 'qr' | 'desligar' | 'novos'
  const [senha, setSenha] = useState('');
  const [codigo, setCodigo] = useState('');
  const [inicio, setInicio] = useState(null);
  const [qr, setQr] = useState(null);
  const [codigos, setCodigos] = useState(null);
  const limpar = () => { setEtapa(null); setSenha(''); setCodigo(''); setInicio(null); setQr(null); };
  const atualizar = () => queryClient.invalidateQueries({ queryKey: ['2fa'] });

  useEffect(() => { if (inicio?.uri) QRCode.toDataURL(inicio.uri, { margin: 1, width: 220 }).then(setQr).catch(() => setQr(null)); }, [inicio]);

  const iniciar = useMutation({ mutationFn: () => api.post('/auth/2fa/iniciar', { senha }), onSuccess: (r) => { setInicio(r.data); setSenha(''); setEtapa('qr'); } });
  const confirmar = useMutation({ mutationFn: () => api.post('/auth/2fa/confirmar', { codigo: normalizarCodigo(codigo) }), onSuccess: (r) => { setCodigos(r.data.codigos); limpar(); atualizar(); } });
  const desligar = useMutation({ mutationFn: () => api.post('/auth/2fa/desativar', { senha, codigo: normalizarCodigo(codigo) }), onSuccess: () => { limpar(); atualizar(); } });
  const novos = useMutation({ mutationFn: () => api.post('/auth/2fa/codigos', { senha, codigo: normalizarCodigo(codigo) }), onSuccess: (r) => { setCodigos(r.data.codigos); limpar(); atualizar(); } });
  const erro = iniciar.error ?? confirmar.error ?? desligar.error ?? novos.error;

  if (q.isPending) return <section className="panel"><h2>Verificação em duas etapas</h2><Loading /></section>;
  if (q.isError) return <section className="panel"><h2>Verificação em duas etapas</h2><Failure error={q.error} /></section>;
  const s = q.data.data;
  const campoCodigo = (rotulo) => <label>{rotulo}<input required inputMode="text" autoComplete="one-time-code" maxLength="12" value={codigo} onChange={(e) => setCodigo(e.target.value)} placeholder="123456" /></label>;
  const campoSenha = <label>Sua senha<input required type="password" autoComplete="current-password" value={senha} onChange={(e) => setSenha(e.target.value)} /></label>;

  return <section className="panel" data-ajuda="dois-fatores"><h2>Verificação em duas etapas {s.ativo ? <span className="badge faixa-boa">Ligada</span> : <span className="badge">Desligada</span>}</h2>
    {codigos && <CodigosRecuperacao codigos={codigos} onFechar={() => setCodigos(null)} />}
    {!s.disponivel && !s.ativo ? <p className="muted">Ainda não disponível: o servidor precisa da variável TOTP_ENCRYPTION_KEY (veja o guia do sistema).</p>
      : s.ativo ? <>
        <p>Ao entrar, além da senha, o sistema pede o código de 6 dígitos do app autenticador do seu celular. Códigos de recuperação restantes: <strong>{s.codigosRestantes}</strong>.</p>
        {s.codigosRestantes <= 2 && <p className="aviso">Restam poucos códigos de recuperação. Gere novos e guarde-os.</p>}
        {etapa === null && <div className="row-actions"><button type="button" className="secondary" onClick={() => setEtapa('novos')}>Gerar novos códigos de recuperação</button>
          <button type="button" className="danger" onClick={() => setEtapa('desligar')}>Desligar</button></div>}
        {(etapa === 'desligar' || etapa === 'novos') && <form className="form-row" onSubmit={(e) => { e.preventDefault(); if (codigoValido(codigo)) (etapa === 'desligar' ? desligar : novos).mutate(); }}>
          {campoSenha}{campoCodigo('Código do app (ou de recuperação)')}
          <button className={etapa === 'desligar' ? 'danger' : undefined} disabled={desligar.isPending || novos.isPending}>{etapa === 'desligar' ? 'Desligar verificação' : 'Gerar novos códigos'}</button>
          <button type="button" className="secondary" onClick={limpar}>Cancelar</button></form>}
      </> : <>
        <p>Proteja sua conta: além da senha, o sistema passa a pedir um código de 6 dígitos que muda a cada 30 segundos no app autenticador do seu celular (Google Authenticator, Microsoft Authenticator ou similar). Quem descobrir sua senha não entra sem o seu celular.</p>
        {s.recomendado && <p className="aviso">Recomendado para o Dono e o Administrador, que têm acesso a tudo.</p>}
        {etapa === null && <button type="button" onClick={() => setEtapa('senha')}>Ligar verificação em duas etapas</button>}
        {etapa === 'senha' && <form className="form-row" onSubmit={(e) => { e.preventDefault(); iniciar.mutate(); }}>{campoSenha}
          <button disabled={iniciar.isPending}>Continuar</button><button type="button" className="secondary" onClick={limpar}>Cancelar</button></form>}
        {etapa === 'qr' && inicio && <div className="dois-fatores-qr">
          <ol>
            <li>Instale um app autenticador no celular (Google Authenticator, Microsoft Authenticator…).</li>
            <li>No app, toque em <strong>+</strong> e leia o QR code abaixo. Sem câmera? Escolha “inserir chave” e digite a chave.</li>
            <li>Digite o código de 6 dígitos que o app mostrar para Tapetes Kalke.</li>
          </ol>
          {qr ? <img src={qr} alt="QR code para o app autenticador" width="220" height="220" /> : <p className="muted">Gerando QR code…</p>}
          <p>Chave: <code className="chave-2fa">{chaveEmGrupos(inicio.segredo)}</code></p>
          <form className="form-row" onSubmit={(e) => { e.preventDefault(); if (codigoValido(codigo)) confirmar.mutate(); }}>
            {campoCodigo('Código do app')}<button disabled={confirmar.isPending}>Confirmar e ligar</button>
            <button type="button" className="secondary" onClick={limpar}>Cancelar</button></form>
        </div>}
      </>}
    {erro && <p className="error" role="alert">{erro.message}</p>}
  </section>;
}

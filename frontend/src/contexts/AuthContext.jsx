import { createContext, useContext, useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { api, setAccessToken, setServidorForaHandler, setSessionLostHandler } from '../services/api';
import { aplicarTema } from '../utils/tema';
import { guardarAvisoLogin, sessaoVencida, venceEm } from '../utils/sessao';
const AuthContext = createContext(null);
// O token fica no sessionStorage: sobrevive ao F5, mas some ao fechar a aba. O servidor ainda valida sessão e usuário ativo.
const STORAGE_KEY = 'tk_session';
const AVISO_VENCIDA = 'Sua sessão expirou. Entre novamente.';
const TENTAR_DE_NOVO_MS = 10000;
const readToken = () => { try { return sessionStorage.getItem(STORAGE_KEY); } catch { return null; } };
const writeToken = (token) => { try { if (token) sessionStorage.setItem(STORAGE_KEY, token); else sessionStorage.removeItem(STORAGE_KEY); } catch { /* armazenamento indisponível: sessão só em memória */ } };
export function AuthProvider({ children }) {
  const queryClient = useQueryClient();
  const [user, setUser] = useState(null); const [loading, setLoading] = useState(false); const [restoring, setRestoring] = useState(true);
  const [servidorFora, setServidorFora] = useState(false);
  const endSession = () => { setAccessToken(null); writeToken(null); setUser(null); setServidorFora(false); queryClient.clear(); };
  // Sessão perdida sem o usuário clicar em Sair: volta ao login com o aviso.
  const sessaoPerdida = () => { guardarAvisoLogin(AVISO_VENCIDA); endSession(); };
  useEffect(() => {
    setSessionLostHandler(sessaoPerdida);
    setServidorForaHandler(() => setServidorFora(true));
    const token = readToken();
    if (!token) { setRestoring(false); return; }
    if (sessaoVencida(token)) { sessaoPerdida(); setRestoring(false); return; }
    setAccessToken(token);
    api.get('/auth/me').then((r) => setUser(r.data)).catch(() => endSession()).finally(() => setRestoring(false));
  }, []);
  // A tela vai sozinha para o login quando o token vence, mesmo parada e com o servidor dormindo no Render.
  // Aba em segundo plano pode atrasar o relógio; por isso confere de novo ao voltar para a aba.
  useEffect(() => {
    if (!user) return undefined;
    const vence = venceEm(readToken());
    const conferir = () => { if (sessaoVencida(readToken())) sessaoPerdida(); };
    const timer = vence ? setTimeout(conferir, Math.min(Math.max(vence - Date.now(), 0) + 1000, 2147483000)) : null;
    window.addEventListener('focus', conferir); document.addEventListener('visibilitychange', conferir);
    return () => { clearTimeout(timer); window.removeEventListener('focus', conferir); document.removeEventListener('visibilitychange', conferir); };
  }, [user]);
  // Servidor fora (dormindo no Render): tenta de novo a cada 10 s. Voltou com a sessão válida, recarrega os dados;
  // voltou com a sessão vencida, o 401/403 leva ao login.
  useEffect(() => {
    if (!servidorFora || !user) return undefined;
    let ativo = true;
    const tentar = () => api.get('/auth/me', { semAvisoServidorFora: true }).then((r) => { if (!ativo) return; setUser(r.data); setServidorFora(false); queryClient.invalidateQueries(); }).catch(() => {});
    const intervalo = setInterval(tentar, TENTAR_DE_NOVO_MS);
    return () => { ativo = false; clearInterval(intervalo); };
  }, [servidorFora, user]);
  const entrar = (data) => { setAccessToken(data.accessToken); writeToken(data.accessToken); setUser(data.user); setServidorFora(false); return data.user; };
  // Com a verificação em duas etapas ligada, a senha certa devolve só { doisFatores, tokenDoisFatores }: o acesso vem com o código.
  const login = async (email, senha) => { setLoading(true); try { const response = await api.post('/auth/login', { email, senha }); return response.data.doisFatores ? response.data : { user: entrar(response.data) }; } finally { setLoading(false); } };
  const loginCodigo = async (token, codigo) => { setLoading(true); try { const response = await api.post('/auth/login/2fa', { token, codigo }); return entrar(response.data); } finally { setLoading(false); } };
  const logout = async () => { try { await api.post('/auth/logout'); } catch { /* logout local ainda deve ocorrer */ } endSession(); };
  // O tema é de cada usuário (salvo na conta); ao entrar, a tela assume o tema dele.
  useEffect(() => { if (user?.tema) aplicarTema(user.tema); }, [user?.tema]);
  const alterarTema = async (tema) => {
    const anterior = user?.tema;
    aplicarTema(tema); setUser((u) => (u ? { ...u, tema } : u));
    try { await api.put('/auth/tema', { tema }); } catch (e) { aplicarTema(anterior); setUser((u) => (u ? { ...u, tema: anterior } : u)); throw e; }
  };
  return <AuthContext.Provider value={{ user, loading, restoring, servidorFora, login, loginCodigo, logout, endSession, alterarTema, canPage: (page) => Boolean(user?.pages?.[page]), canAction: (action) => Boolean(user?.actions?.[action]) }}>{children}</AuthContext.Provider>;
}
export const useAuth = () => useContext(AuthContext);

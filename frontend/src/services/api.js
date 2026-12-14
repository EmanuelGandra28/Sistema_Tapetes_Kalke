import axios from 'axios';
import { servidorFora } from '../utils/sessao';
let accessToken = null;
let onSessionLost = () => {};
let onServidorFora = () => {};
export const setAccessToken = (token) => { accessToken = token; };
export const setSessionLostHandler = (handler) => { onSessionLost = handler; };
// Avisado quando uma chamada com sessão aberta não chega à API (servidor dormindo no Render, sem internet).
export const setServidorForaHandler = (handler) => { onServidorFora = handler; };
export const api = axios.create({ baseURL: import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api/v1', headers: { 'Content-Type': 'application/json' } });
api.interceptors.request.use((config) => { if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`; return config; });
// Token expirado ou revogado: o Spring Security responde 401/403 sem corpo da API; nesse caso a sessão local é encerrada.
api.interceptors.response.use((response) => response.data, (error) => {
  const status = error.response?.status;
  if (accessToken && (status === 401 || status === 403) && !error.response?.data?.errorCode) { accessToken = null; onSessionLost(); return Promise.reject({ message: 'Sua sessão expirou. Entre novamente.' }); }
  if (accessToken && servidorFora(error) && !error.config?.semAvisoServidorFora) onServidorFora();
  return Promise.reject(error.response?.data && typeof error.response.data === 'object' ? error.response.data : { message: 'Não foi possível comunicar com o servidor.' });
});
export const createKey = () => crypto.randomUUID();

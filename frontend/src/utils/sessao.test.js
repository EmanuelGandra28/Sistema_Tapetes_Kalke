import { describe, expect, it } from 'vitest';
import { sessaoVencida, servidorFora, venceEm } from './sessao';

const token = (payload) => `cabecalho.${globalThis.btoa(JSON.stringify(payload)).replace(/=+$/, '').replace(/\+/g, '-').replace(/\//g, '_')}.assinatura`;

describe('sessão', () => {
  it('lê o vencimento do token em milissegundos', () => {
    expect(venceEm(token({ sub: 'u1', exp: 1_800_000_000 }))).toBe(1_800_000_000_000);
  });
  it('token ilegível ou sem exp não tem vencimento', () => {
    expect(venceEm('lixo')).toBeNull();
    expect(venceEm(token({ sub: 'u1' }))).toBeNull();
    expect(sessaoVencida('lixo')).toBe(false);
  });
  it('sessão vence quando passa do exp', () => {
    const t = token({ exp: 1000 });
    expect(sessaoVencida(t, 999_000)).toBe(false);
    expect(sessaoVencida(t, 1_000_000)).toBe(true);
  });
  it('reconhece servidor fora do ar', () => {
    expect(servidorFora({})).toBe(true);
    expect(servidorFora({ response: { status: 503 } })).toBe(true);
    expect(servidorFora({ response: { status: 401 } })).toBe(false);
    expect(servidorFora({ response: { status: 400 } })).toBe(false);
  });
});

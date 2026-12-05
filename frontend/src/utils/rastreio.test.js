import { describe, expect, it } from 'vitest';
import { agoraLocal, codigoCorreiosValido, comFusoDaLoja, diasParado, erroCodigo, linkPublico, normalizarCodigo, rotuloSituacao } from './rastreio';

describe('rastreio', () => {
  it('confere o dígito verificador dos Correios', () => {
    expect(codigoCorreiosValido('AA123456785BR')).toBe(true);
    expect(codigoCorreiosValido('aa 123.456.785 br')).toBe(true);
    expect(codigoCorreiosValido('AA123456780BR')).toBe(false);
    expect(codigoCorreiosValido('AA12345678BR')).toBe(false);
  });

  it('normaliza o código', () => {
    expect(normalizarCodigo(' aa 123.456.785 br ')).toBe('AA123456785BR');
    expect(normalizarCodigo(null)).toBe('');
  });

  it('código vazio é permitido e outra transportadora aceita formato livre', () => {
    expect(erroCodigo('CORREIOS', '')).toBeNull();
    expect(erroCodigo('CORREIOS', 'AA123456780BR')).toMatch(/inválido/);
    expect(erroCodigo('OUTRA', 'JAD-12345')).toBeNull();
    expect(erroCodigo('OUTRA', 'AB1')).toMatch(/4 a 40/);
  });

  it('monta o link público no endereço do sistema', () => {
    expect(linkPublico('tok', 'https://x.github.io', '/Sistema_Tapetes_Kalke/')).toBe('https://x.github.io/Sistema_Tapetes_Kalke/rastreio/tok');
    expect(linkPublico('tok', 'http://localhost:5173', '/')).toBe('http://localhost:5173/rastreio/tok');
    expect(linkPublico(null)).toBeNull();
  });

  it('dias parado', () => {
    const agora = new Date('2026-12-05T15:00:00Z');
    expect(diasParado('2026-12-05T10:00:00Z', agora)).toBe('hoje');
    expect(diasParado('2026-12-04T10:00:00Z', agora)).toBe('há 1 dia');
    expect(diasParado('2026-12-01T10:00:00Z', agora)).toBe('há 4 dias');
    expect(diasParado(null, agora)).toBeNull();
  });

  it('data e hora no fuso da loja', () => {
    expect(agoraLocal(new Date('2026-12-05T02:30:00Z'))).toBe('2026-12-04T23:30');
    expect(comFusoDaLoja('2026-12-04T23:30')).toBe('2026-12-04T23:30:00-03:00');
    expect(comFusoDaLoja('')).toBeNull();
  });

  it('rótulos das situações', () => {
    expect(rotuloSituacao('EM_TRANSITO')).toBe('Em trânsito');
    expect(rotuloSituacao('XYZ')).toBe('XYZ');
  });
});

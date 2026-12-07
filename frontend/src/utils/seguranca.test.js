import { describe, expect, it } from 'vitest';
import { chaveEmGrupos, codigoValido, dataHora, normalizarCodigo } from './seguranca';

describe('código da verificação em duas etapas', () => {
  it('aceita 6 dígitos com espaços', () => {
    expect(normalizarCodigo(' 123 456 ')).toBe('123456');
    expect(codigoValido('123 456')).toBe(true);
  });
  it('aceita código de recuperação em minúsculas, com ou sem hífen', () => {
    expect(normalizarCodigo('abcde-fgh23')).toBe('ABCDE-FGH23');
    expect(normalizarCodigo('abcdefgh23')).toBe('ABCDE-FGH23');
    expect(codigoValido('abcdefgh23')).toBe(true);
  });
  it('recusa o resto', () => {
    expect(codigoValido('12345')).toBe(false);
    expect(codigoValido('')).toBe(false);
    expect(codigoValido('ABC')).toBe(false);
  });
});

describe('apoio', () => {
  it('chave em grupos de 4', () => expect(chaveEmGrupos('ABCDEFGHIJ')).toBe('ABCD EFGH IJ'));
  it('data e hora', () => expect(dataHora('2026-12-07T14:05:00')).toBe('07/12/2026 14:05'));
});

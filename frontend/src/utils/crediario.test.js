import { describe, expect, it } from 'vitest';
import { dadosLembrete, dividirParcelas, erroCrediario, previaParcelas, somarMeses } from './crediario';

describe('crediário', () => {
  it('divide em centavos e põe a sobra na primeira parcela', () => {
    expect(dividirParcelas(100, 3)).toEqual([33.34, 33.33, 33.33]);
    expect(dividirParcelas('0.10', 3)).toEqual([0.04, 0.03, 0.03]);
    expect(dividirParcelas(250, 1)).toEqual([250]);
    expect(dividirParcelas(0, 3)).toEqual([]);
    const soma = dividirParcelas(999.99, 7).reduce((s, v) => s + Math.round(v * 100), 0);
    expect(soma).toBe(99999);
  });

  it('soma meses e usa o último dia quando o mês é mais curto', () => {
    expect(somarMeses('2027-01-31', 1)).toBe('2027-02-28');
    expect(somarMeses('2027-01-31', 2)).toBe('2027-03-31');
    expect(somarMeses('2026-12-10', 1)).toBe('2027-01-10');
    expect(somarMeses('2028-01-31', 1)).toBe('2028-02-29');
  });

  it('prévia das parcelas', () => {
    expect(previaParcelas(300, 3, '2027-01-31')).toEqual([
      { numero: 1, valor: 100, vencimento: '2027-01-31' },
      { numero: 2, valor: 100, vencimento: '2027-02-28' },
      { numero: 3, valor: 100, vencimento: '2027-03-31' }
    ]);
    expect(previaParcelas(300, 3, '')).toEqual([]);
  });

  it('valida os dados do crediário', () => {
    const hoje = '2026-12-05';
    expect(erroCrediario(100, 0, '2027-01-05', hoje)).toMatch(/1 a 24/);
    expect(erroCrediario(100, 25, '2027-01-05', hoje)).toMatch(/1 a 24/);
    expect(erroCrediario(100, 3, '', hoje)).toMatch(/primeiro vencimento/);
    expect(erroCrediario(100, 3, '2026-12-04', hoje)).toMatch(/antes de hoje/);
    expect(erroCrediario(100, 3, '2027-12-06', hoje)).toMatch(/1 ano/);
    expect(erroCrediario(0.02, 3, '2027-01-05', hoje)).toMatch(/pequeno/);
    expect(erroCrediario(100, 3, '2027-01-05', hoje)).toBeNull();
  });

  it('campos do lembrete', () => {
    const d = dadosLembrete({ cliente: 'Maria da Silva', numero: 2, totalParcelas: 5, saldo: 150, vencimento: '2026-12-10', numeroVenda: 33 });
    expect(d.nome).toBe('Maria');
    expect(d.parcela).toBe('2/5');
    expect(d.vencimento).toBe('10/12/2026');
    expect(d.valor).toMatch(/150,00/);
    expect(d.numero_venda).toBe('33');
  });
});

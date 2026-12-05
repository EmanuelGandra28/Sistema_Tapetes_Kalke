import { describe, expect, it } from 'vitest';
import { calcularSobMedida, descreverMedidas, validarMedidas } from './sobMedida';

describe('sob medida', () => {
  it('faz a mesma conta do servidor: área com 4 casas e preço em centavos', () => {
    expect(calcularSobMedida('1.33', '1.77', 49.9)).toEqual({ largura: 1.33, comprimento: 1.77, area: 2.3541, preco: 117.47 });
    expect(calcularSobMedida('1,5', '2', 80)).toEqual({ largura: 1.5, comprimento: 2, area: 3, preco: 240 });
  });
  it('valida as medidas como o servidor', () => {
    expect(validarMedidas('', '1')).toMatch(/largura/);
    expect(validarMedidas('1.555', '1')).toMatch(/2 casas/);
    expect(validarMedidas('0', '1')).toMatch(/maior que zero/);
    expect(validarMedidas('1', '150')).toMatch(/20 m/);
    expect(validarMedidas('1.2', '0.8')).toBeNull();
    expect(calcularSobMedida('1.555', '1', 80)).toBeNull();
  });
  it('descreve as medidas em formato brasileiro', () => {
    expect(descreverMedidas(1.5, 2)).toBe('1,50 × 2,00 m');
  });
});

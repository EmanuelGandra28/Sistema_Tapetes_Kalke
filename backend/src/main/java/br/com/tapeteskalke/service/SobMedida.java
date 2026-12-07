package br.com.tapeteskalke.service;

import br.com.tapeteskalke.entity.Produto;
import br.com.tapeteskalke.exception.BusinessException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.http.HttpStatus;

/**
 * Tapete sob medida: largura × comprimento (em metros, até 2 casas) × preço por m² do produto.
 * O preço sai arredondado em centavos (HALF_UP). O servidor sempre recalcula; o valor da tela é só prévia.
 */
public final class SobMedida {
    public static final BigDecimal MEDIDA_MAXIMA = new BigDecimal("20.00");

    public record Calculo(BigDecimal larguraM, BigDecimal comprimentoM, BigDecimal areaM2, BigDecimal precoM2, BigDecimal preco) {}

    private SobMedida() {}

    public static Calculo calcular(Produto p, BigDecimal largura, BigDecimal comprimento) {
        if (p.getPrecoM2() == null || p.getPrecoM2().signum() <= 0)
            throw invalido("PRODUTO_SEM_PRECO_M2", "O produto " + p.getNome() + " não tem preço por m² cadastrado");
        var l = medida(largura, "largura");
        var c = medida(comprimento, "comprimento");
        var area = l.multiply(c).setScale(4, RoundingMode.HALF_UP);
        var preco = area.multiply(p.getPrecoM2()).setScale(2, RoundingMode.HALF_UP);
        return new Calculo(l, c, area, p.getPrecoM2(), preco);
    }

    private static BigDecimal medida(BigDecimal valor, String nome) {
        if (valor == null) throw invalido("MEDIDA_OBRIGATORIA", "Informe a " + nome + " do tapete sob medida");
        if (valor.signum() <= 0) throw invalido("MEDIDA_INVALIDA", "A " + nome + " precisa ser maior que zero");
        if (valor.stripTrailingZeros().scale() > 2) throw invalido("MEDIDA_INVALIDA", "A " + nome + " aceita no máximo 2 casas decimais (ex.: 1,55 m)");
        if (valor.compareTo(MEDIDA_MAXIMA) > 0) throw invalido("MEDIDA_INVALIDA", "A " + nome + " passa de 20 m: confira se digitou em metros");
        return valor.setScale(2, RoundingMode.UNNECESSARY);
    }

    private static BusinessException invalido(String codigo, String mensagem) {
        return new BusinessException(codigo, mensagem, HttpStatus.UNPROCESSABLE_ENTITY);
    }

    /** Texto curto das medidas para histórico, comprovante e Excel: "1,50 × 2,00 m (3,00 m² a R$ 80,00/m²)". */
    public static String descrever(BigDecimal largura, BigDecimal comprimento, BigDecimal area, BigDecimal precoM2) {
        if (largura == null || comprimento == null) return null;
        // A área sai com todas as casas usadas na conta (até 4), para bater com o preço cobrado: 3,255 m², não 3,26.
        var a = area.stripTrailingZeros();
        var areaTexto = a.scale() <= 2 ? br(a) : a.setScale(Math.min(a.scale(), 4), RoundingMode.HALF_UP).toPlainString().replace('.', ',');
        return br(largura) + " × " + br(comprimento) + " m (" + areaTexto + " m²"
                + (precoM2 == null ? "" : " a R$ " + br(precoM2) + "/m²") + ")";
    }

    private static String br(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',');
    }
}

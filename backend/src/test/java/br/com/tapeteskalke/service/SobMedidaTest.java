package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;

import br.com.tapeteskalke.entity.Produto;
import br.com.tapeteskalke.exception.BusinessException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class SobMedidaTest {
    private Produto tapete(String precoM2) {
        var p = new Produto();
        p.setNome("Tapete Kilim");
        p.setPrecoM2(precoM2 == null ? null : new BigDecimal(precoM2));
        return p;
    }

    @Test
    void calculaAreaEPrecoArredondadoEmCentavos() {
        var c = SobMedida.calcular(tapete("49.90"), new BigDecimal("1.33"), new BigDecimal("1.77"));
        assertEquals(new BigDecimal("2.3541"), c.areaM2());
        assertEquals(new BigDecimal("117.47"), c.preco());
        assertEquals(new BigDecimal("1.33"), c.larguraM());
    }

    @Test
    void aceitaMedidaInteiraEGuardaComDuasCasas() {
        var c = SobMedida.calcular(tapete("80"), new BigDecimal("2"), new BigDecimal("1.5"));
        assertEquals(new BigDecimal("2.00"), c.larguraM());
        assertEquals(new BigDecimal("1.50"), c.comprimentoM());
        assertEquals(new BigDecimal("240.00"), c.preco());
    }

    @Test
    void recusaMedidasInvalidas() {
        var p = tapete("80");
        assertEquals("MEDIDA_INVALIDA", assertThrows(BusinessException.class, () -> SobMedida.calcular(p, new BigDecimal("1.555"), BigDecimal.ONE)).code());
        assertEquals("MEDIDA_INVALIDA", assertThrows(BusinessException.class, () -> SobMedida.calcular(p, new BigDecimal("0"), BigDecimal.ONE)).code());
        assertEquals("MEDIDA_INVALIDA", assertThrows(BusinessException.class, () -> SobMedida.calcular(p, new BigDecimal("150"), BigDecimal.ONE)).code());
        assertEquals("MEDIDA_OBRIGATORIA", assertThrows(BusinessException.class, () -> SobMedida.calcular(p, BigDecimal.ONE, null)).code());
    }

    @Test
    void exigePrecoPorM2NoProduto() {
        assertEquals("PRODUTO_SEM_PRECO_M2", assertThrows(BusinessException.class, () -> SobMedida.calcular(tapete(null), BigDecimal.ONE, BigDecimal.ONE)).code());
    }

    @Test
    void descreveAsMedidasParaHistoricoEExcel() {
        assertEquals("1,50 × 2,00 m (3,00 m² a R$ 80,00/m²)", SobMedida.descrever(new BigDecimal("1.5"), new BigDecimal("2"), new BigDecimal("3.0000"), new BigDecimal("80")));
        assertNull(SobMedida.descrever(null, null, null, null));
    }

    @Test
    void areaNaoArredondaParaBaterComOPrecoCobrado() {
        // 1,55 × 2,10 = 3,255 m² × 80 = 260,40. Mostrar "3,26 m²" daria a entender 260,80.
        assertEquals("1,55 × 2,10 m (3,255 m² a R$ 80,00/m²)", SobMedida.descrever(new BigDecimal("1.55"), new BigDecimal("2.10"), new BigDecimal("3.2550"), new BigDecimal("80")));
        assertEquals("1,33 × 1,77 m (2,3541 m²)", SobMedida.descrever(new BigDecimal("1.33"), new BigDecimal("1.77"), new BigDecimal("2.3541"), null));
    }
}

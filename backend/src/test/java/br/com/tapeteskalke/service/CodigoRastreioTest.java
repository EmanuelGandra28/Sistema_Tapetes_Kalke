package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class CodigoRastreioTest {
    @Test
    void conferirODigitoVerificadorDosCorreios() {
        assertTrue(CodigoRastreio.validoCorreios("AA123456785BR")); // exemplo da página dos Correios: 12345678 → dígito 5
        assertFalse(CodigoRastreio.validoCorreios("AA123456780BR")); // dígito errado
        assertFalse(CodigoRastreio.validoCorreios("AA12345678BR")); // falta um número
        assertFalse(CodigoRastreio.validoCorreios(null));
    }

    @Test
    void normalizaEspacosPontosEMinusculas() {
        assertEquals("AA123456785BR", CodigoRastreio.normalizar(" aa 123.456.785 br "));
        assertNull(CodigoRastreio.normalizar("   "));
    }

    @Test
    void outraTransportadoraAceitaLetrasNumerosEHifen() {
        assertTrue(CodigoRastreio.valido("OUTRA", "JAD-12345"));
        assertFalse(CodigoRastreio.valido("OUTRA", "AB1"));
    }

    @Test
    void linkDosCorreiosSoParaCorreiosComCodigo() {
        assertEquals("https://rastreamento.correios.com.br/app/index.php?objetos=AA123456785BR", CodigoRastreio.linkCorreios("CORREIOS", "AA123456785BR"));
        assertNull(CodigoRastreio.linkCorreios("CORREIOS", null));
        assertNull(CodigoRastreio.linkCorreios("OUTRA", "JAD-12345"));
    }

    @Test
    void tokenAleatorioCom43CaracteresESempreDiferente() {
        var a = CodigoRastreio.novoToken();
        var b = CodigoRastreio.novoToken();
        assertEquals(43, a.length());
        assertTrue(CodigoRastreio.tokenValido(a));
        assertNotEquals(a, b);
        assertFalse(CodigoRastreio.tokenValido("abc"));
        assertFalse(CodigoRastreio.tokenValido(a.substring(0, 42) + "/"));
    }

    @Test
    void primeiroNome() {
        assertEquals("Maria", CodigoRastreio.primeiroNome("  Maria   da Silva "));
        assertNull(CodigoRastreio.primeiroNome(" "));
    }
}

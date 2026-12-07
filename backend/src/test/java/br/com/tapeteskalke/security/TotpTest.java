package br.com.tapeteskalke.security;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class TotpTest {
    // Segredo do Apêndice B da RFC 6238 (SHA1): "12345678901234567890".
    private static final String SEGREDO_RFC = Totp.base32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @ParameterizedTest
    @CsvSource({"59,94287082", "1111111109,07081804", "1111111111,14050471", "1234567890,89005924", "2000000000,69279037", "20000000000,65353130"})
    void codigosConferemComOsVetoresDaRfc6238(long epoch, String oitoDigitos) {
        // A RFC lista 8 dígitos; os apps usam 6, que são os 6 últimos.
        assertEquals(oitoDigitos.substring(2), Totp.codigo(SEGREDO_RFC, Totp.passo(epoch)));
    }

    @Test
    void base32IdaEVolta() {
        var bytes = "qualquer coisa 123".getBytes(StandardCharsets.UTF_8);
        assertArrayEquals(bytes, Totp.deBase32(Totp.base32(bytes)));
        assertEquals("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ", SEGREDO_RFC);
    }

    @Test
    void aceitaIntervaloVizinhoERecusaCodigoJaUsado() {
        long agora = 1_765_000_000L;
        var atual = Totp.codigo(SEGREDO_RFC, Totp.passo(agora));
        var anterior = Totp.codigo(SEGREDO_RFC, Totp.passo(agora) - 1);
        var muitoAntigo = Totp.codigo(SEGREDO_RFC, Totp.passo(agora) - 3);
        assertEquals(Totp.passo(agora), Totp.verificar(SEGREDO_RFC, atual, agora, null).getAsLong());
        assertTrue(Totp.verificar(SEGREDO_RFC, anterior, agora, null).isPresent());
        assertTrue(Totp.verificar(SEGREDO_RFC, muitoAntigo, agora, null).isEmpty());
        // O mesmo código não vale duas vezes.
        assertTrue(Totp.verificar(SEGREDO_RFC, atual, agora, Totp.passo(agora)).isEmpty());
    }

    @Test
    void recusaFormatoInvalidoESegredoNovoTem32Caracteres() {
        assertTrue(Totp.verificar(SEGREDO_RFC, "12a456", 59, null).isEmpty());
        assertTrue(Totp.verificar(SEGREDO_RFC, "", 59, null).isEmpty());
        assertTrue(Totp.verificar(SEGREDO_RFC, null, 59, null).isEmpty());
        assertEquals(32, Totp.novoSegredo().length());
        assertNotEquals(Totp.novoSegredo(), Totp.novoSegredo());
    }

    @Test
    void uriParaOQrCode() {
        var uri = Totp.uri("Tapetes Kalke", "dono@loja.com", "ABC");
        assertEquals("otpauth://totp/Tapetes%20Kalke:dono%40loja.com?secret=ABC&issuer=Tapetes%20Kalke&algorithm=SHA1&digits=6&period=30", uri);
    }
}

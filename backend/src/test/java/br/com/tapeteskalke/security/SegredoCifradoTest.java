package br.com.tapeteskalke.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class SegredoCifradoTest {
    private static final String CHAVE = "c3VwZXItc2VjcmV0by1hbGVhdG9yaW8tZGUtdGVzdGUtMzI=";

    @Test
    void cifraEDecifraSemGuardarOTextoPuro() {
        var cifra = new SegredoCifrado(CHAVE);
        var guardado = cifra.cifrar("GEZDGNBVGY3TQOJQ");
        assertTrue(guardado.startsWith("v1:"));
        assertFalse(guardado.contains("GEZDGNBVGY3TQOJQ"));
        assertNotEquals(guardado, cifra.cifrar("GEZDGNBVGY3TQOJQ"), "cada cifragem usa um IV novo");
        assertEquals("GEZDGNBVGY3TQOJQ", cifra.decifrar(guardado));
    }

    @Test
    void outraChaveNaoDecifraEAlteracaoEhDetectada() {
        var guardado = new SegredoCifrado(CHAVE).cifrar("segredo");
        assertThrows(IllegalStateException.class, () -> new SegredoCifrado("outra-chave-bem-longa-e-aleatoria-0123456789").decifrar(guardado));
        var adulterado = guardado.substring(0, guardado.length() - 4) + (guardado.endsWith("AAAA") ? "BBBB" : "AAAA");
        assertThrows(IllegalStateException.class, () -> new SegredoCifrado(CHAVE).decifrar(adulterado));
    }

    @Test
    void semChaveFicaIndisponivelEChaveCurtaOuDeExemploEhRecusada() {
        assertFalse(new SegredoCifrado("").configurado());
        assertThrows(IllegalStateException.class, () -> new SegredoCifrado("").cifrar("x"));
        assertThrows(IllegalStateException.class, () -> new SegredoCifrado("curta"));
        assertThrows(IllegalStateException.class, () -> new SegredoCifrado("replace-with-a-random-base64-key-32-bytes"));
    }
}

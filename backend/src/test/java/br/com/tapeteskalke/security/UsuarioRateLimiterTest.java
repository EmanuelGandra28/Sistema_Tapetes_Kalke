package br.com.tapeteskalke.security;

import static org.junit.jupiter.api.Assertions.*;

import br.com.tapeteskalke.security.UsuarioRateLimiter.Resultado;
import org.junit.jupiter.api.Test;

class UsuarioRateLimiterTest {
    private final PublicRateLimiterTest.RelogioManual relogio = new PublicRateLimiterTest.RelogioManual();
    private final UsuarioRateLimiter limite = new UsuarioRateLimiter(relogio);

    @Test
    void geralBloqueiaDepoisDo600EAvisaSoUmaVez() {
        for (int i = 0; i < UsuarioRateLimiter.MAXIMO_GERAL_POR_MINUTO; i++)
            assertEquals(Resultado.LIBERADO, limite.conferir("u1", "/api/v1/vendas"));
        assertEquals(Resultado.BLOQUEADO_PRIMEIRA_VEZ, limite.conferir("u1", "/api/v1/vendas"));
        assertEquals(Resultado.BLOQUEADO, limite.conferir("u1", "/api/v1/vendas"));
        assertEquals(Resultado.LIBERADO, limite.conferir("u2", "/api/v1/vendas"), "outro usuário não é afetado");
    }

    @Test
    void exportacaoTemLimiteProprioMenor() {
        for (int i = 0; i < UsuarioRateLimiter.MAXIMO_EXPORTACOES_POR_MINUTO; i++)
            assertEquals(Resultado.LIBERADO, limite.conferir("u1", "/api/v1/clientes/exportar"));
        assertEquals(Resultado.BLOQUEADO_PRIMEIRA_VEZ, limite.conferir("u1", "/api/v1/vendas/exportar"));
        assertEquals(Resultado.LIBERADO, limite.conferir("u1", "/api/v1/clientes"), "telas comuns continuam");
    }

    @Test
    void liberaDepoisDeUmMinuto() {
        for (int i = 0; i <= UsuarioRateLimiter.MAXIMO_EXPORTACOES_POR_MINUTO; i++) limite.conferir("u1", "/x/exportar");
        relogio.agora = relogio.agora.plusSeconds(61);
        assertEquals(Resultado.LIBERADO, limite.conferir("u1", "/x/exportar"));
    }
}

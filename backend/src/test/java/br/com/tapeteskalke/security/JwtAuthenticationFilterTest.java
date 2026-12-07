package br.com.tapeteskalke.security;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.repository.UsuarioRepository;
import br.com.tapeteskalke.service.EventoSegurancaService;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {
    private static final String SECRET = "um-segredo-de-teste-com-mais-de-32-bytes-123456";
    private final JwtTokenService tokens = new JwtTokenService(SECRET, 3600);
    private final UsuarioRepository users = mock(UsuarioRepository.class);
    private final EventoSegurancaService eventos = mock(EventoSegurancaService.class);
    private final JwtAuthenticationFilter filtro =
            new JwtAuthenticationFilter(tokens, users, new UsuarioRateLimiter(new PublicRateLimiterTest.RelogioManual()), eventos);

    @AfterEach
    void limpar() { SecurityContextHolder.clearContext(); }

    private MockHttpServletResponse chamar(String caminho) throws Exception {
        var sessao = mock(UsuarioRepository.Sessao.class);
        when(sessao.getRole()).thenReturn("VENDEDOR");
        when(sessao.getVersao()).thenReturn(0L);
        when(users.activeSession("u1")).thenReturn(Optional.of(sessao));
        var req = new MockHttpServletRequest("GET", caminho);
        req.addHeader("Authorization", "Bearer " + tokens.issue("u1", "v@loja.test", "VENDEDOR", 0));
        var resp = new MockHttpServletResponse();
        filtro.doFilter(req, resp, new MockFilterChain());
        SecurityContextHolder.clearContext();
        return resp;
    }

    @Test
    void exportacaoDemaisRecebe429EAvisaODonoUmaVez() throws Exception {
        for (int i = 0; i < UsuarioRateLimiter.MAXIMO_EXPORTACOES_POR_MINUTO; i++)
            assertEquals(200, chamar("/api/v1/vendas/exportar").getStatus());
        var bloqueada = chamar("/api/v1/vendas/exportar");
        assertEquals(429, bloqueada.getStatus());
        assertTrue(bloqueada.getContentAsString(java.nio.charset.StandardCharsets.UTF_8).contains("MUITAS_REQUISICOES"));
        assertEquals("60", bloqueada.getHeader("Retry-After"));
        chamar("/api/v1/vendas/exportar");
        verify(eventos, times(1)).registrar(eq(EventoSegurancaService.USO_EXCESSIVO), eq("u1"), eq("v@loja.test"), contains("exportações"));
    }

    @Test
    void semLoginNaoContaNoLimite() throws Exception {
        for (int i = 0; i < 30; i++) {
            var resp = new MockHttpServletResponse();
            filtro.doFilter(new MockHttpServletRequest("GET", "/api/v1/vendas/exportar"), resp, new MockFilterChain());
            assertEquals(200, resp.getStatus());
        }
        verifyNoInteractions(eventos);
    }
}

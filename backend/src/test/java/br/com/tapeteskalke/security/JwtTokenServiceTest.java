package br.com.tapeteskalke.security;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class JwtTokenServiceTest {
    private static final String SECRET = "k7Q2vX9pL4mN8rT1wZ6yB3cF5hJ0sD2gA9eU7iO4qW1xV8nM";

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"curto", "change-this-development-secret-to-a-32-byte-minimum-value", "replace-with-a-random-base64-secret-at-least-32-bytes"})
    void recusaSegredoAusenteCurtoOuDeExemplo(String secret) {
        assertThrows(IllegalStateException.class, () -> new JwtTokenService(secret, 3600));
    }

    @Test
    void tokenEmitidoCarregaUsuarioCargoEVersaoDeSessao() {
        var service = new JwtTokenService(SECRET, 3600);
        var claims = service.parse(service.issue("u1", "a@b.com", "DONO", 7));
        assertEquals("u1", claims.getSubject());
        assertEquals("DONO", claims.get("role", String.class));
        assertEquals(7L, claims.get(JwtTokenService.SESSION_CLAIM, Number.class).longValue());
    }

    @Test
    void tokenAssinadoComOutroSegredoEhRecusado() {
        var outro = new JwtTokenService("Z9y8X7w6V5u4T3s2R1q0P9o8N7m6L5k4J3i2", 3600);
        var token = outro.issue("u1", "a@b.com", "DONO", 0);
        assertThrows(Exception.class, () -> new JwtTokenService(SECRET, 3600).parse(token));
    }

    @Test
    void algoritmoFixoTokenComOutroAlgoritmoEhRecusado() {
        var service = new JwtTokenService(SECRET, 3600);
        assertEquals("HS256", service.algorithm());
        var chave = io.jsonwebtoken.security.Keys.hmacShaKeyFor(SECRET.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        var hs384 = io.jsonwebtoken.Jwts.builder().subject("u1").claim(JwtTokenService.SESSION_CLAIM, 0).expiration(new java.util.Date(System.currentTimeMillis() + 60_000)).signWith(chave, io.jsonwebtoken.Jwts.SIG.HS384).compact();
        assertThrows(Exception.class, () -> service.parse(hs384));
    }

    @Test
    void segredoLongoUsaHs512() {
        assertEquals("HS512", new JwtTokenService(SECRET + SECRET, 3600).algorithm());
    }

    @Test
    void tokenIntermediarioDaVerificacaoEmDuasEtapasNaoServeComoAcesso() {
        var service = new JwtTokenService(SECRET, 3600);
        var intermediario = service.issueTwoFactor("u1", 3);
        assertThrows(Exception.class, () -> service.parse(intermediario));
        assertEquals("u1", service.parseTwoFactor(intermediario).getSubject());
        assertThrows(Exception.class, () -> service.parseTwoFactor(service.issue("u1", "a@b.com", "DONO", 3)));
    }

    @Test
    void tokenExpiradoEhRecusado() {
        var service = new JwtTokenService(SECRET, -10);
        var token = service.issue("u1", "a@b.com", "DONO", 0);
        assertThrows(io.jsonwebtoken.ExpiredJwtException.class, () -> service.parse(token));
    }
}

package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.dto.AuthDtos.LoginRequest;
import br.com.tapeteskalke.dto.SegurancaDtos.LoginDoisFatoresRequest;
import br.com.tapeteskalke.entity.Cargo;
import br.com.tapeteskalke.entity.Usuario;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.repository.UsuarioRepository;
import br.com.tapeteskalke.security.JwtTokenService;
import br.com.tapeteskalke.security.LoginAttemptService;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {
    private final UsuarioRepository users = mock(UsuarioRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);
    private final JwtTokenService tokens = new JwtTokenService("k7Q2vX9pL4mN8rT1wZ6yB3cF5hJ0sD2gA9eU7iO4qW1xV8nM", 3600);
    private final PermissionService permissions = mock(PermissionService.class);
    private final LoginAttemptService attempts = new LoginAttemptService(Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC));
    private final DoisFatoresService doisFatores = mock(DoisFatoresService.class);
    private final EventoSegurancaService eventos = mock(EventoSegurancaService.class);
    private AuthService service;
    private Usuario dono;

    @BeforeEach
    void setUp() {
        when(encoder.encode(anyString())).thenReturn("$hash-falso");
        when(permissions.pagesFor(any())).thenReturn(Map.of());
        when(permissions.actionsFor(any())).thenReturn(Map.of());
        service = new AuthService(users, encoder, tokens, permissions, attempts, doisFatores, eventos);
        var cargo = new Cargo();
        cargo.setCodigo("DONO");
        dono = new Usuario();
        dono.setId("u1");
        dono.setNome("Dono");
        dono.setEmail("dono@loja.com");
        dono.setSenhaHash("$hash-real");
        dono.setCargo(cargo);
        dono.setSessaoVersao(4);
        when(users.findByEmailIgnoreCaseAndAtivoTrue("dono@loja.com")).thenReturn(Optional.of(dono));
        when(users.findById("u1")).thenReturn(Optional.of(dono));
        when(encoder.matches("senha-certa", "$hash-real")).thenReturn(true);
    }

    @Test
    void emailInexistenteESenhaErradaTemAMesmaMensagemEORodamOBcrypt() {
        var inexistente = assertThrows(BusinessException.class, () -> service.login(new LoginRequest("ninguem@loja.com", "qualquer"), "1.1.1.1"));
        var senhaErrada = assertThrows(BusinessException.class, () -> service.login(new LoginRequest("dono@loja.com", "errada"), "1.1.1.1"));
        assertEquals(senhaErrada.code(), inexistente.code());
        assertEquals(senhaErrada.getMessage(), inexistente.getMessage());
        // E-mail inexistente (ou usuário inativo) também passa pelo bcrypt, contra o hash falso: mesmo tempo de resposta.
        verify(encoder).matches("qualquer", "$hash-falso");
        verify(encoder).matches("errada", "$hash-real");
    }

    @Test
    void quintaSenhaErradaBloqueiaEViraAvisoDeSeguranca() {
        for (int i = 0; i < 5; i++) assertThrows(BusinessException.class, () -> service.login(new LoginRequest("dono@loja.com", "errada"), "1.1.1.1"));
        verify(eventos, times(1)).registrar(eq(EventoSegurancaService.LOGIN_BLOQUEADO), eq("u1"), eq("dono@loja.com"), anyString());
        var bloqueado = assertThrows(BusinessException.class, () -> service.login(new LoginRequest("dono@loja.com", "senha-certa"), "1.1.1.1"));
        assertEquals("LOGIN_BLOQUEADO", bloqueado.code());
    }

    @Test
    void semVerificacaoEmDuasEtapasEntraDireto() {
        var r = service.login(new LoginRequest("dono@loja.com", "senha-certa"), "1.1.1.1");
        assertFalse(r.doisFatores());
        assertNotNull(r.accessToken());
        assertEquals("u1", tokens.parse(r.accessToken()).getSubject());
        verify(eventos).acessoConcluido("u1", "dono@loja.com");
    }

    @Test
    void comVerificacaoEmDuasEtapasASenhaSoRendeTokenIntermediario() {
        dono.setTotpAtivo(true);
        var r = service.login(new LoginRequest("dono@loja.com", "senha-certa"), "1.1.1.1");
        assertTrue(r.doisFatores());
        assertNull(r.accessToken());
        assertNull(r.user());
        assertThrows(Exception.class, () -> tokens.parse(r.tokenDoisFatores()));
        verify(eventos, never()).acessoConcluido(any(), any());

        var acesso = service.loginDoisFatores(new LoginDoisFatoresRequest(r.tokenDoisFatores(), "123456"));
        verify(doisFatores).verificarNoLogin(dono, "123456");
        assertEquals("u1", tokens.parse(acesso.accessToken()).getSubject());
        assertTrue(acesso.user().doisFatores());
    }

    @Test
    void tokenIntermediarioDeSessaoEncerradaOuInvalidoEhRecusado() {
        dono.setTotpAtivo(true);
        var r = service.login(new LoginRequest("dono@loja.com", "senha-certa"), "1.1.1.1");
        dono.setSessaoVersao(5); // troca de senha / saída de todos os aparelhos
        assertEquals("DESAFIO_2FA_EXPIRADO", assertThrows(BusinessException.class, () -> service.loginDoisFatores(new LoginDoisFatoresRequest(r.tokenDoisFatores(), "123456"))).code());
        assertEquals("DESAFIO_2FA_EXPIRADO", assertThrows(BusinessException.class, () -> service.loginDoisFatores(new LoginDoisFatoresRequest("lixo", "123456"))).code());
        var acesso = tokens.issue("u1", "dono@loja.com", "DONO", 5);
        assertEquals("DESAFIO_2FA_EXPIRADO", assertThrows(BusinessException.class, () -> service.loginDoisFatores(new LoginDoisFatoresRequest(acesso, "123456"))).code());
        verify(doisFatores, never()).verificarNoLogin(any(), any());
    }
}

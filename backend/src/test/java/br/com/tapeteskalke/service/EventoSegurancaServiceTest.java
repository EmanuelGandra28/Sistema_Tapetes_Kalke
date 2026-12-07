package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.entity.AcessoConhecido;
import br.com.tapeteskalke.entity.EventoSeguranca;
import br.com.tapeteskalke.exception.AccessDeniedBusinessException;
import br.com.tapeteskalke.repository.AcessoConhecidoRepository;
import br.com.tapeteskalke.repository.EventoSegurancaRepository;
import br.com.tapeteskalke.security.CurrentUser;
import br.com.tapeteskalke.security.UserPrincipal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

class EventoSegurancaServiceTest {
    private final EventoSegurancaRepository eventos = mock(EventoSegurancaRepository.class);
    private final AcessoConhecidoRepository acessos = mock(AcessoConhecidoRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final EventoSegurancaService service = new EventoSegurancaService(eventos, acessos, current,
            Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC), mock(PlatformTransactionManager.class));

    @BeforeEach
    void setUp() {
        var req = new MockHttpServletRequest();
        req.addHeader("X-Forwarded-For", "6.6.6.6, 200.1.2.3");
        req.addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0) Chrome/130.0 Safari/537.36");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void eventoGuardaIpRealENavegadorResumido() {
        service.registrar(EventoSegurancaService.LOGIN_BLOQUEADO, "u1", "dono@loja.com", "5 senhas erradas");
        verify(eventos).save(argThat(e -> "200.1.2.3".equals(e.getIp()) && "Chrome no Windows".equals(e.getNavegador()) && "u1".equals(e.getIdUsuario())));
    }

    @Test
    void primeiraEntradaSoCriaReferenciaENovaCombinacaoGeraAviso() {
        when(acessos.findByIdUsuarioAndIpAndNavegadorHash(eq("u1"), any(), any())).thenReturn(Optional.empty());
        when(acessos.existsByIdUsuario("u1")).thenReturn(false);
        service.acessoConcluido("u1", "dono@loja.com");
        verify(acessos).save(any(AcessoConhecido.class));
        verify(eventos, never()).save(any());

        when(acessos.existsByIdUsuario("u1")).thenReturn(true);
        service.acessoConcluido("u1", "dono@loja.com");
        verify(eventos).save(argThat(e -> EventoSegurancaService.ACESSO_NOVO.equals(e.getTipo())));
    }

    @Test
    void acessoJaConhecidoNaoGeraAviso() {
        var a = new AcessoConhecido();
        when(acessos.findByIdUsuarioAndIpAndNavegadorHash(eq("u1"), eq("200.1.2.3"), any())).thenReturn(Optional.of(a));
        service.acessoConcluido("u1", "dono@loja.com");
        assertNotNull(a.getUltimoAcesso());
        verify(eventos, never()).save(any());
    }

    @Test
    void falhaAoGravarNaoDerrubaOLogin() {
        when(eventos.save(any())).thenThrow(new RuntimeException("banco fora"));
        assertDoesNotThrow(() -> service.registrar(EventoSegurancaService.SENHA_ALTERADA, "u1", "a@b.com", null));
    }

    @Test
    void soDonoOuAdministradorVeEMarcaOsAvisos() {
        when(current.require()).thenReturn(new UserPrincipal("u9", "v@loja.com", "VENDEDOR"));
        assertThrows(AccessDeniedBusinessException.class, () -> service.listar(true));
        assertThrows(AccessDeniedBusinessException.class, () -> service.marcarVisto("e1"));
        when(current.require()).thenReturn(new UserPrincipal("u1", "d@loja.com", "DONO"));
        var e = new EventoSeguranca();
        e.setId("e1");
        e.setTipo(EventoSegurancaService.ACESSO_NOVO);
        when(eventos.findById("e1")).thenReturn(Optional.of(e));
        var r = service.marcarVisto("e1");
        assertNotNull(r.vistoEm());
        assertEquals("u1", e.getVistoPor());
        assertEquals("Entrada de um aparelho ou rede nunca vistos", r.descricao());
    }
}

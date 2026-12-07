package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.dto.SegurancaDtos.*;
import br.com.tapeteskalke.entity.Cargo;
import br.com.tapeteskalke.entity.CodigoRecuperacao;
import br.com.tapeteskalke.entity.Usuario;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.repository.CodigoRecuperacaoRepository;
import br.com.tapeteskalke.repository.UsuarioRepository;
import br.com.tapeteskalke.security.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class DoisFatoresServiceTest {
    private final UsuarioRepository users = mock(UsuarioRepository.class);
    private final CodigoRecuperacaoRepository codigos = mock(CodigoRecuperacaoRepository.class);
    private final PasswordEncoder senhas = mock(PasswordEncoder.class);
    private final SegredoCifrado cifra = new SegredoCifrado("chave-de-teste-bem-longa-e-aleatoria-0123456789");
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
    private final LoginAttemptService tentativas = new LoginAttemptService(clock);
    private final EventoSegurancaService eventos = mock(EventoSegurancaService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final DoisFatoresService service = new DoisFatoresService(users, codigos, senhas, cifra, tentativas, eventos, current, clock);
    private final List<CodigoRecuperacao> guardados = new ArrayList<>();
    private Usuario u;

    @BeforeEach
    void setUp() {
        var cargo = new Cargo();
        cargo.setCodigo("DONO");
        u = new Usuario();
        u.setId("u1");
        u.setEmail("dono@loja.com");
        u.setSenhaHash("$hash");
        u.setCargo(cargo);
        when(current.require()).thenReturn(new UserPrincipal("u1", "dono@loja.com", "DONO"));
        when(users.findById("u1")).thenReturn(Optional.of(u));
        when(senhas.matches("senha-certa", "$hash")).thenReturn(true);
        when(codigos.save(any(CodigoRecuperacao.class))).thenAnswer(i -> { guardados.add(i.getArgument(0)); return i.getArgument(0); });
        when(codigos.findByIdUsuarioAndUsadoEmIsNull("u1")).thenAnswer(i -> guardados.stream().filter(c -> c.getUsadoEm() == null).toList());
        doAnswer(i -> { guardados.clear(); return guardados.size(); }).when(codigos).apagarDoUsuario("u1");
    }

    private String codigoAgora(String segredo) {
        return Totp.codigo(segredo, Totp.passo(clock.instant().getEpochSecond()));
    }

    private String ativar() {
        var inicio = service.iniciar(new SenhaRequest("senha-certa"));
        service.confirmar(new CodigoRequest(codigoAgora(inicio.segredo())));
        return inicio.segredo();
    }

    @Test
    void ativarGuardaSegredoCifradoEGeraDezCodigosDeRecuperacaoSoEmHash() {
        var inicio = service.iniciar(new SenhaRequest("senha-certa"));
        assertTrue(inicio.uri().startsWith("otpauth://totp/Tapetes%20Kalke:dono%40loja.com?secret=" + inicio.segredo()));
        assertFalse(u.getTotpSegredo().contains(inicio.segredo()));
        assertFalse(u.isTotpAtivo());
        var lista = service.confirmar(new CodigoRequest(codigoAgora(inicio.segredo()))).codigos();
        assertTrue(u.isTotpAtivo());
        assertEquals(10, lista.size());
        assertTrue(lista.get(0).matches("[A-Z2-9]{5}-[A-Z2-9]{5}"));
        assertTrue(guardados.stream().noneMatch(c -> lista.contains(c.getCodigoHash()) || c.getCodigoHash().contains(lista.get(0).replace("-", ""))));
        verify(eventos).registrar(eq(EventoSegurancaService.DOIS_FATORES_ATIVADO), eq("u1"), any(), any());
    }

    @Test
    void senhaErradaNaoIniciaECodigoErradoNaoAtiva() {
        assertEquals("SENHA_ATUAL_INVALIDA", assertThrows(BusinessException.class, () -> service.iniciar(new SenhaRequest("errada"))).code());
        service.iniciar(new SenhaRequest("senha-certa"));
        assertEquals("CODIGO_2FA_INVALIDO", assertThrows(BusinessException.class, () -> service.confirmar(new CodigoRequest("000000"))).code());
        assertFalse(u.isTotpAtivo());
    }

    @Test
    void loginAceitaCodigoDoAppUmaVezSo() {
        var segredo = ativar();
        // O código usado para confirmar já não vale; o do próximo intervalo vale uma vez.
        var proximo = Totp.codigo(segredo, Totp.passo(clock.instant().getEpochSecond()) + 1);
        service.verificarNoLogin(u, proximo);
        assertEquals("CODIGO_2FA_INVALIDO", assertThrows(BusinessException.class, () -> service.verificarNoLogin(u, proximo)).code());
    }

    @Test
    void codigoDeRecuperacaoServeUmaVez() {
        ativar();
        var lista = service.novosCodigos(new SenhaCodigoRequest("senha-certa", Totp.codigo(cifra.decifrar(u.getTotpSegredo()), Totp.passo(clock.instant().getEpochSecond()) + 1))).codigos();
        service.verificarNoLogin(u, lista.get(3).toLowerCase());
        assertEquals("CODIGO_2FA_INVALIDO", assertThrows(BusinessException.class, () -> service.verificarNoLogin(u, lista.get(3))).code());
        verify(eventos).registrar(eq(EventoSegurancaService.CODIGO_RECUPERACAO_USADO), eq("u1"), any(), any());
    }

    @Test
    void cincoCodigosErradosBloqueiamEAvisam() {
        ativar();
        for (int i = 0; i < 5; i++) assertThrows(BusinessException.class, () -> service.verificarNoLogin(u, "000000"));
        verify(eventos, times(1)).registrar(eq(EventoSegurancaService.CODIGO_2FA_ERRADO), eq("u1"), any(), anyString());
        var segredo = cifra.decifrar(u.getTotpSegredo());
        var certo = Totp.codigo(segredo, Totp.passo(clock.instant().getEpochSecond()) + 1);
        assertEquals("LOGIN_BLOQUEADO", assertThrows(BusinessException.class, () -> service.verificarNoLogin(u, certo)).code());
    }

    @Test
    void desativarExigeSenhaECodigo() {
        var segredo = ativar();
        var proximo = Totp.codigo(segredo, Totp.passo(clock.instant().getEpochSecond()) + 1);
        assertEquals("SENHA_ATUAL_INVALIDA", assertThrows(BusinessException.class, () -> service.desativar(new SenhaCodigoRequest("errada", proximo))).code());
        assertEquals("CODIGO_2FA_INVALIDO", assertThrows(BusinessException.class, () -> service.desativar(new SenhaCodigoRequest("senha-certa", "111111"))).code());
        assertTrue(u.isTotpAtivo());
        service.desativar(new SenhaCodigoRequest("senha-certa", proximo));
        assertFalse(u.isTotpAtivo());
        assertNull(u.getTotpSegredo());
        assertTrue(guardados.isEmpty());
        verify(eventos).registrar(eq(EventoSegurancaService.DOIS_FATORES_DESATIVADO), eq("u1"), any(), any());
    }

    @Test
    void semChaveNoServidorAVerificacaoFicaIndisponivel() {
        var semChave = new DoisFatoresService(users, codigos, senhas, new SegredoCifrado(""), tentativas, eventos, current, clock);
        assertFalse(semChave.status().disponivel());
        assertEquals("2FA_INDISPONIVEL", assertThrows(BusinessException.class, () -> semChave.iniciar(new SenhaRequest("senha-certa"))).code());
    }

    @Test
    void donoDesligaAVerificacaoDeOutroUsuario() {
        var outro = new Usuario();
        outro.setId("u2");
        outro.setTotpAtivo(true);
        outro.setTotpSegredo("v1:x");
        outro.setSessaoVersao(1);
        when(users.findById("u2")).thenReturn(Optional.of(outro));
        service.desativarDeOutro("u2");
        assertFalse(outro.isTotpAtivo());
        assertEquals(2, outro.getSessaoVersao());
        assertEquals("USE_MEU_PERFIL", assertThrows(BusinessException.class, () -> service.desativarDeOutro("u1")).code());
        when(current.require()).thenReturn(new UserPrincipal("u3", "v@loja.com", "VENDEDOR"));
        assertThrows(br.com.tapeteskalke.exception.AccessDeniedBusinessException.class, () -> service.desativarDeOutro("u2"));
    }
}

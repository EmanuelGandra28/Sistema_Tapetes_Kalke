package br.com.tapeteskalke.config;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.entity.Cargo;
import br.com.tapeteskalke.repository.CargoRepository;
import br.com.tapeteskalke.repository.UsuarioRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class BootstrapAdminRunnerTest {
    private final UsuarioRepository users = mock(UsuarioRepository.class);
    private final CargoRepository cargos = mock(CargoRepository.class);
    private final PasswordEncoder encoder = mock(PasswordEncoder.class);

    private void rodar(String senha) throws Exception {
        new BootstrapAdminRunner().bootstrapAdmin(users, cargos, encoder, "dono@loja.test", senha).run();
    }

    @Test
    void recusaSenhasFracas() {
        String email = "maria.silva@loja.test";
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial(null, email));
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial(BootstrapAdminRunner.SENHA_EXEMPLO, email));
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial("Curta#1", email));
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial("MinhaSenha#2027", email));
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial("Admin!Forte2027", email));
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial("Maria.Silva#2027", email));
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial("aaaaaaaaaaaa", email));
        assertNotNull(BootstrapAdminRunner.problemaDaSenhaInicial("sotudominusculo", email));
        assertNull(BootstrapAdminRunner.problemaDaSenhaInicial("Verde-Linho-73", email));
    }

    @Test
    void mensagemNuncaMostraASenha() {
        var senha = "Abc123Senha";
        assertFalse(BootstrapAdminRunner.problemaDaSenhaInicial(senha, "x@y.z").contains(senha));
    }

    @Test
    void bancoVazioComSenhaDeExemploNaoSobe() {
        when(users.count()).thenReturn(0L);
        var e = assertThrows(IllegalStateException.class, () -> rodar(BootstrapAdminRunner.SENHA_EXEMPLO));
        assertTrue(e.getMessage().contains("BOOTSTRAP_ADMIN_PASSWORD"));
        verify(users, never()).save(any());
    }

    @Test
    void bancoComUsuariosNaoCriaNemConfereASenha() throws Exception {
        when(users.count()).thenReturn(3L);
        rodar(BootstrapAdminRunner.SENHA_EXEMPLO);
        verify(users, never()).save(any());
    }

    @Test
    void bancoVazioComSenhaForteCriaOAdministrador() throws Exception {
        when(users.count()).thenReturn(0L);
        when(cargos.findByCodigo("ADMINISTRADOR")).thenReturn(Optional.of(new Cargo()));
        when(encoder.encode("Verde-Linho-73")).thenReturn("hash");
        rodar("Verde-Linho-73");
        verify(users).save(argThat(u -> "dono@loja.test".equals(u.getEmail()) && "hash".equals(u.getSenhaHash())));
    }
}

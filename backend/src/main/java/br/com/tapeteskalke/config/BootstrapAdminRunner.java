package br.com.tapeteskalke.config;

import br.com.tapeteskalke.entity.Usuario;
import br.com.tapeteskalke.repository.CargoRepository;
import br.com.tapeteskalke.repository.UsuarioRepository;
import java.util.Locale;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.password.PasswordEncoder;

// Cria o primeiro administrador só quando o banco ainda não tem nenhum usuário. Com o banco vazio, o sistema se recusa
// a subir se a senha inicial for a de exemplo, curta ou fácil demais: assim nunca existe um admin com senha padrão.
@Configuration
public class BootstrapAdminRunner {
    public static final String SENHA_EXEMPLO = "CHANGE_ME_AT_FIRST_START";
    public static final int TAMANHO_MINIMO = 12;
    private static final Set<String> TRECHOS_PROIBIDOS = Set.of(
            "change_me", "senha", "password", "admin", "123456", "qwerty", "abcdef", "tapete", "kalke");

    @Bean
    CommandLineRunner bootstrapAdmin(UsuarioRepository users, CargoRepository cargos, PasswordEncoder encoder,
                                     @Value("${app.bootstrap-admin.email}") String email,
                                     @Value("${app.bootstrap-admin.password}") String password) {
        return args -> {
            if (users.count() > 0) return;
            var problema = problemaDaSenhaInicial(password, email);
            if (problema != null)
                throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD inválida: " + problema
                        + ". Defina uma senha forte para criar o primeiro administrador.");
            var owner = cargos.findByCodigo("ADMINISTRADOR").or(() -> cargos.findByCodigo("DONO")).orElseThrow();
            var u = new Usuario();
            u.setNome("Administrador");
            u.setEmail(email.trim().toLowerCase(Locale.ROOT));
            u.setSenhaHash(encoder.encode(password));
            u.setCargo(owner);
            users.save(u);
        };
    }

    // Devolve o motivo de a senha não servir, ou null se ela estiver boa. Nunca devolve a senha.
    public static String problemaDaSenhaInicial(String senha, String email) {
        if (senha == null || senha.isBlank() || senha.equals(SENHA_EXEMPLO)) return "está vazia ou é a de exemplo";
        if (senha.length() < TAMANHO_MINIMO) return "tem menos de " + TAMANHO_MINIMO + " caracteres";
        if (senha.length() > 72) return "tem mais de 72 caracteres";
        var minuscula = senha.toLowerCase(Locale.ROOT);
        for (var trecho : TRECHOS_PROIBIDOS)
            if (minuscula.contains(trecho)) return "contém uma palavra ou sequência fácil de adivinhar";
        if (email != null && email.contains("@")) {
            var usuario = email.substring(0, email.indexOf('@')).toLowerCase(Locale.ROOT);
            if (usuario.length() >= 4 && minuscula.contains(usuario)) return "contém o nome do e-mail";
        }
        if (senha.chars().distinct().count() < 6) return "repete poucos caracteres diferentes";
        int tipos = 0;
        if (senha.chars().anyMatch(Character::isLowerCase)) tipos++;
        if (senha.chars().anyMatch(Character::isUpperCase)) tipos++;
        if (senha.chars().anyMatch(Character::isDigit)) tipos++;
        if (senha.chars().anyMatch(c -> !Character.isLetterOrDigit(c))) tipos++;
        if (tipos < 3) return "precisa misturar pelo menos 3 tipos: minúsculas, maiúsculas, números e símbolos";
        return null;
    }
}

package br.com.tapeteskalke.service;

import br.com.tapeteskalke.dto.SegurancaDtos.*;
import br.com.tapeteskalke.entity.CodigoRecuperacao;
import br.com.tapeteskalke.entity.Usuario;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.exception.ResourceNotFoundException;
import br.com.tapeteskalke.repository.CodigoRecuperacaoRepository;
import br.com.tapeteskalke.repository.UsuarioRepository;
import br.com.tapeteskalke.security.Cargos;
import br.com.tapeteskalke.security.CurrentUser;
import br.com.tapeteskalke.security.LoginAttemptService;
import br.com.tapeteskalke.security.SegredoCifrado;
import br.com.tapeteskalke.security.Totp;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Verificação em duas etapas (app autenticador). Opcional por usuário e recomendada ao Dono/Administrador.
// Ativar: senha → QR code + chave → confirmar com um código → 10 códigos de recuperação (só o hash fica no banco).
// Desativar ou gerar novos códigos: senha + código. Erros de código contam como tentativas, igual ao login.
@Service
public class DoisFatoresService {
    public static final String EMISSOR = "Tapetes Kalke";
    public static final int QUANTIDADE_CODIGOS = 10;
    private static final String ALFABETO_CODIGO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UsuarioRepository users;
    private final CodigoRecuperacaoRepository codigos;
    private final PasswordEncoder senhas;
    private final SegredoCifrado cifra;
    private final LoginAttemptService tentativas;
    private final EventoSegurancaService eventos;
    private final CurrentUser current;
    private final Clock clock;
    // Custo menor que o das senhas: o código já é longo e aleatório, e a conferência passa pelos 10 códigos.
    private final PasswordEncoder hashCodigo = new BCryptPasswordEncoder(10);

    public DoisFatoresService(UsuarioRepository users, CodigoRecuperacaoRepository codigos, PasswordEncoder senhas, SegredoCifrado cifra,
                              LoginAttemptService tentativas, EventoSegurancaService eventos, CurrentUser current, Clock clock) {
        this.users = users;
        this.codigos = codigos;
        this.senhas = senhas;
        this.cifra = cifra;
        this.tentativas = tentativas;
        this.eventos = eventos;
        this.current = current;
        this.clock = clock;
    }

    // ---------- tela Meu perfil ----------

    @Transactional(readOnly = true)
    public DoisFatoresStatus status() {
        var u = eu();
        return new DoisFatoresStatus(u.isTotpAtivo(), cifra.configurado(), Cargos.gestor(u.getCargo().getCodigo()),
                u.isTotpAtivo() ? codigos.countByIdUsuarioAndUsadoEmIsNull(u.getId()) : 0);
    }

    @Transactional
    public DoisFatoresInicio iniciar(SenhaRequest r) {
        exigirDisponivel();
        var u = eu();
        if (u.isTotpAtivo()) throw new BusinessException("2FA_JA_ATIVA", "A verificação em duas etapas já está ligada", HttpStatus.CONFLICT);
        conferirSenha(u, r.senha());
        var segredo = Totp.novoSegredo();
        u.setTotpSegredo(cifra.cifrar(segredo));
        u.setTotpUltimoPasso(null);
        return new DoisFatoresInicio(segredo, Totp.uri(EMISSOR, u.getEmail(), segredo));
    }

    @Transactional
    public CodigosRecuperacao confirmar(CodigoRequest r) {
        exigirDisponivel();
        var u = eu();
        if (u.isTotpAtivo()) throw new BusinessException("2FA_JA_ATIVA", "A verificação em duas etapas já está ligada", HttpStatus.CONFLICT);
        if (u.getTotpSegredo() == null) throw new BusinessException("2FA_NAO_INICIADA", "Comece pelo botão Ligar verificação em duas etapas", HttpStatus.CONFLICT);
        if (!conferirTotp(u, r.codigo())) throw codigoInvalido(u);
        tentativas.succeeded(chave(u), "*");
        u.setTotpAtivo(true);
        u.setTotpAtivadoEm(OffsetDateTime.now(clock));
        var lista = novosCodigos(u);
        eventos.registrar(EventoSegurancaService.DOIS_FATORES_ATIVADO, u.getId(), u.getEmail(), null);
        return new CodigosRecuperacao(lista);
    }

    @Transactional
    public void desativar(SenhaCodigoRequest r) {
        var u = eu();
        if (!u.isTotpAtivo()) throw new BusinessException("2FA_NAO_ATIVA", "A verificação em duas etapas já está desligada", HttpStatus.CONFLICT);
        conferirSenha(u, r.senha());
        if (!conferirCodigoOuRecuperacao(u, r.codigo())) throw codigoInvalido(u);
        tentativas.succeeded(chave(u), "*");
        limpar(u);
        eventos.registrar(EventoSegurancaService.DOIS_FATORES_DESATIVADO, u.getId(), u.getEmail(), "Desligada pelo próprio usuário");
    }

    @Transactional
    public CodigosRecuperacao novosCodigos(SenhaCodigoRequest r) {
        var u = eu();
        if (!u.isTotpAtivo()) throw new BusinessException("2FA_NAO_ATIVA", "Ligue a verificação em duas etapas primeiro", HttpStatus.CONFLICT);
        conferirSenha(u, r.senha());
        if (!conferirCodigoOuRecuperacao(u, r.codigo())) throw codigoInvalido(u);
        tentativas.succeeded(chave(u), "*");
        var lista = novosCodigos(u);
        eventos.registrar(EventoSegurancaService.CODIGOS_RECUPERACAO_GERADOS, u.getId(), u.getEmail(), null);
        return new CodigosRecuperacao(lista);
    }

    /** Dono/Administrador desliga a verificação de outra pessoa que perdeu o celular e os códigos. */
    @Transactional
    public void desativarDeOutro(String usuarioId) {
        var quem = current.require();
        if (!Cargos.gestor(quem.role())) throw new br.com.tapeteskalke.exception.AccessDeniedBusinessException("Somente o Dono ou o Administrador pode fazer isso");
        if (quem.id().equals(usuarioId)) throw new BusinessException("USE_MEU_PERFIL", "Para a sua própria conta, use Meu perfil (pede senha e código)", HttpStatus.CONFLICT);
        var u = users.findById(usuarioId).orElseThrow(() -> new ResourceNotFoundException("Usuário", usuarioId));
        if (!u.isTotpAtivo()) return;
        limpar(u);
        u.setSessaoVersao(u.getSessaoVersao() + 1);
        eventos.registrar(EventoSegurancaService.DOIS_FATORES_DESATIVADO, u.getId(), u.getEmail(), "Desligada pelo Dono/Administrador");
    }

    // ---------- login ----------

    /**
     * Segunda etapa do login: aceita o código do app ou um código de recuperação (que é gasto).
     * Erros contam como tentativas por usuário; o 5º erro bloqueia por 15 minutos e vira aviso de segurança.
     */
    @Transactional
    public void verificarNoLogin(Usuario u, String codigo) {
        tentativas.checkAllowed(chave(u), "*");
        exigirDisponivel();
        if (!conferirCodigoOuRecuperacao(u, codigo)) throw codigoInvalido(u);
        tentativas.succeeded(chave(u), "*");
    }

    // ---------- apoio ----------

    private boolean conferirCodigoOuRecuperacao(Usuario u, String codigo) {
        if (codigo != null && codigo.replaceAll("\\s", "").matches("\\d{6}")) return conferirTotp(u, codigo);
        return usarRecuperacao(u, codigo);
    }

    private boolean conferirTotp(Usuario u, String codigo) {
        tentativas.checkAllowed(chave(u), "*");
        var segredo = cifra.decifrar(u.getTotpSegredo());
        var passo = Totp.verificar(segredo, codigo, clock.instant().getEpochSecond(), u.getTotpUltimoPasso());
        passo.ifPresent(p -> u.setTotpUltimoPasso(p));
        return passo.isPresent();
    }

    private boolean usarRecuperacao(Usuario u, String codigo) {
        tentativas.checkAllowed(chave(u), "*");
        var limpo = normalizarCodigo(codigo);
        if (limpo.length() != 10) return false;
        for (var c : codigos.findByIdUsuarioAndUsadoEmIsNull(u.getId())) {
            if (hashCodigo.matches(limpo, c.getCodigoHash())) {
                c.setUsadoEm(OffsetDateTime.now(clock));
                eventos.registrar(EventoSegurancaService.CODIGO_RECUPERACAO_USADO, u.getId(), u.getEmail(),
                        "Restam " + (codigos.countByIdUsuarioAndUsadoEmIsNull(u.getId()) - 1) + " códigos");
                return true;
            }
        }
        return false;
    }

    private List<String> novosCodigos(Usuario u) {
        codigos.apagarDoUsuario(u.getId());
        var lista = new ArrayList<String>();
        for (int i = 0; i < QUANTIDADE_CODIGOS; i++) {
            var sb = new StringBuilder();
            for (int j = 0; j < 10; j++) sb.append(ALFABETO_CODIGO.charAt(RANDOM.nextInt(ALFABETO_CODIGO.length())));
            var texto = sb.toString();
            var c = new CodigoRecuperacao();
            c.setIdUsuario(u.getId());
            c.setCodigoHash(hashCodigo.encode(texto));
            c.setCreatedAt(OffsetDateTime.now(clock));
            codigos.save(c);
            lista.add(texto.substring(0, 5) + "-" + texto.substring(5));
        }
        return lista;
    }

    static String normalizarCodigo(String codigo) {
        return codigo == null ? "" : codigo.replaceAll("[\\s-]", "").toUpperCase();
    }

    private void limpar(Usuario u) {
        u.setTotpAtivo(false);
        u.setTotpSegredo(null);
        u.setTotpAtivadoEm(null);
        u.setTotpUltimoPasso(null);
        codigos.apagarDoUsuario(u.getId());
    }

    private BusinessException codigoInvalido(Usuario u) {
        int falhas = tentativas.failed(chave(u), "*");
        if (falhas == LoginAttemptService.maxFailures())
            eventos.registrar(EventoSegurancaService.CODIGO_2FA_ERRADO, u.getId(), u.getEmail(), falhas + " códigos errados seguidos; bloqueado por 15 minutos");
        return new BusinessException("CODIGO_2FA_INVALIDO", "Código inválido. Confira o código no app autenticador (ele muda a cada 30 segundos)", HttpStatus.UNAUTHORIZED);
    }

    private void conferirSenha(Usuario u, String senha) {
        tentativas.checkAllowed(chave(u), "*");
        if (senha == null || !senhas.matches(senha, u.getSenhaHash())) {
            tentativas.failed(chave(u), "*");
            throw new BusinessException("SENHA_ATUAL_INVALIDA", "Senha incorreta", HttpStatus.UNPROCESSABLE_ENTITY);
        }
    }

    private void exigirDisponivel() {
        if (!cifra.configurado())
            throw new BusinessException("2FA_INDISPONIVEL", "A verificação em duas etapas ainda não foi configurada no servidor (falta a variável TOTP_ENCRYPTION_KEY)", HttpStatus.SERVICE_UNAVAILABLE);
    }

    private Usuario eu() {
        var id = current.require().id();
        return users.findById(id).orElseThrow(() -> new ResourceNotFoundException("Usuário", id));
    }

    private static String chave(Usuario u) {
        return "2fa:" + u.getId();
    }
}

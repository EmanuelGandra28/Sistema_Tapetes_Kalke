package br.com.tapeteskalke.service;

import br.com.tapeteskalke.entity.AcessoConhecido;
import br.com.tapeteskalke.entity.EventoSeguranca;
import br.com.tapeteskalke.exception.AccessDeniedBusinessException;
import br.com.tapeteskalke.exception.ResourceNotFoundException;
import br.com.tapeteskalke.repository.AcessoConhecidoRepository;
import br.com.tapeteskalke.repository.EventoSegurancaRepository;
import br.com.tapeteskalke.security.Cargos;
import br.com.tapeteskalke.security.ClientIp;
import br.com.tapeteskalke.security.CurrentUser;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;

// Avisos de acesso suspeito para o Dono/Administrador. Cada evento é gravado numa transação própria:
// fica registrado mesmo quando a operação que o gerou termina em erro (ex.: login recusado).
@Service
public class EventoSegurancaService {
    public static final String LOGIN_BLOQUEADO = "LOGIN_BLOQUEADO";
    public static final String CODIGO_2FA_ERRADO = "CODIGO_2FA_ERRADO";
    public static final String ACESSO_NOVO = "ACESSO_NOVO";
    public static final String SENHA_ALTERADA = "SENHA_ALTERADA";
    public static final String SENHA_REDEFINIDA = "SENHA_REDEFINIDA";
    public static final String DOIS_FATORES_ATIVADO = "2FA_ATIVADA";
    public static final String DOIS_FATORES_DESATIVADO = "2FA_DESATIVADA";
    public static final String CODIGOS_RECUPERACAO_GERADOS = "CODIGOS_RECUPERACAO_GERADOS";
    public static final String CODIGO_RECUPERACAO_USADO = "CODIGO_RECUPERACAO_USADO";

    /** Texto mostrado na tela para cada tipo. */
    public static final Map<String, String> DESCRICAO = Map.of(
            LOGIN_BLOQUEADO, "Login bloqueado por muitas senhas erradas",
            CODIGO_2FA_ERRADO, "Código do app autenticador errado várias vezes",
            ACESSO_NOVO, "Entrada de um aparelho ou rede nunca vistos",
            SENHA_ALTERADA, "Senha alterada pelo próprio usuário",
            SENHA_REDEFINIDA, "Senha redefinida pelo Dono/Administrador",
            DOIS_FATORES_ATIVADO, "Verificação em duas etapas ligada",
            DOIS_FATORES_DESATIVADO, "Verificação em duas etapas desligada",
            CODIGOS_RECUPERACAO_GERADOS, "Novos códigos de recuperação gerados",
            CODIGO_RECUPERACAO_USADO, "Entrada com código de recuperação");

    public record EventoResponse(String id, String tipo, String descricao, String usuarioId, String email, String ip, String navegador,
                                 String detalhe, OffsetDateTime criadoEm, OffsetDateTime vistoEm) {}

    public record Resumo(long pendentes) {}

    private static final Logger log = LoggerFactory.getLogger(EventoSegurancaService.class);
    private final EventoSegurancaRepository eventos;
    private final AcessoConhecidoRepository acessos;
    private final CurrentUser current;
    private final Clock clock;
    private final TransactionTemplate novaTransacao;

    public EventoSegurancaService(EventoSegurancaRepository eventos, AcessoConhecidoRepository acessos, CurrentUser current, Clock clock, PlatformTransactionManager tx) {
        this.novaTransacao = new TransactionTemplate(tx);
        this.novaTransacao.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.eventos = eventos;
        this.acessos = acessos;
        this.current = current;
        this.clock = clock;
    }

    /** Registra o evento com o IP e o navegador da requisição atual. Nunca derruba a operação principal. */
    public void registrar(String tipo, String usuarioId, String email, String detalhe) {
        try {
            novaTransacao.executeWithoutResult(s -> gravar(tipo, usuarioId, email, detalhe));
        } catch (RuntimeException ex) {
            log.error("Não foi possível registrar o evento de segurança {}", tipo, ex);
        }
    }

    private void gravar(String tipo, String usuarioId, String email, String detalhe) {
        {
            var e = new EventoSeguranca();
            e.setTipo(tipo);
            e.setIdUsuario(usuarioId);
            e.setEmail(cortar(email, 180));
            e.setIp(ClientIp.atual());
            e.setNavegador(ClientIp.resumirNavegador(ClientIp.navegadorAtual()));
            e.setDetalhe(cortar(detalhe, 300));
            e.setCriadoEm(OffsetDateTime.now(clock));
            eventos.save(e);
            log.warn("Evento de segurança {} usuário={} ip={}", tipo, usuarioId == null ? email : usuarioId, e.getIp());
        }
    }

    /**
     * Login concluído: guarda a combinação IP + navegador. Se o usuário já tinha entradas registradas e esta
     * combinação é nova, gera o aviso "acesso novo". A primeira entrada depois da atualização só cria a referência.
     */
    public void acessoConcluido(String usuarioId, String email) {
        try {
            novaTransacao.executeWithoutResult(s -> gravarAcesso(usuarioId, email));
        } catch (RuntimeException ex) {
            log.error("Não foi possível registrar o acesso do usuário {}", usuarioId, ex);
        }
    }

    private void gravarAcesso(String usuarioId, String email) {
        {
            var ip = ClientIp.atual();
            var ua = ClientIp.navegadorAtual();
            var hash = ClientIp.hashNavegador(ua);
            var agora = OffsetDateTime.now(clock);
            var conhecido = acessos.findByIdUsuarioAndIpAndNavegadorHash(usuarioId, ip, hash);
            if (conhecido.isPresent()) {
                conhecido.get().setUltimoAcesso(agora);
                return;
            }
            boolean temHistorico = acessos.existsByIdUsuario(usuarioId);
            var a = new AcessoConhecido();
            a.setIdUsuario(usuarioId);
            a.setIp(ip);
            a.setNavegadorHash(hash);
            a.setNavegador(ClientIp.resumirNavegador(ua));
            a.setPrimeiroAcesso(agora);
            a.setUltimoAcesso(agora);
            acessos.save(a);
            if (temHistorico) {
                var e = new EventoSeguranca();
                e.setTipo(ACESSO_NOVO);
                e.setIdUsuario(usuarioId);
                e.setEmail(cortar(email, 180));
                e.setIp(ip);
                e.setNavegador(a.getNavegador());
                e.setDetalhe("Primeira entrada deste usuário com este navegador nesta rede");
                e.setCriadoEm(agora);
                eventos.save(e);
            }
        }
    }

    // ---------- tela (só Dono/Administrador) ----------

    @Transactional(readOnly = true)
    public List<EventoResponse> listar(boolean pendentes) {
        exigirGestor();
        return eventos.recentes(pendentes, PageRequest.of(0, 100)).stream().map(EventoSegurancaService::response).toList();
    }

    @Transactional(readOnly = true)
    public Resumo resumo() {
        exigirGestor();
        return new Resumo(eventos.countByVistoEmIsNull());
    }

    /** "Fui eu / ok": o aviso sai da lista de pendentes, mas continua no histórico. */
    @Transactional
    public EventoResponse marcarVisto(String id) {
        exigirGestor();
        var e = eventos.findById(id).orElseThrow(() -> new ResourceNotFoundException("Evento de segurança", id));
        if (e.getVistoEm() == null) {
            e.setVistoEm(OffsetDateTime.now(clock));
            e.setVistoPor(current.require().id());
        }
        return response(e);
    }

    @Transactional
    public int marcarTodosVistos() {
        exigirGestor();
        return eventos.marcarTodosVistos(OffsetDateTime.now(clock), current.require().id());
    }

    private void exigirGestor() {
        if (!Cargos.gestor(current.require().role())) throw new AccessDeniedBusinessException("Somente o Dono ou o Administrador vê os avisos de segurança");
    }

    static EventoResponse response(EventoSeguranca e) {
        return new EventoResponse(e.getId(), e.getTipo(), DESCRICAO.getOrDefault(e.getTipo(), e.getTipo()), e.getIdUsuario(), e.getEmail(), e.getIp(),
                e.getNavegador(), e.getDetalhe(), e.getCriadoEm(), e.getVistoEm());
    }

    private static String cortar(String s, int max) {
        return s == null ? null : s.length() > max ? s.substring(0, max) : s;
    }
}

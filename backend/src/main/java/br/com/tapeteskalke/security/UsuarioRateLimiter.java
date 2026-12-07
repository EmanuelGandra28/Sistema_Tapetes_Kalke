package br.com.tapeteskalke.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Limite de uso para quem está logado, por usuário: no máximo 600 requisições por minuto no geral e 15 exportações
 * para Excel por minuto. O uso normal das telas fica muito abaixo disso; o limite só segura robôs ou um token roubado
 * puxando dados em massa. Em memória, reinicia com a API.
 */
@Service
public class UsuarioRateLimiter {
    public static final int MAXIMO_GERAL_POR_MINUTO = 600;
    public static final int MAXIMO_EXPORTACOES_POR_MINUTO = 15;
    private static final Duration JANELA = Duration.ofMinutes(1);
    private static final int LIMPEZA_ACIMA_DE = 2000;

    /** Resultado da conferência: liberado, bloqueado ou bloqueado pela primeira vez nesta janela (para avisar o dono). */
    public enum Resultado { LIBERADO, BLOQUEADO, BLOQUEADO_PRIMEIRA_VEZ }

    private record Janela(Instant inicio, int total) {}

    private final ConcurrentHashMap<String, Janela> janelas = new ConcurrentHashMap<>();
    private final Clock clock;

    public UsuarioRateLimiter(Clock clock) {
        this.clock = clock;
    }

    public static boolean exportacao(String caminho) {
        return caminho != null && caminho.endsWith("/exportar");
    }

    public Resultado conferir(String usuarioId, String caminho) {
        var r = contar("g:" + usuarioId, MAXIMO_GERAL_POR_MINUTO);
        if (r != Resultado.LIBERADO || !exportacao(caminho)) return r;
        return contar("x:" + usuarioId, MAXIMO_EXPORTACOES_POR_MINUTO);
    }

    private Resultado contar(String chave, int maximo) {
        var agora = Instant.now(clock);
        if (janelas.size() > LIMPEZA_ACIMA_DE) janelas.values().removeIf(j -> agora.isAfter(j.inicio().plus(JANELA)));
        var janela = janelas.compute(chave, (k, atual) ->
                atual == null || agora.isAfter(atual.inicio().plus(JANELA)) ? new Janela(agora, 1) : new Janela(atual.inicio(), atual.total() + 1));
        if (janela.total() <= maximo) return Resultado.LIBERADO;
        return janela.total() == maximo + 1 ? Resultado.BLOQUEADO_PRIMEIRA_VEZ : Resultado.BLOQUEADO;
    }
}

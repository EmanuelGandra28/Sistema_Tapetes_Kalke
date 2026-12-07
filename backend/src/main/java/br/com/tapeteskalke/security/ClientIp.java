package br.com.tapeteskalke.security;

import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

// IP e navegador de quem fez a requisição (login, limites de tentativas e eventos de segurança).
public final class ClientIp {
    private ClientIp() {}

    // Atrás do proxy do Render, o último valor de X-Forwarded-For é o que o próprio proxy acrescentou
    // (os anteriores podem ser forjados pelo visitante). Sem o cabeçalho (rodando local), vale o endereço da conexão.
    public static String de(HttpServletRequest request) {
        var encaminhado = request.getHeader("X-Forwarded-For");
        if (encaminhado != null) {
            var partes = encaminhado.split(",");
            for (int i = partes.length - 1; i >= 0; i--) {
                if (!partes[i].isBlank()) return limitar(partes[i].trim(), 64);
            }
        }
        return limitar(request.getRemoteAddr(), 64);
    }

    public static String navegador(HttpServletRequest request) {
        var ua = request.getHeader("User-Agent");
        return ua == null || ua.isBlank() ? "desconhecido" : ua.trim();
    }

    /** IP da requisição em andamento, ou "-" fora de uma requisição (rotinas agendadas, testes). */
    public static String atual() {
        var r = requisicao();
        return r == null ? "-" : de(r);
    }

    /** User-Agent da requisição em andamento, ou "desconhecido". */
    public static String navegadorAtual() {
        var r = requisicao();
        return r == null ? "desconhecido" : navegador(r);
    }

    /** Nome curto do navegador e sistema, para mostrar na lista de avisos (ex.: "Chrome no Windows"). */
    public static String resumirNavegador(String ua) {
        if (ua == null || ua.isBlank() || "desconhecido".equals(ua)) return "Navegador desconhecido";
        String nav = ua.contains("Edg/") ? "Edge" : ua.contains("OPR/") ? "Opera" : ua.contains("SamsungBrowser") ? "Samsung Internet"
                : ua.contains("Firefox/") ? "Firefox" : ua.contains("Chrome/") ? "Chrome" : ua.contains("Safari/") ? "Safari" : "Outro navegador";
        String so = ua.contains("Android") ? "Android" : ua.contains("iPhone") || ua.contains("iPad") ? "iPhone/iPad" : ua.contains("Windows") ? "Windows"
                : ua.contains("Mac OS") ? "Mac" : ua.contains("Linux") ? "Linux" : "sistema desconhecido";
        return nav + " no " + so;
    }

    /** Impressão digital do navegador: o User-Agent resumido em hash (não guarda o texto inteiro). */
    public static String hashNavegador(String ua) {
        try {
            var d = MessageDigest.getInstance("SHA-256").digest((ua == null ? "" : ua).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServletRequest requisicao() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes a ? a.getRequest() : null;
    }

    private static String limitar(String s, int max) {
        return s == null ? "-" : s.length() > max ? s.substring(0, max) : s;
    }
}

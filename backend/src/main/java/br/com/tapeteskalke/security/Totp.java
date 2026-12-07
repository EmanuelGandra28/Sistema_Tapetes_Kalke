package br.com.tapeteskalke.security;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.OptionalLong;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

// Código de 6 dígitos que muda a cada 30 s (RFC 6238, HMAC-SHA1), o mesmo do Google Authenticator,
// Microsoft Authenticator, Authy etc. O segredo é compartilhado uma vez pelo QR code.
public final class Totp {
    public static final int DIGITOS = 6;
    public static final long PASSO_SEGUNDOS = 30;
    /** Aceita o código do intervalo anterior e do seguinte: tolera relógio do celular até ~30 s fora. */
    public static final int JANELA = 1;
    private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Totp() {}

    /** Segredo novo de 160 bits, em Base32 (o formato que os apps autenticadores leem). */
    public static String novoSegredo() {
        var b = new byte[20];
        RANDOM.nextBytes(b);
        return base32(b);
    }

    public static long passo(long epochSegundos) {
        return Math.floorDiv(epochSegundos, PASSO_SEGUNDOS);
    }

    public static String codigo(String segredoBase32, long passo) {
        return codigo(deBase32(segredoBase32), passo);
    }

    static String codigo(byte[] chave, long passo) {
        try {
            var mac = Mac.getInstance("HmacSHA1");
            mac.init(new SecretKeySpec(chave, "HmacSHA1"));
            var h = mac.doFinal(ByteBuffer.allocate(8).putLong(passo).array());
            int o = h[h.length - 1] & 0x0F;
            int bin = ((h[o] & 0x7F) << 24) | ((h[o + 1] & 0xFF) << 16) | ((h[o + 2] & 0xFF) << 8) | (h[o + 3] & 0xFF);
            return String.format("%0" + DIGITOS + "d", bin % (int) Math.pow(10, DIGITOS));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Confere o código digitado e devolve o intervalo em que ele vale. Intervalos até {@code ultimoUsado} (inclusive)
     * são recusados, para o mesmo código não ser reaproveitado. Comparação em tempo constante.
     */
    public static OptionalLong verificar(String segredoBase32, String digitado, long epochSegundos, Long ultimoUsado) {
        var limpo = digitado == null ? "" : digitado.replaceAll("\\s", "");
        if (!limpo.matches("\\d{" + DIGITOS + "}")) return OptionalLong.empty();
        var chave = deBase32(segredoBase32);
        long atual = passo(epochSegundos);
        for (long p = atual - JANELA; p <= atual + JANELA; p++) {
            if (ultimoUsado != null && p <= ultimoUsado) continue;
            if (MessageDigest.isEqual(codigo(chave, p).getBytes(), limpo.getBytes())) return OptionalLong.of(p);
        }
        return OptionalLong.empty();
    }

    /** Endereço otpauth:// que vira o QR code lido pelo app autenticador. */
    public static String uri(String emissor, String conta, String segredoBase32) {
        return "otpauth://totp/" + url(emissor) + ":" + url(conta) + "?secret=" + segredoBase32 + "&issuer=" + url(emissor)
                + "&algorithm=SHA1&digits=" + DIGITOS + "&period=" + PASSO_SEGUNDOS;
    }

    static String base32(byte[] dados) {
        var sb = new StringBuilder();
        int buffer = 0, bits = 0;
        for (byte b : dados) {
            buffer = (buffer << 8) | (b & 0xFF);
            bits += 8;
            while (bits >= 5) {
                sb.append(BASE32.charAt((buffer >> (bits - 5)) & 31));
                bits -= 5;
            }
        }
        if (bits > 0) sb.append(BASE32.charAt((buffer << (5 - bits)) & 31));
        return sb.toString();
    }

    static byte[] deBase32(String texto) {
        var limpo = texto.replace("=", "").replace(" ", "").toUpperCase();
        var out = new java.io.ByteArrayOutputStream();
        int buffer = 0, bits = 0;
        for (char c : limpo.toCharArray()) {
            int v = BASE32.indexOf(c);
            if (v < 0) throw new IllegalArgumentException("Segredo Base32 inválido");
            buffer = (buffer << 5) | v;
            bits += 5;
            if (bits >= 8) {
                out.write((buffer >> (bits - 8)) & 0xFF);
                bits -= 8;
            }
        }
        return out.toByteArray();
    }

    private static String url(String s) {
        return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
    }
}

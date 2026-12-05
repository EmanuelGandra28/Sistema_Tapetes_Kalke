package br.com.tapeteskalke.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.regex.Pattern;

// Regras do código de rastreio e do link público, sem consultar ninguém.
public final class CodigoRastreio {
    private CodigoRastreio() {}

    private static final Pattern S10 = Pattern.compile("[A-Z]{2}[0-9]{9}[A-Z]{2}");
    private static final Pattern OUTRA = Pattern.compile("[A-Z0-9-]{4,40}");
    private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9_-]{43}");
    private static final int[] PESOS = {8, 6, 4, 2, 3, 5, 9, 7};
    private static final SecureRandom RANDOM = new SecureRandom();

    /** Maiúsculas, só letras, números e hífen (tira espaços e pontos); vazio vira null. */
    public static String normalizar(String codigo) {
        if (codigo == null) return null;
        var c = codigo.replaceAll("[^A-Za-z0-9-]", "").toUpperCase(Locale.ROOT);
        return c.isEmpty() ? null : c;
    }

    /** Padrão S10 dos Correios (ex.: AA123456785BR) com o dígito verificador conferido. */
    public static boolean validoCorreios(String codigo) {
        if (codigo == null || !S10.matcher(codigo).matches()) return false;
        int soma = 0;
        for (int i = 0; i < 8; i++) soma += (codigo.charAt(2 + i) - '0') * PESOS[i];
        int dv = 11 - (soma % 11);
        if (dv == 10) dv = 0;
        else if (dv == 11) dv = 5;
        return codigo.charAt(10) - '0' == dv;
    }

    public static boolean valido(String transportadora, String codigo) {
        return "CORREIOS".equals(transportadora) ? validoCorreios(codigo) : codigo != null && OUTRA.matcher(codigo).matches();
    }

    /** Página oficial dos Correios com o código já preenchido (a consulta é feita pela pessoa, no site deles). */
    public static String linkCorreios(String transportadora, String codigo) {
        if (!"CORREIOS".equals(transportadora) || codigo == null) return null;
        return "https://rastreamento.correios.com.br/app/index.php?objetos=" + URLEncoder.encode(codigo, StandardCharsets.UTF_8);
    }

    /** 32 bytes aleatórios em Base64URL (43 caracteres): não deriva do código, da venda nem do id. */
    public static String novoToken() {
        var bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public static boolean tokenValido(String token) {
        return token != null && TOKEN.matcher(token).matches();
    }

    public static String primeiroNome(String nome) {
        if (nome == null || nome.isBlank()) return null;
        return nome.trim().split("[ ]+")[0];
    }
}

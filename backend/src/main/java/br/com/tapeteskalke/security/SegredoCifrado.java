package br.com.tapeteskalke.security;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

// Cifra o segredo da verificação em duas etapas antes de ir para o banco (AES-256-GCM).
// A chave vem só da variável de ambiente TOTP_ENCRYPTION_KEY (no Render); sem ela, a verificação em duas etapas
// fica indisponível, mas o resto do sistema funciona normalmente.
@Component
public class SegredoCifrado {
    private static final String PREFIXO = "v1:";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final SecretKeySpec chave;

    public SegredoCifrado(@Value("${app.totp.encryption-key:}") String chaveTexto) {
        this.chave = chave(chaveTexto);
    }

    static SecretKeySpec chave(String texto) {
        if (texto == null || texto.isBlank()) return null;
        var bytes = texto.trim().getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) throw new IllegalStateException("TOTP_ENCRYPTION_KEY precisa ter ao menos 32 caracteres aleatórios");
        var lower = texto.toLowerCase();
        if (lower.contains("change") || lower.contains("replace") || lower.contains("exemplo")) throw new IllegalStateException("TOTP_ENCRYPTION_KEY ainda é o valor de exemplo");
        try {
            // Deriva 256 bits fixos de qualquer texto longo (base64 de 32+ bytes, por exemplo).
            return new SecretKeySpec(MessageDigest.getInstance("SHA-256").digest(bytes), "AES");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    public boolean configurado() {
        return chave != null;
    }

    public String cifrar(String puro) {
        exigir();
        try {
            var iv = new byte[12];
            RANDOM.nextBytes(iv);
            var c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(128, iv));
            var cifrado = c.doFinal(puro.getBytes(StandardCharsets.UTF_8));
            return PREFIXO + Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar", e);
        }
    }

    public String decifrar(String guardado) {
        exigir();
        if (guardado == null || !guardado.startsWith(PREFIXO)) throw new IllegalStateException("Segredo em formato desconhecido");
        try {
            var tudo = Base64.getDecoder().decode(guardado.substring(PREFIXO.length()));
            var c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(128, tudo, 0, 12));
            return new String(c.doFinal(tudo, 12, tudo.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("Não foi possível decifrar o segredo (a TOTP_ENCRYPTION_KEY mudou?)", e);
        }
    }

    private void exigir() {
        if (chave == null) throw new IllegalStateException("TOTP_ENCRYPTION_KEY não configurada");
    }
}

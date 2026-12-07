package br.com.tapeteskalke.dto;

import jakarta.validation.constraints.*;
import java.util.List;

public final class SegurancaDtos {
    private SegurancaDtos() {}

    /** Segunda etapa do login: o token intermediário e o código do app (ou um código de recuperação). */
    public record LoginDoisFatoresRequest(@NotBlank @Size(max = 2000) String token, @NotBlank @Size(max = 20) String codigo) {}

    public record SenhaRequest(@NotBlank @Size(max = 72) String senha) {}

    public record CodigoRequest(@NotBlank @Size(max = 20) String codigo) {}

    public record SenhaCodigoRequest(@NotBlank @Size(max = 72) String senha, @NotBlank @Size(max = 20) String codigo) {}

    /** Situação da verificação em duas etapas do próprio usuário. */
    public record DoisFatoresStatus(boolean ativo, boolean disponivel, boolean recomendado, long codigosRestantes) {}

    /** Início da ativação: a chave (para digitar à mão) e o endereço otpauth:// que vira o QR code. */
    public record DoisFatoresInicio(String segredo, String uri) {}

    /** Mostrados uma única vez: o usuário guarda num lugar seguro. */
    public record CodigosRecuperacao(List<String> codigos) {}
}

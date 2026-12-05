package br.com.tapeteskalke.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public final class EnvioDtos {
    private EnvioDtos() {}

    public record EnvioRequest(@NotBlank String vendaId, @Size(max = 150) String destinatario, @Pattern(regexp = "CORREIOS|OUTRA") String transportadora,
                               @Size(max = 40) String codigoRastreio, LocalDate dataPostagem, @DecimalMin("0") BigDecimal valorFrete, @Size(max = 2000) String observacoes) {}

    public record EnvioEditarRequest(@Size(max = 150) String destinatario, @Pattern(regexp = "CORREIOS|OUTRA") String transportadora,
                                     @Size(max = 40) String codigoRastreio, LocalDate dataPostagem, @DecimalMin("0") BigDecimal valorFrete, @Size(max = 2000) String observacoes) {}

    public record EventoRequest(@Pattern(regexp = "POSTADO|EM_TRANSITO|SAIU_PARA_ENTREGA|AGUARDANDO_RETIRADA|OCORRENCIA|EM_DEVOLUCAO|ENTREGUE|DEVOLVIDO") String situacao,
                                @Size(max = 255) String descricao, @Size(max = 120) String local, OffsetDateTime dataHora) {}

    public record CancelarEnvioRequest(@NotBlank @Size(max = 500) String motivo) {}

    public record EnvioResumo(String id, String vendaId, Long numeroVenda, String destinatario, String transportadora, String codigoRastreio, String situacao,
                              boolean finalizado, LocalDate dataPostagem, OffsetDateTime ultimaMovimentacaoEm, String ultimaDescricao, String linkCorreios) {}

    public record EventoResponse(String id, String origem, String situacao, String descricao, String local, OffsetDateTime dataHora) {}

    public record EnvioDetalhe(String id, String vendaId, Long numeroVenda, String clienteId, String cliente, String telefone, String destinatario, String produtos,
                               String transportadora, String codigoRastreio, String situacao, boolean finalizado, LocalDate dataPostagem, OffsetDateTime dataEntrega,
                               BigDecimal valorFrete, String observacoes, String token, String linkCorreios, String motivoCancelamento, List<EventoResponse> eventos) {}

    /** Página pública: só o primeiro nome e a cidade; nada de telefone, endereço, valores ou observações. */
    public record EventoPublico(String situacao, String descricao, String local, OffsetDateTime dataHora) {}

    public record RastreioPublico(String loja, String nome, String cidade, Long numeroVenda, String transportadora, String codigoRastreio, String situacao,
                                  LocalDate dataPostagem, OffsetDateTime dataEntrega, String linkCorreios, List<EventoPublico> eventos) {}
}

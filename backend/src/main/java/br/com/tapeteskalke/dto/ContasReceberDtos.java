package br.com.tapeteskalke.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public final class ContasReceberDtos {
    private ContasReceberDtos() {}

    /** Dados do crediário na venda: parcelas mensais a partir do primeiro vencimento. excederLimite = quem pode confirmou vender acima do limite. */
    public record CrediarioRequest(@NotNull @Min(1) @Max(24) Integer parcelas, @NotNull LocalDate primeiroVencimento, boolean excederLimite) {}

    /** situacao: ABERTA, VENCIDA (aberta com vencimento antes de hoje), PAGA ou CANCELADA. */
    public record ParcelaResponse(String id, String vendaId, Long numeroVenda, String clienteId, String cliente, String telefone, int numero, int totalParcelas,
                                  BigDecimal valor, BigDecimal valorPago, BigDecimal saldo, LocalDate vencimento, String status, String situacao,
                                  long diasAtraso, LocalDate pagoEm) {}

    public record ReceberRequest(@NotNull @DecimalMin("0.01") @Digits(integer = 13, fraction = 2) BigDecimal valor, @NotBlank String formaRecebimento,
                                 LocalDate data, @Size(max = 500) String observacoes) {}

    public record EstornoRequest(@NotBlank @Size(max = 500) String motivo) {}

    public record PagamentoResponse(String id, BigDecimal valor, String formaRecebimento, LocalDate dataPagamento, String observacoes,
                                    boolean estornado, OffsetDateTime estornadoEm, String motivoEstorno) {}

    public record Resumo(BigDecimal totalEmAberto, long vencidas, BigDecimal totalVencido, long venceEm3Dias, BigDecimal totalVenceEm3Dias) {}

    /** Crediário na ficha do cliente. limite nulo = sem limite; disponivel nulo = sem limite. */
    public record CrediarioCliente(BigDecimal limite, BigDecimal emAberto, BigDecimal vencido, BigDecimal disponivel) {}
}

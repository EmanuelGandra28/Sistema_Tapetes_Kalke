package br.com.tapeteskalke.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.Setter;

// Parcela do crediário da loja. "Vencida" não é gravada: é uma parcela ABERTA com vencimento antes de hoje.
@Entity
@Table(name = "parcela")
@Getter
@Setter
public class Parcela extends BaseAuditEntity {
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "id_venda", nullable = false) private Venda venda;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "id_cliente", nullable = false) private Cliente cliente;
    @Column(nullable = false) private int numero;
    @Column(name = "total_parcelas", nullable = false) private int totalParcelas;
    @Column(nullable = false, precision = 15, scale = 2) private BigDecimal valor;
    @Column(name = "valor_pago", nullable = false, precision = 15, scale = 2) private BigDecimal valorPago = BigDecimal.ZERO;
    @Column(nullable = false) private LocalDate vencimento;
    @Column(nullable = false, length = 20) private String status = "ABERTA";
    @Column(name = "pago_em") private LocalDate pagoEm;

    public BigDecimal saldo() {
        return valor.subtract(valorPago);
    }
}

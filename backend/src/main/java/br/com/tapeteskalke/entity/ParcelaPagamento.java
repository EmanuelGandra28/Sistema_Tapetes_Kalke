package br.com.tapeteskalke.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

// Um recebimento de parcela (inteiro ou parcial). O estorno não apaga o registro: marca como estornado, com o motivo.
@Entity
@Table(name = "parcela_pagamento")
@Getter
@Setter
public class ParcelaPagamento extends BaseAuditEntity {
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "id_parcela", nullable = false) private Parcela parcela;
    @Column(nullable = false, precision = 15, scale = 2) private BigDecimal valor;
    @Column(name = "forma_recebimento", nullable = false, length = 30) private String formaRecebimento;
    @Column(name = "data_pagamento", nullable = false) private LocalDate dataPagamento;
    @Column(length = 500) private String observacoes;
    @Column(nullable = false) private boolean estornado;
    @Column(name = "estornado_em") private OffsetDateTime estornadoEm;
    @Column(name = "estornado_por", length = 38) private String estornadoPor;
    @Column(name = "motivo_estorno", length = 500) private String motivoEstorno;
    // Chave enviada pela tela (Idempotency-Key): o mesmo envio repetido não lança o recebimento de novo.
    @Column(name = "idempotency_key", length = 80) private String idempotencyKey;
}

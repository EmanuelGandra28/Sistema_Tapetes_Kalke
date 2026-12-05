package br.com.tapeteskalke.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

// Envio de uma venda por transportadora (rastreio manual): a loja informa o código, a postagem e cada movimentação.
@Entity
@Table(name = "envio")
@Getter
@Setter
public class Envio extends BaseAuditEntity {
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "id_venda", nullable = false) private Venda venda;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "id_cliente", nullable = false) private Cliente cliente;
    @Column(nullable = false, length = 150) private String destinatario;
    @Column(nullable = false, length = 30) private String transportadora = "CORREIOS";
    @Column(name = "codigo_rastreio", length = 40) private String codigoRastreio;
    @Column(nullable = false, length = 30) private String situacao = "AGUARDANDO_POSTAGEM";
    @Column(nullable = false) private boolean finalizado;
    @Column(name = "data_postagem") private LocalDate dataPostagem;
    @Column(name = "data_entrega") private OffsetDateTime dataEntrega;
    @Column(name = "ultima_movimentacao_em") private OffsetDateTime ultimaMovimentacaoEm;
    @Column(name = "valor_frete", nullable = false, precision = 15, scale = 2) private BigDecimal valorFrete = BigDecimal.ZERO;
    @Column(columnDefinition = "TEXT") private String observacoes;
    @Column(name = "token_publico", length = 64, unique = true) private String tokenPublico;
    @Column(name = "cancelled_at") private OffsetDateTime cancelledAt;
    @Column(name = "cancelled_by", length = 38) private String cancelledBy;
    @Column(name = "motivo_cancelamento", columnDefinition = "TEXT") private String motivoCancelamento;
}

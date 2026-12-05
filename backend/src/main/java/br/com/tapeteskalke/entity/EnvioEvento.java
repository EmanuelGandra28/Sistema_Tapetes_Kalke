package br.com.tapeteskalke.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import lombok.Getter;
import lombok.Setter;

// Uma movimentação do envio (histórico), registrada à mão pela loja ou pelo próprio sistema (cadastro, cancelamento).
@Entity
@Table(name = "envio_evento")
@Getter
@Setter
public class EnvioEvento extends BaseAuditEntity {
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "id_envio", nullable = false) private Envio envio;
    @Column(nullable = false, length = 20) private String origem = "MANUAL";
    @Column(length = 30) private String situacao;
    @Column(nullable = false, length = 255) private String descricao;
    @Column(length = 120) private String local;
    @Column(name = "data_evento", nullable = false) private OffsetDateTime dataEvento;
}

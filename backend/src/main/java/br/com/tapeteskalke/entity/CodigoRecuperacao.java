package br.com.tapeteskalke.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

// Código de recuperação da verificação em duas etapas (uso único). Só o hash fica guardado.
@Entity
@Table(name = "usuario_codigo_recuperacao")
@Getter
@Setter
public class CodigoRecuperacao {
    @Id @Column(length = 38) private String id = UUID.randomUUID().toString();
    @Column(name = "id_usuario", nullable = false, length = 38) private String idUsuario;
    @Column(name = "codigo_hash", nullable = false, length = 100) private String codigoHash;
    @Column(name = "usado_em") private OffsetDateTime usadoEm;
    @Column(name = "created_at", nullable = false) private OffsetDateTime createdAt;
}

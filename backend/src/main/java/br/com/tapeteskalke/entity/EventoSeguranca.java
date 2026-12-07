package br.com.tapeteskalke.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

// Aviso de segurança mostrado ao Dono/Administrador (login bloqueado, código errado, acesso novo, troca de senha/2FA).
@Entity
@Table(name = "evento_seguranca")
@Getter
@Setter
public class EventoSeguranca {
    @Id @Column(length = 38) private String id = UUID.randomUUID().toString();
    @Column(nullable = false, length = 40) private String tipo;
    @Column(name = "id_usuario", length = 38) private String idUsuario;
    @Column(length = 180) private String email;
    @Column(length = 64) private String ip;
    @Column(length = 120) private String navegador;
    @Column(length = 300) private String detalhe;
    @Column(name = "criado_em", nullable = false) private OffsetDateTime criadoEm;
    @Column(name = "visto_em") private OffsetDateTime vistoEm;
    @Column(name = "visto_por", length = 38) private String vistoPor;
}

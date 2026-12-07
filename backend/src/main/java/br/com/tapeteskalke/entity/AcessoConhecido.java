package br.com.tapeteskalke.entity;

import jakarta.persistence.*;
import java.time.OffsetDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

// Combinação IP + navegador que já entrou com este usuário. Uma combinação nova gera aviso de segurança.
@Entity
@Table(name = "usuario_acesso_conhecido")
@Getter
@Setter
public class AcessoConhecido {
    @Id @Column(length = 38) private String id = UUID.randomUUID().toString();
    @Column(name = "id_usuario", nullable = false, length = 38) private String idUsuario;
    @Column(nullable = false, length = 64) private String ip;
    @Column(name = "navegador_hash", nullable = false, length = 64) private String navegadorHash;
    @Column(length = 120) private String navegador;
    @Column(name = "primeiro_acesso", nullable = false) private OffsetDateTime primeiroAcesso;
    @Column(name = "ultimo_acesso", nullable = false) private OffsetDateTime ultimoAcesso;
}

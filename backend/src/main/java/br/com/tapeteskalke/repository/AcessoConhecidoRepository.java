package br.com.tapeteskalke.repository;

import br.com.tapeteskalke.entity.AcessoConhecido;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AcessoConhecidoRepository extends JpaRepository<AcessoConhecido, String> {
    Optional<AcessoConhecido> findByIdUsuarioAndIpAndNavegadorHash(String idUsuario, String ip, String navegadorHash);

    boolean existsByIdUsuario(String idUsuario);
}

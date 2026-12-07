package br.com.tapeteskalke.repository;

import br.com.tapeteskalke.entity.CodigoRecuperacao;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface CodigoRecuperacaoRepository extends JpaRepository<CodigoRecuperacao, String> {
    List<CodigoRecuperacao> findByIdUsuarioAndUsadoEmIsNull(String idUsuario);

    long countByIdUsuarioAndUsadoEmIsNull(String idUsuario);

    @Modifying
    @Query("delete from CodigoRecuperacao c where c.idUsuario=:usuario")
    int apagarDoUsuario(@Param("usuario") String usuario);
}

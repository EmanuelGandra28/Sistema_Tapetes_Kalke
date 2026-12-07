package br.com.tapeteskalke.repository;

import br.com.tapeteskalke.entity.EventoSeguranca;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface EventoSegurancaRepository extends JpaRepository<EventoSeguranca, String> {
    @Query("select e from EventoSeguranca e where (:pendentes=false or e.vistoEm is null) order by e.criadoEm desc")
    List<EventoSeguranca> recentes(@Param("pendentes") boolean pendentes, Pageable limite);

    long countByVistoEmIsNull();

    @Modifying
    @Query("update EventoSeguranca e set e.vistoEm=:agora, e.vistoPor=:usuario where e.vistoEm is null")
    int marcarTodosVistos(@Param("agora") OffsetDateTime agora, @Param("usuario") String usuario);
}

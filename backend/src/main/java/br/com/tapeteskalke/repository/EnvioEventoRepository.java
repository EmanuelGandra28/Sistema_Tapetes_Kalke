package br.com.tapeteskalke.repository;

import br.com.tapeteskalke.entity.EnvioEvento;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnvioEventoRepository extends JpaRepository<EnvioEvento, String> {
    @Query("select e from EnvioEvento e where e.envio.id=:envioId order by e.dataEvento desc, e.createdAt desc")
    List<EnvioEvento> doEnvio(@Param("envioId") String envioId);
}

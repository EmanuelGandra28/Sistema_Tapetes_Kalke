package br.com.tapeteskalke.repository;

import br.com.tapeteskalke.entity.Envio;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EnvioRepository extends JpaRepository<Envio, String> {
    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query("select e from Envio e where e.id=:id")
    Optional<Envio> detail(@Param("id") String id);

    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query("select e from Envio e where e.tokenPublico=:token")
    Optional<Envio> porToken(@Param("token") String token);

    String FILTRO = " (:situacao='' or e.situacao=:situacao) and (:termo='' or lower(e.destinatario) like concat('%',:termo,'%') or lower(coalesce(e.codigoRastreio,'')) like concat('%',:termo,'%') or cast(e.venda.numeroVenda as String)=:termo)";

    // Em andamento: o que está parado há mais tempo vem primeiro.
    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query(value = "select e from Envio e where e.finalizado=false and" + FILTRO + " order by coalesce(e.ultimaMovimentacaoEm, e.createdAt) asc",
            countQuery = "select count(e) from Envio e where e.finalizado=false and" + FILTRO)
    Page<Envio> emAndamento(@Param("situacao") String situacao, @Param("termo") String termo, Pageable pageable);

    // Concluídos (entregues, devolvidos e cancelados): os mais recentes primeiro.
    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query(value = "select e from Envio e where e.finalizado=true and" + FILTRO + " order by e.updatedAt desc",
            countQuery = "select count(e) from Envio e where e.finalizado=true and" + FILTRO)
    Page<Envio> concluidos(@Param("situacao") String situacao, @Param("termo") String termo, Pageable pageable);

    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query("select e from Envio e where e.venda.id=:vendaId order by e.createdAt")
    List<Envio> daVenda(@Param("vendaId") String vendaId);

    Optional<Envio> findByTransportadoraAndCodigoRastreio(String transportadora, String codigoRastreio);
}

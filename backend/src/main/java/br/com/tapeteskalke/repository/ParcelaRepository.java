package br.com.tapeteskalke.repository;

import br.com.tapeteskalke.entity.Parcela;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ParcelaRepository extends JpaRepository<Parcela, String> {
    // Filtros da tela: status ABERTA/PAGA/CANCELADA ('' = todas), só vencidas (ABERTA com vencimento antes de hoje), cliente ('' = todos)
    // e período de vencimento (o serviço manda datas extremas quando não há período, para não passar parâmetro nulo ao Postgres).
    String FILTRO = " (:status='' or p.status=:status) and (:vencidas=false or (p.status='ABERTA' and p.vencimento < :hoje)) and (:clienteId='' or p.cliente.id=:clienteId)"
            + " and p.vencimento between :de and :ate";

    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query(value = "select p from Parcela p where" + FILTRO + " order by p.vencimento asc, p.venda.numeroVenda asc, p.numero asc",
            countQuery = "select count(p) from Parcela p where" + FILTRO)
    Page<Parcela> buscar(@Param("status") String status, @Param("vencidas") boolean vencidas, @Param("hoje") LocalDate hoje, @Param("clienteId") String clienteId,
                         @Param("de") LocalDate de, @Param("ate") LocalDate ate, Pageable pageable);

    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query("select p from Parcela p where" + FILTRO + " order by p.vencimento asc, p.venda.numeroVenda asc, p.numero asc")
    List<Parcela> todas(@Param("status") String status, @Param("vencidas") boolean vencidas, @Param("hoje") LocalDate hoje, @Param("clienteId") String clienteId,
                        @Param("de") LocalDate de, @Param("ate") LocalDate ate);

    @Query("select p from Parcela p where p.venda.id=:vendaId order by p.numero")
    List<Parcela> daVenda(@Param("vendaId") String vendaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query("select p from Parcela p where p.id=:id")
    Optional<Parcela> travada(@Param("id") String id);

    @EntityGraph(attributePaths = {"venda", "cliente"})
    @Query("select p from Parcela p where p.id=:id")
    Optional<Parcela> detalhe(@Param("id") String id);

    @Query("select coalesce(sum(p.valor - p.valorPago), 0) from Parcela p where p.status='ABERTA' and p.cliente.id=:clienteId")
    BigDecimal emAbertoDoCliente(@Param("clienteId") String clienteId);

    @Query("select coalesce(sum(p.valor - p.valorPago), 0) from Parcela p where p.status='ABERTA' and p.cliente.id=:clienteId and p.vencimento < :hoje")
    BigDecimal vencidoDoCliente(@Param("clienteId") String clienteId, @Param("hoje") LocalDate hoje);

    // Totais do quadro de resumo e do aviso do Dashboard: [quantidade, saldo].
    @Query("select count(p), coalesce(sum(p.valor - p.valorPago), 0) from Parcela p where p.status='ABERTA' and p.vencimento between :de and :ate")
    List<Object[]> abertasEntre(@Param("de") LocalDate de, @Param("ate") LocalDate ate);
}

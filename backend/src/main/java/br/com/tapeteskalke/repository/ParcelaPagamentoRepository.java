package br.com.tapeteskalke.repository;

import br.com.tapeteskalke.entity.ParcelaPagamento;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface ParcelaPagamentoRepository extends JpaRepository<ParcelaPagamento, String> {
    @Query("select x from ParcelaPagamento x where x.parcela.id=:parcelaId order by x.dataPagamento desc, x.createdAt desc")
    List<ParcelaPagamento> daParcela(@Param("parcelaId") String parcelaId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select x from ParcelaPagamento x join fetch x.parcela where x.id=:id")
    Optional<ParcelaPagamento> travado(@Param("id") String id);

    Optional<ParcelaPagamento> findByIdempotencyKey(String idempotencyKey);
}

package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.dto.OperacaoDtos.CompraItem;
import br.com.tapeteskalke.dto.OperacaoDtos.CompraRequest;
import br.com.tapeteskalke.entity.Compra;
import br.com.tapeteskalke.entity.Fornecedor;
import br.com.tapeteskalke.entity.Produto;
import br.com.tapeteskalke.repository.CompraRepository;
import br.com.tapeteskalke.repository.FornecedorRepository;
import br.com.tapeteskalke.security.CurrentUser;
import br.com.tapeteskalke.security.UserPrincipal;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CompraServiceTest {
    private final CompraRepository compras = mock(CompraRepository.class);
    private final FornecedorRepository fornecedores = mock(FornecedorRepository.class);
    private final ProdutoService produtos = mock(ProdutoService.class);
    private final EstoqueService estoque = mock(EstoqueService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final NumeroService numeros = mock(NumeroService.class);
    private final CompraService service = new CompraService(compras, fornecedores, produtos, estoque, mock(PermissionService.class), current,
            Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneId.of("America/Sao_Paulo")), numeros);

    @Test
    void compraRecebeNumeroSequencialEDaEntradaNoEstoque() {
        when(current.require()).thenReturn(new UserPrincipal("u1", "a@b.com", "ADMINISTRADOR"));
        var fornecedor = new Fornecedor();
        fornecedor.setId("f1");
        fornecedor.setNomeEmpresa("Fios SA");
        when(fornecedores.findById("f1")).thenReturn(Optional.of(fornecedor));
        var malha = new Produto();
        malha.setId("m1");
        malha.setNome("Malha");
        when(produtos.locked("m1")).thenReturn(malha);
        when(numeros.nextCompra()).thenReturn(42L);
        when(compras.save(any(Compra.class))).thenAnswer(i -> i.getArgument(0));

        var r = service.create(new CompraRequest("f1", null, LocalDate.of(2026, 12, 5),
                List.of(new CompraItem("m1", "PRODUCAO", new BigDecimal("3"), new BigDecimal("12.50"))), null));

        assertEquals(42L, r.numeroCompra());
        assertEquals("Fios SA", r.fornecedor());
        assertEquals(0, new BigDecimal("37.50").compareTo(r.total()));
        verify(estoque).change(eq(malha), eq("PRODUCAO"), eq(new BigDecimal("3")), eq("ENTRADA_COMPRA"), eq("COMPRA"), any(), eq("Compra"));
    }
}

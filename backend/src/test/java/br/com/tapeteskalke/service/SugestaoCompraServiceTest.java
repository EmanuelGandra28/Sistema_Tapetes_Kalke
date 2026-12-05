package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.dto.OperacaoDtos.CompraRequest;
import br.com.tapeteskalke.dto.OperacaoDtos.CompraResponse;
import br.com.tapeteskalke.entity.Fornecedor;
import br.com.tapeteskalke.entity.Produto;
import br.com.tapeteskalke.exception.AccessDeniedBusinessException;
import br.com.tapeteskalke.repository.OrdemProducaoRepository;
import br.com.tapeteskalke.repository.ProdutoRepository;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class SugestaoCompraServiceTest {
    private final ProdutoRepository produtos = mock(ProdutoRepository.class);
    private final OrdemProducaoRepository ordens = mock(OrdemProducaoRepository.class);
    private final CompraService compras = mock(CompraService.class);
    private final PermissionService permissions = mock(PermissionService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final SugestaoCompraService service = new SugestaoCompraService(produtos, ordens, compras, permissions, clock);

    private Produto materia(String id, String nome, String saldo, String minimo, String custo) {
        var p = new Produto();
        p.setId(id);
        p.setNome(nome);
        p.setUnidadeMedida("KG");
        p.setEstoqueProducao(new BigDecimal(saldo));
        p.setEstoqueMinimoProducao(new BigDecimal(minimo));
        p.setPrecoCusto(new BigDecimal(custo));
        return p;
    }

    @Test
    void listaSoOQueFaltaSomandoOrdensAbertasEMinimo() {
        var malha = materia("m1", "Malha", "10", "5", "12.50");
        var fornecedor = new Fornecedor();
        fornecedor.setId("f1");
        fornecedor.setNomeEmpresa("Fios SA");
        malha.setFornecedorPrincipal(fornecedor);
        var linha = materia("m2", "Linha", "20", "5", "3.00");
        var barbante = materia("m3", "Barbante", "0", "2", "1.00");
        when(produtos.materiasPrimasAtivas()).thenReturn(List.of(linha, malha, barbante));
        when(ordens.comprometidoPorMateria()).thenReturn(List.<Object[]>of(new Object[]{"m1", new BigDecimal("8")}, new Object[]{"m2", new BigDecimal("2")}));

        var lista = service.calcular();

        assertEquals(2, lista.size());
        var primeiro = lista.get(0);
        assertEquals("Malha", primeiro.nome());
        assertEquals(new BigDecimal("8"), primeiro.comprometido());
        assertEquals(0, new BigDecimal("3").compareTo(primeiro.falta()));
        assertEquals(0, new BigDecimal("37.50").compareTo(primeiro.custoEstimado()));
        assertEquals("Fios SA", primeiro.fornecedor());
        assertEquals("f1", primeiro.fornecedorId());
        assertEquals("Barbante", lista.get(1).nome());
        assertNull(lista.get(1).fornecedorId());
        assertEquals(0, new BigDecimal("2").compareTo(lista.get(1).falta()));
    }

    private SugestaoCompraService.ItemGerar item(String produto, String fornecedor, String qtd, String custo) {
        return new SugestaoCompraService.ItemGerar(produto, fornecedor, new BigDecimal(qtd), new BigDecimal(custo));
    }

    @Test
    void gerarCriaUmaCompraPorFornecedorPeloServicoDeCompras() {
        when(compras.create(any())).thenReturn(new CompraResponse("c1", 7L, LocalDate.of(2026, 12, 5), "Fios SA", BigDecimal.TEN, "FINALIZADA"),
                new CompraResponse("c2", 8L, LocalDate.of(2026, 12, 5), "Linhas Ltda", BigDecimal.ONE, "FINALIZADA"));

        var criadas = service.gerarCompras(new SugestaoCompraService.GerarComprasRequest(null, List.of(
                item("m1", "f1", "3", "12.50"), item("m2", "f2", "1.5", "3.00"), item("m3", "f1", "2", "1.00"))));

        verify(permissions).action("compras_criar");
        var captor = ArgumentCaptor.forClass(CompraRequest.class);
        verify(compras, times(2)).create(captor.capture());
        var primeira = captor.getAllValues().get(0);
        assertEquals("f1", primeira.fornecedorId());
        assertEquals(LocalDate.of(2026, 12, 5), primeira.dataCompra());
        assertEquals(2, primeira.itens().size());
        assertEquals(List.of("m1", "m3"), primeira.itens().stream().map(i -> i.produtoId()).toList());
        assertTrue(primeira.itens().stream().allMatch(i -> "PRODUCAO".equals(i.destinoEstoque())));
        assertEquals(0, new BigDecimal("12.50").compareTo(primeira.itens().get(0).precoUnitario()));
        assertEquals(SugestaoCompraService.OBSERVACAO, primeira.observacoes());
        var segunda = captor.getAllValues().get(1);
        assertEquals("f2", segunda.fornecedorId());
        assertEquals(List.of("m2"), segunda.itens().stream().map(i -> i.produtoId()).toList());
        assertEquals(List.of(7L, 8L), criadas.stream().map(CompraResponse::numeroCompra).toList());
    }

    @Test
    void gerarRespeitaADataInformada() {
        when(compras.create(any())).thenReturn(new CompraResponse("c1", 1L, LocalDate.of(2026, 12, 1), "Fios SA", BigDecimal.TEN, "FINALIZADA"));
        service.gerarCompras(new SugestaoCompraService.GerarComprasRequest(LocalDate.of(2026, 12, 1), List.of(item("m1", "f1", "1", "2"))));
        var captor = ArgumentCaptor.forClass(CompraRequest.class);
        verify(compras).create(captor.capture());
        assertEquals(LocalDate.of(2026, 12, 1), captor.getValue().dataCompra());
    }

    @Test
    void gerarSemPermissaoDeCriarCompraNaoCriaNada() {
        doThrow(new AccessDeniedBusinessException("Sem permissão para: compras_criar")).when(permissions).action("compras_criar");
        assertThrows(AccessDeniedBusinessException.class,
                () -> service.gerarCompras(new SugestaoCompraService.GerarComprasRequest(null, List.of(item("m1", "f1", "1", "2")))));
        verifyNoInteractions(compras);
    }
}

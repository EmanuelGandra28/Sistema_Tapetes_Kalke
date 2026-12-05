package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.entity.*;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.repository.*;
import br.com.tapeteskalke.security.CurrentUser;
import br.com.tapeteskalke.security.UserPrincipal;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProducaoServiceTest {
    private final OrdemProducaoRepository ordens = mock(OrdemProducaoRepository.class);
    private final ProdutoService produtos = mock(ProdutoService.class);
    private final EstoqueService estoque = mock(EstoqueService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final NumeroService numeros = mock(NumeroService.class);
    private final ProdutoComponenteRepository fichas = mock(ProdutoComponenteRepository.class);
    private final ProducaoService service = new ProducaoService(ordens, produtos, mock(ClienteService.class), mock(FornecedorRepository.class), estoque,
            mock(PermissionService.class), current, numeros, Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneId.of("America/Sao_Paulo")), fichas);
    private Produto tapete;
    private Produto malha;
    private Venda venda;
    private VendaItem item;

    @BeforeEach
    void setUp() {
        when(current.require()).thenReturn(new UserPrincipal("u1", "a@b.com", "VENDEDOR"));
        when(numeros.nextOrdem()).thenReturn(30L);
        when(ordens.save(any(OrdemProducao.class))).thenAnswer(i -> i.getArgument(0));
        tapete = new Produto(); tapete.setId("p1"); tapete.setNome("Kilim");
        malha = new Produto(); malha.setId("m1"); malha.setNome("Malha"); malha.setUnidadeMedida("KG");
        var c = new ProdutoComponente(); c.setProduto(tapete); c.setMateriaPrima(malha); c.setQuantidade(new BigDecimal("0.800"));
        when(fichas.fichaDe("p1")).thenReturn(List.of(c));
        venda = new Venda(); venda.setId("v1"); venda.setNumeroVenda(12L); venda.setStatus("FINALIZADA"); venda.setCliente(new Cliente());
        item = new VendaItem(); item.setId("i1"); item.setProduto(tapete); item.setQuantidade(new BigDecimal("2"));
        item.setSobMedida(true); item.setLarguraM(new BigDecimal("1.50")); item.setComprimentoM(new BigDecimal("2.00"));
        item.setAreaM2(new BigDecimal("3.0000")); item.setPrecoM2(new BigDecimal("80.00"));
    }

    @Test
    void encomendaDaVendaUsaAFichaPorM2VezesAreaVezesQuantidade() {
        var o = service.encomendaDaVenda(venda, item);
        assertEquals("ENCOMENDA", o.getTipoOrdem());
        assertEquals("VENDA", o.getOrigem());
        assertSame(venda, o.getVenda());
        assertEquals("i1", o.getVendaItemId());
        assertEquals(new BigDecimal("4.800"), o.getMateriasPrimas().get(0).getQuantidadeUsada()); // 0,8 × 3 m² × 2
        assertTrue(o.getObservacoes().contains("venda nº 12"));
        assertTrue(o.getObservacoes().contains("1,50 × 2,00 m"));
    }

    @Test
    void finalizarEncomendaDaVendaConsomeMateriaPrimaMasNaoEntraNoEstoqueComercial() {
        var o = service.encomendaDaVenda(venda, item);
        o.setId("o1");
        when(ordens.detail("o1")).thenReturn(Optional.of(o));
        when(produtos.locked("p1")).thenReturn(tapete);
        when(produtos.locked("m1")).thenReturn(malha);
        service.finish("o1");
        verify(estoque).change(eq(malha), eq("PRODUCAO"), eq(new BigDecimal("-4.800")), eq("CONSUMO_PRODUCAO"), any(), any(), any());
        verify(estoque, never()).change(any(), eq("COMERCIAL"), any(), any(), any(), any(), any());
        assertEquals("FINALIZADA", o.getStatus());
    }

    @Test
    void ordemDeVendaAtivaSoECanceladaPelaVenda() {
        var o = service.encomendaDaVenda(venda, item);
        o.setId("o1");
        when(ordens.detail("o1")).thenReturn(Optional.of(o));
        var e = assertThrows(BusinessException.class, () -> service.cancel("o1", new br.com.tapeteskalke.dto.OperacaoDtos.CancelarRequest("x")));
        assertEquals("ORDEM_DE_VENDA", e.code());
    }

    @Test
    void cancelarVendaCancelaEncomendaAbertaEDevolveAoEstoqueAJaProduzida() {
        var aberta = service.encomendaDaVenda(venda, item);
        var pronta = service.encomendaDaVenda(venda, item);
        pronta.setStatus("FINALIZADA");
        when(ordens.daVenda("v1")).thenReturn(List.of(aberta, pronta));
        service.cancelarEncomendasDaVenda(venda, Map.of("p1", tapete));
        assertEquals("CANCELADA", aberta.getStatus());
        verify(estoque).change(eq(tapete), eq("COMERCIAL"), eq(new BigDecimal("2")), eq("ESTORNO_VENDA"), eq("CANCELAMENTO"), eq("v1"), any());
    }
}

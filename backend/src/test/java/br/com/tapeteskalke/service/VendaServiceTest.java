package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.dto.OperacaoDtos.VendaItem;
import br.com.tapeteskalke.dto.OperacaoDtos.VendaRequest;
import br.com.tapeteskalke.entity.Cliente;
import br.com.tapeteskalke.entity.Produto;
import br.com.tapeteskalke.entity.Venda;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.repository.*;
import br.com.tapeteskalke.security.CurrentUser;
import br.com.tapeteskalke.security.UserPrincipal;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class VendaServiceTest {
    private final VendaRepository vendas = mock(VendaRepository.class);
    private final ClienteService clientes = mock(ClienteService.class);
    private final ProdutoService produtos = mock(ProdutoService.class);
    private final EstoqueService estoque = mock(EstoqueService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final NumeroService numeros = mock(NumeroService.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-10-27T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final FuncionarioRepository funcionarios = mock(FuncionarioRepository.class);
    private final ProducaoService producao = mock(ProducaoService.class);
    private final ContasReceberService contas = mock(ContasReceberService.class);
    private final VendaService service = new VendaService(vendas, clientes, produtos, funcionarios, estoque,
            mock(PermissionService.class), current, numeros, clock, mock(EntregaRepository.class), mock(ClienteRepository.class), mock(CodigoService.class), producao, mock(EnvioService.class), contas);
    private Produto tapete;

    @BeforeEach
    void setUp() {
        when(current.require()).thenReturn(new UserPrincipal("u1", "a@b.com", "VENDEDOR"));
        when(vendas.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());
        var cliente = new Cliente();
        cliente.setId("c1");
        cliente.setNome("Maria");
        when(clientes.active("c1")).thenReturn(cliente);
        when(vendas.finalizedByClient("c1")).thenReturn(List.of());
        when(numeros.nextVenda()).thenReturn(10L);
        when(vendas.save(any(Venda.class))).thenAnswer(i -> i.getArgument(0));
        tapete = new Produto();
        tapete.setId("p1");
        tapete.setNome("Tapete");
        tapete.setUnidadeMedida("UNIDADE");
        tapete.setPrecoVenda(new BigDecimal("99.90"));
        tapete.setPrecoCusto(new BigDecimal("40.00"));
        when(produtos.locked("p1")).thenReturn(tapete);
    }

    private VendaRequest venda(String desconto, String quantidade) {
        return new VendaRequest("c1", null, null, new BigDecimal(desconto), "PIX", List.of(new VendaItem("p1", new BigDecimal(quantidade))), null);
    }

    @Test
    void servidorCalculaTotalComPrecoDoCadastroEDataDaLoja() {
        var r = service.create(venda("9.80", "2"), "k1");
        assertEquals(new BigDecimal("199.80"), r.subtotal());
        assertEquals(new BigDecimal("190.00"), r.total());
        assertEquals(LocalDate.of(2026, 10, 27), r.dataVenda());
        verify(estoque).change(eq(tapete), eq("COMERCIAL"), eq(new BigDecimal("-2")), eq("SAIDA_VENDA"), eq("VENDA"), any(), any());
    }

    @Test
    void recusaProdutoSemPreco() {
        tapete.setPrecoVenda(BigDecimal.ZERO);
        var e = assertThrows(BusinessException.class, () -> service.create(venda("0", "1"), "k1"));
        assertEquals("PRODUTO_SEM_PRECO", e.code());
        verifyNoInteractions(estoque);
    }

    @Test
    void recusaDescontoMaiorQueSubtotal() {
        var e = assertThrows(BusinessException.class, () -> service.create(venda("100.00", "1"), "k1"));
        assertEquals("DESCONTO_INVALIDO", e.code());
    }

    @Test
    void chaveRepetidaDoMesmoUsuarioDevolveAVendaOriginal() {
        var original = new Venda();
        original.setId("v1");
        original.setCreatedBy("u1");
        original.setCliente(clientes.active("c1"));
        when(vendas.findByIdempotencyKey("k1")).thenReturn(Optional.of(original));
        assertEquals("v1", service.create(venda("0", "1"), "k1").id());
        verify(vendas, never()).save(any());
    }

    @Test
    void chaveDeOutroUsuarioGeraConflito() {
        var original = new Venda();
        original.setCreatedBy("outro");
        when(vendas.findByIdempotencyKey("k1")).thenReturn(Optional.of(original));
        var e = assertThrows(BusinessException.class, () -> service.create(venda("0", "1"), "k1"));
        assertEquals("IDEMPOTENCY_KEY_EM_USO", e.code());
    }

    @Test
    void registraComoVendedorOFuncionarioAtivoComOEmailDoUsuario() {
        var f = new br.com.tapeteskalke.entity.Funcionario();
        f.setId("f1");
        f.setNome("Joana");
        when(funcionarios.ativosPorEmail("a@b.com")).thenReturn(List.of(f));
        service.create(venda("0", "1"), "k1");
        var salva = org.mockito.ArgumentCaptor.forClass(Venda.class);
        verify(vendas).save(salva.capture());
        assertSame(f, salva.getValue().getVendedor());
    }

    @Test
    void vendaSemFuncionarioLigadoFicaSemVendedor() {
        when(funcionarios.ativosPorEmail("a@b.com")).thenReturn(List.of());
        service.create(venda("0", "1"), "k1");
        var salva = org.mockito.ArgumentCaptor.forClass(Venda.class);
        verify(vendas).save(salva.capture());
        assertNull(salva.getValue().getVendedor());
    }

    // ---- Tapete sob medida ----
    private VendaRequest sobMedida(String largura, String comprimento, String quantidade) {
        return new VendaRequest("c1", null, null, BigDecimal.ZERO, "PIX",
                List.of(new VendaItem("p1", new BigDecimal(quantidade), largura == null ? null : new BigDecimal(largura), comprimento == null ? null : new BigDecimal(comprimento))), null);
    }

    @Test
    void sobMedidaCalculaPeloM2NaoBaixaEstoqueEAbreOrdemDaVenda() {
        tapete.setPrecoM2(new BigDecimal("80.00"));
        var r = service.create(sobMedida("1.50", "2.00", "1"), "k1");
        assertEquals(new BigDecimal("240.00"), r.total());
        var salva = org.mockito.ArgumentCaptor.forClass(Venda.class);
        verify(vendas).save(salva.capture());
        var item = salva.getValue().getItens().get(0);
        assertTrue(item.isSobMedida());
        assertEquals(new BigDecimal("3.0000"), item.getAreaM2());
        assertEquals(new BigDecimal("80.00"), item.getPrecoM2());
        assertEquals(new BigDecimal("240.00"), item.getPrecoUnitario());
        verify(producao).encomendaDaVenda(salva.getValue(), item);
        verify(estoque, never()).change(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void sobMedidaComDuasPecasMultiplicaOPrecoArredondado() {
        tapete.setPrecoM2(new BigDecimal("49.90"));
        var r = service.create(sobMedida("1.33", "1.77", "2"), "k1");
        // 1,33 × 1,77 = 2,3541 m² × 49,90 = 117,47 por peça
        assertEquals(new BigDecimal("234.94"), r.subtotal());
    }

    @Test
    void sobMedidaSemPrecoM2NoProdutoERecusada() {
        var e = assertThrows(BusinessException.class, () -> service.create(sobMedida("1.00", "1.00", "1"), "k1"));
        assertEquals("PRODUTO_SEM_PRECO_M2", e.code());
        verifyNoInteractions(producao);
    }

    @Test
    void cancelarVendaSobMedidaNaoDevolveAoEstoqueECancelaAEncomenda() {
        tapete.setPrecoM2(new BigDecimal("80.00"));
        service.create(sobMedida("1.00", "2.00", "1"), "k1");
        var salva = org.mockito.ArgumentCaptor.forClass(Venda.class);
        verify(vendas).save(salva.capture());
        var v = salva.getValue();
        v.setId("v9");
        when(vendas.detail("v9")).thenReturn(Optional.of(v));
        service.cancel("v9", new br.com.tapeteskalke.dto.OperacaoDtos.CancelarRequest("desistiu"));
        verify(estoque, never()).change(any(), eq("COMERCIAL"), any(), eq("ESTORNO_VENDA"), any(), any(), any());
        verify(producao).cancelarEncomendasDaVenda(eq(v), any());
        assertEquals("CANCELADA", v.getStatus());
        // A linha da venda é travada antes de ler o status; cancelar de novo é recusado (sem estorno em dobro).
        var ordem = inOrder(vendas);
        ordem.verify(vendas).travar("v9");
        ordem.verify(vendas).detail("v9");
        assertEquals("VENDA_NAO_CANCELAVEL", assertThrows(BusinessException.class, () -> service.cancel("v9", new br.com.tapeteskalke.dto.OperacaoDtos.CancelarRequest("de novo"))).code());
        verify(producao, times(1)).cancelarEncomendasDaVenda(eq(v), any());
    }

    @Test
    void vendaNoCrediarioConfereOLimiteAntesDeGravarEGeraAsParcelas() {
        var c = new br.com.tapeteskalke.dto.ContasReceberDtos.CrediarioRequest(3, LocalDate.of(2026, 11, 27), false);
        var r = new VendaRequest("c1", null, null, BigDecimal.ZERO, "CREDIARIO", List.of(new VendaItem("p1", new BigDecimal("1"))), null, c);
        service.create(r, "k1");
        var ordem = inOrder(contas, vendas);
        ordem.verify(contas).validar(any(Cliente.class), eq(new BigDecimal("99.90")), eq(LocalDate.of(2026, 10, 27)), eq(c));
        ordem.verify(vendas).save(any(Venda.class));
        ordem.verify(contas).gerarParcelas(any(Venda.class), eq(c));
    }

    @Test
    void vendaForaDoCrediarioNaoGeraParcelasECancelamentoCancelaAsParcelas() {
        service.create(venda("0", "1"), "k1");
        verify(contas, never()).validar(any(), any(), any(), any());
        verify(contas, never()).gerarParcelas(any(), any());
        var salva = org.mockito.ArgumentCaptor.forClass(Venda.class);
        verify(vendas).save(salva.capture());
        var v = salva.getValue();
        v.setId("v8");
        when(vendas.detail("v8")).thenReturn(Optional.of(v));
        service.cancel("v8", new br.com.tapeteskalke.dto.OperacaoDtos.CancelarRequest("desistiu"));
        verify(contas).cancelarDaVenda(v);
    }
}

package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.dto.ContasReceberDtos.*;
import br.com.tapeteskalke.entity.*;
import br.com.tapeteskalke.exception.AccessDeniedBusinessException;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.repository.ParcelaPagamentoRepository;
import br.com.tapeteskalke.repository.ParcelaRepository;
import br.com.tapeteskalke.security.CurrentUser;
import br.com.tapeteskalke.security.UserPrincipal;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ContasReceberServiceTest {
    private final ParcelaRepository parcelas = mock(ParcelaRepository.class);
    private final ParcelaPagamentoRepository pagamentos = mock(ParcelaPagamentoRepository.class);
    private final PermissionService permissions = mock(PermissionService.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final ContasReceberService service = new ContasReceberService(parcelas, pagamentos, permissions, mock(CodigoService.class), current, clock);
    private Cliente cliente;
    private Venda venda;

    @BeforeEach
    void setUp() {
        when(current.require()).thenReturn(new UserPrincipal("u1", "a@b.com", "GERENTE"));
        cliente = new Cliente(); cliente.setId("c1"); cliente.setNome("Maria"); cliente.setTelefone("27999990000");
        venda = new Venda(); venda.setId("v1"); venda.setNumeroVenda(20L); venda.setCliente(cliente); venda.setDataVenda(LocalDate.of(2026, 12, 5));
        when(parcelas.save(any(Parcela.class))).thenAnswer(i -> i.getArgument(0));
        when(parcelas.emAbertoDoCliente("c1")).thenReturn(BigDecimal.ZERO);
    }

    private static BigDecimal r(String v) { return new BigDecimal(v); }

    private Parcela parcela(String valor, String pago, String status) {
        var p = new Parcela(); p.setId("p1"); p.setVenda(venda); p.setCliente(cliente); p.setNumero(1); p.setTotalParcelas(3);
        p.setValor(r(valor)); p.setValorPago(r(pago)); p.setStatus(status); p.setVencimento(LocalDate.of(2026, 12, 10));
        when(parcelas.travada("p1")).thenReturn(Optional.of(p));
        return p;
    }

    @Test
    void centavosQueSobramVaoNaPrimeiraParcela() {
        assertEquals(List.of(r("33.34"), r("33.33"), r("33.33")), ContasReceberService.dividir(r("100.00"), 3));
        assertEquals(List.of(r("100.00")), ContasReceberService.dividir(r("100.00"), 1));
        assertEquals(List.of(r("0.04"), r("0.03"), r("0.03")), ContasReceberService.dividir(r("0.10"), 3));
    }

    @Test
    void geraParcelasMensaisAPartirDoPrimeiroVencimento() {
        venda.setTotalVenda(r("1000.00"));
        var lista = service.gerarParcelas(venda, new CrediarioRequest(3, LocalDate.of(2027, 1, 31), false));
        assertEquals(3, lista.size());
        assertEquals(LocalDate.of(2027, 1, 31), lista.get(0).getVencimento());
        assertEquals(LocalDate.of(2027, 2, 28), lista.get(1).getVencimento()); // fevereiro sem dia 31: último dia do mês
        assertEquals(LocalDate.of(2027, 3, 31), lista.get(2).getVencimento());
        assertEquals(r("333.34"), lista.get(0).getValor());
        assertTrue(lista.stream().allMatch(p -> p.getTotalParcelas() == 3 && "ABERTA".equals(p.getStatus())));
    }

    @Test
    void validaParcelasEVencimento() {
        var hoje = LocalDate.of(2026, 12, 5);
        assertEquals("CREDIARIO_OBRIGATORIO", assertThrows(BusinessException.class, () -> service.validar(cliente, r("100"), hoje, null)).code());
        assertEquals("PARCELAS_INVALIDAS", assertThrows(BusinessException.class, () -> service.validar(cliente, r("100"), hoje, new CrediarioRequest(25, hoje, false))).code());
        assertEquals("VENCIMENTO_INVALIDO", assertThrows(BusinessException.class, () -> service.validar(cliente, r("100"), hoje, new CrediarioRequest(2, hoje.minusDays(1), false))).code());
        assertEquals("CREDIARIO_SEM_VALOR", assertThrows(BusinessException.class, () -> service.validar(cliente, r("0.02"), hoje, new CrediarioRequest(3, hoje, false))).code());
        assertDoesNotThrow(() -> service.validar(cliente, r("100"), hoje, new CrediarioRequest(3, hoje.plusMonths(1), false)));
    }

    @Test
    void limiteDeCreditoBloqueiaEQuemTemPermissaoPodeConfirmar() {
        var hoje = LocalDate.of(2026, 12, 5);
        cliente.setLimiteCredito(r("1000.00"));
        when(parcelas.emAbertoDoCliente("c1")).thenReturn(r("800.00"));
        var c = new CrediarioRequest(2, hoje.plusMonths(1), false);
        assertDoesNotThrow(() -> service.validar(cliente, r("200.00"), hoje, c)); // 800 + 200 = limite exato
        var ex = assertThrows(BusinessException.class, () -> service.validar(cliente, r("200.01"), hoje, c));
        assertEquals("LIMITE_CREDITO_EXCEDIDO", ex.code());
        assertTrue(ex.getMessage().contains("R$ 1.000,00"));
        var confirmado = new CrediarioRequest(2, hoje.plusMonths(1), true);
        when(permissions.pode("crediario_exceder_limite")).thenReturn(false);
        assertThrows(AccessDeniedBusinessException.class, () -> service.validar(cliente, r("500"), hoje, confirmado));
        when(permissions.pode("crediario_exceder_limite")).thenReturn(true);
        assertDoesNotThrow(() -> service.validar(cliente, r("500"), hoje, confirmado));
    }

    @Test
    void recebimentoParcialEDepoisOTotalQuitaAParcela() {
        var p = parcela("100.00", "0.00", "ABERTA");
        var resp = service.receber("p1", new ReceberRequest(r("40.00"), "PIX", null, null), UUID.randomUUID().toString());
        assertEquals(r("60.00"), resp.saldo());
        assertEquals("ABERTA", resp.status());
        resp = service.receber("p1", new ReceberRequest(r("60.00"), "DINHEIRO", LocalDate.of(2026, 12, 4), "pagou na loja"), UUID.randomUUID().toString());
        assertEquals("PAGA", resp.status());
        assertEquals(LocalDate.of(2026, 12, 4), p.getPagoEm());
        verify(pagamentos, times(2)).save(any(ParcelaPagamento.class));
    }

    @Test
    void recebimentoAcimaDoSaldoNoFuturoOuEmParcelaPagaEhRecusado() {
        parcela("100.00", "70.00", "ABERTA");
        assertEquals("VALOR_ACIMA_DO_SALDO", assertThrows(BusinessException.class, () -> service.receber("p1", new ReceberRequest(r("30.01"), "PIX", null, null), UUID.randomUUID().toString())).code());
        assertEquals("DATA_FUTURA", assertThrows(BusinessException.class, () -> service.receber("p1", new ReceberRequest(r("10"), "PIX", LocalDate.of(2026, 12, 6), null), UUID.randomUUID().toString())).code());
        assertEquals("FORMA_INVALIDA", assertThrows(BusinessException.class, () -> service.receber("p1", new ReceberRequest(r("10"), "CREDIARIO", null, null), UUID.randomUUID().toString())).code());
        parcela("100.00", "100.00", "PAGA");
        assertEquals("PARCELA_NAO_ABERTA", assertThrows(BusinessException.class, () -> service.receber("p1", new ReceberRequest(r("1"), "PIX", null, null), UUID.randomUUID().toString())).code());
    }

    @Test
    void mesmoRecebimentoEnviadoDuasVezesComAMesmaChaveSoLancaUmaVez() {
        var p = parcela("100.00", "0.00", "ABERTA");
        var lancados = new ArrayList<ParcelaPagamento>();
        when(pagamentos.save(any(ParcelaPagamento.class))).thenAnswer(i -> { lancados.add(i.getArgument(0)); return i.getArgument(0); });
        when(pagamentos.findByIdempotencyKey("k1")).thenAnswer(i -> lancados.stream().filter(x -> "k1".equals(x.getIdempotencyKey())).findFirst());
        var primeira = service.receber("p1", new ReceberRequest(r("40.00"), "PIX", null, null), "k1");
        var segunda = service.receber("p1", new ReceberRequest(r("40.00"), "PIX", null, null), "k1");
        assertEquals(r("60.00"), primeira.saldo());
        assertEquals(r("60.00"), segunda.saldo());
        assertEquals(r("40.00"), p.getValorPago());
        assertEquals(1, lancados.size());
        verify(pagamentos, times(1)).save(any(ParcelaPagamento.class));
    }

    @Test
    void quitacaoEmDobroComChavesDiferentesEhRecusadaPorqueAParcelaJaEstaPaga() {
        var p = parcela("100.00", "0.00", "ABERTA");
        service.receber("p1", new ReceberRequest(r("100.00"), "PIX", null, null), "k1");
        assertEquals("PAGA", p.getStatus());
        assertEquals("PARCELA_NAO_ABERTA", assertThrows(BusinessException.class, () -> service.receber("p1", new ReceberRequest(r("100.00"), "PIX", null, null), "k2")).code());
        assertEquals(r("100.00"), p.getValorPago());
    }

    @Test
    void recebimentoSemChaveOuComChaveDeOutraParcelaEhRecusado() {
        parcela("100.00", "0.00", "ABERTA");
        assertEquals("IDEMPOTENCY_KEY_OBRIGATORIA", assertThrows(BusinessException.class, () -> service.receber("p1", new ReceberRequest(r("10"), "PIX", null, null), null)).code());
        var outra = new Parcela(); outra.setId("p2");
        var x = new ParcelaPagamento(); x.setParcela(outra); x.setIdempotencyKey("k9");
        when(pagamentos.findByIdempotencyKey("k9")).thenReturn(Optional.of(x));
        assertEquals("IDEMPOTENCY_KEY_EM_USO", assertThrows(BusinessException.class, () -> service.receber("p1", new ReceberRequest(r("10"), "PIX", null, null), "k9")).code());
        verify(pagamentos, never()).save(any(ParcelaPagamento.class));
    }

    @Test
    void estornoDevolveOValorParaOSaldoEReabreAParcela() {
        var p = parcela("100.00", "100.00", "PAGA");
        p.setPagoEm(LocalDate.of(2026, 12, 4));
        var x = new ParcelaPagamento(); x.setId("x1"); x.setParcela(p); x.setValor(r("100.00"));
        when(pagamentos.travado("x1")).thenReturn(Optional.of(x));
        var resp = service.estornar("x1", new EstornoRequest("Lancei na cliente errada"));
        assertEquals("ABERTA", resp.status());
        assertEquals(r("100.00"), resp.saldo());
        assertNull(p.getPagoEm());
        assertTrue(x.isEstornado());
        assertEquals("Lancei na cliente errada", x.getMotivoEstorno());
        assertEquals("JA_ESTORNADO", assertThrows(BusinessException.class, () -> service.estornar("x1", new EstornoRequest("de novo"))).code());
    }

    @Test
    void cancelarVendaCancelaSoAsParcelasEmAberto() {
        var paga = new Parcela(); paga.setStatus("PAGA"); paga.setValor(r("50")); paga.setValorPago(r("50"));
        var aberta = new Parcela(); aberta.setStatus("ABERTA"); aberta.setValor(r("50")); aberta.setValorPago(r("10"));
        when(parcelas.daVenda("v1")).thenReturn(List.of(paga, aberta));
        assertEquals(r("60"), service.cancelarDaVenda(venda));
        assertEquals("PAGA", paga.getStatus());
        assertEquals("CANCELADA", aberta.getStatus());
    }

    @Test
    void parcelaAbertaComVencimentoPassadoApareceComoVencida() {
        var p = parcela("100.00", "0.00", "ABERTA");
        p.setVencimento(LocalDate.of(2026, 12, 1));
        var resp = service.response(p);
        assertEquals("VENCIDA", resp.situacao());
        assertEquals(4, resp.diasAtraso());
        p.setVencimento(LocalDate.of(2026, 12, 5));
        assertEquals("ABERTA", service.response(p).situacao()); // vence hoje: ainda não está vencida
    }

    @Test
    void crediarioDoCliente() {
        cliente.setLimiteCredito(r("500.00"));
        when(parcelas.emAbertoDoCliente("c1")).thenReturn(r("650.00"));
        when(parcelas.vencidoDoCliente(eq("c1"), any())).thenReturn(r("100.00"));
        var c = service.doCliente(cliente);
        assertEquals(r("650.00"), c.emAberto());
        assertEquals(r("100.00"), c.vencido());
        assertEquals(r("0.00"), c.disponivel());
    }
}

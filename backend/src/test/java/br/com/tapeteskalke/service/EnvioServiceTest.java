package br.com.tapeteskalke.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import br.com.tapeteskalke.dto.EnvioDtos.*;
import br.com.tapeteskalke.entity.*;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.repository.EnvioEventoRepository;
import br.com.tapeteskalke.repository.EnvioRepository;
import br.com.tapeteskalke.repository.VendaRepository;
import br.com.tapeteskalke.security.CurrentUser;
import br.com.tapeteskalke.security.UserPrincipal;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EnvioServiceTest {
    private final EnvioRepository envios = mock(EnvioRepository.class);
    private final EnvioEventoRepository eventos = mock(EnvioEventoRepository.class);
    private final VendaRepository vendas = mock(VendaRepository.class);
    private final CurrentUser current = mock(CurrentUser.class);
    private final Clock clock = Clock.fixed(Instant.parse("2026-12-05T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final EnvioService service = new EnvioService(envios, eventos, vendas, mock(PermissionService.class), current, clock);
    private final List<EnvioEvento> historico = new ArrayList<>();
    private Venda venda;

    @BeforeEach
    void setUp() {
        when(current.require()).thenReturn(new UserPrincipal("u1", "a@b.com", "GERENTE"));
        var cliente = new Cliente(); cliente.setId("c1"); cliente.setNome("Maria da Silva"); cliente.setCidade("Vitória"); cliente.setTelefone("27999990000");
        venda = new Venda(); venda.setId("v1"); venda.setNumeroVenda(15L); venda.setStatus("FINALIZADA"); venda.setCliente(cliente);
        when(vendas.detail("v1")).thenReturn(Optional.of(venda));
        when(envios.save(any(Envio.class))).thenAnswer(i -> { Envio e = i.getArgument(0); if (e.getId() == null) e.setId("e1"); return e; });
        when(envios.findByTransportadoraAndCodigoRastreio(anyString(), anyString())).thenReturn(Optional.empty());
        when(eventos.saveAndFlush(any(EnvioEvento.class))).thenAnswer(i -> { EnvioEvento ev = i.getArgument(0); ev.setId("ev" + historico.size()); historico.add(ev); return ev; });
        when(eventos.doEnvio(anyString())).thenAnswer(i -> historico.stream().sorted(Comparator.comparing(EnvioEvento::getDataEvento).reversed()).toList());
    }

    private EnvioDetalhe criar(String codigo, LocalDate postagem) {
        return service.create(new EnvioRequest("v1", null, "CORREIOS", codigo, postagem, null, null));
    }

    private Envio salvo() {
        var captor = org.mockito.ArgumentCaptor.forClass(Envio.class);
        verify(envios).save(captor.capture());
        var e = captor.getValue();
        when(envios.detail(e.getId())).thenReturn(Optional.of(e));
        return e;
    }

    @Test
    void cadastroUsaONomeDoClienteGeraLinkEFicaAguardandoPostagem() {
        var d = criar(" aa123456785br ", null);
        assertEquals("Maria da Silva", d.destinatario());
        assertEquals("AA123456785BR", d.codigoRastreio());
        assertEquals("AGUARDANDO_POSTAGEM", d.situacao());
        assertEquals(43, d.token().length());
        assertEquals("https://rastreamento.correios.com.br/app/index.php?objetos=AA123456785BR", d.linkCorreios());
    }

    @Test
    void cadastroComDataDePostagemJaFicaPostado() {
        var d = criar("AA123456785BR", LocalDate.of(2026, 12, 4));
        assertEquals("POSTADO", d.situacao());
        assertEquals(LocalDate.of(2026, 12, 4), d.dataPostagem());
    }

    @Test
    void codigoDosCorreiosComDigitoErradoEhRecusado() {
        var ex = assertThrows(BusinessException.class, () -> criar("AA123456780BR", null));
        assertEquals("CODIGO_INVALIDO", ex.code());
    }

    @Test
    void codigoRepetidoEmOutroEnvioEhRecusado() {
        var outro = new Envio(); outro.setId("e9"); outro.setVenda(venda);
        when(envios.findByTransportadoraAndCodigoRastreio("CORREIOS", "AA123456785BR")).thenReturn(Optional.of(outro));
        var ex = assertThrows(BusinessException.class, () -> criar("AA123456785BR", null));
        assertEquals("CODIGO_DUPLICADO", ex.code());
    }

    @Test
    void vendaCanceladaNaoPodeSerEnviada() {
        venda.setStatus("CANCELADA");
        assertThrows(BusinessException.class, () -> criar(null, null));
    }

    @Test
    void movimentacaoMudaASituacaoEEntregueEncerraOEnvio() {
        criar("AA123456785BR", LocalDate.of(2026, 12, 1));
        var e = salvo();
        service.registrarEvento(e.getId(), new EventoRequest("EM_TRANSITO", null, "Vitória/ES", OffsetDateTime.parse("2026-12-02T10:00:00-03:00")));
        assertEquals("EM_TRANSITO", e.getSituacao());
        var d = service.registrarEvento(e.getId(), new EventoRequest("ENTREGUE", "Entregue à vizinha", null, OffsetDateTime.parse("2026-12-04T15:30:00-03:00")));
        assertEquals("ENTREGUE", d.situacao());
        assertTrue(d.finalizado());
        assertNotNull(d.dataEntrega());
        assertEquals("Entregue à vizinha", d.eventos().get(0).descricao());
        var ex = assertThrows(BusinessException.class, () -> service.registrarEvento(e.getId(), new EventoRequest("EM_TRANSITO", null, null, null)));
        assertEquals("ENVIO_FINALIZADO", ex.code());
    }

    @Test
    void eventoAntigoLancadoDepoisNaoVoltaASituacao() {
        criar("AA123456785BR", LocalDate.of(2026, 12, 1));
        var e = salvo();
        service.registrarEvento(e.getId(), new EventoRequest("SAIU_PARA_ENTREGA", null, null, OffsetDateTime.parse("2026-12-04T08:00:00-03:00")));
        service.registrarEvento(e.getId(), new EventoRequest("EM_TRANSITO", null, null, OffsetDateTime.parse("2026-12-02T08:00:00-03:00")));
        assertEquals("SAIU_PARA_ENTREGA", e.getSituacao());
    }

    @Test
    void movimentacaoNoFuturoOuVaziaEhRecusada() {
        criar(null, null);
        var e = salvo();
        assertEquals("DATA_FUTURA", assertThrows(BusinessException.class,
                () -> service.registrarEvento(e.getId(), new EventoRequest("EM_TRANSITO", null, null, OffsetDateTime.parse("2026-12-06T10:00:00-03:00")))).code());
        assertEquals("EVENTO_VAZIO", assertThrows(BusinessException.class,
                () -> service.registrarEvento(e.getId(), new EventoRequest(null, " ", null, null))).code());
    }

    @Test
    void cancelarApagaOLinkPublico() {
        criar(null, null);
        var e = salvo();
        var d = service.cancelar(e.getId(), new CancelarEnvioRequest("Cliente desistiu"));
        assertEquals("CANCELADO", d.situacao());
        assertNull(d.token());
        assertTrue(d.finalizado());
    }

    @Test
    void cancelarVendaCancelaEnvioNaoPostadoEBloqueiaEnvioACaminho() {
        criar(null, null);
        var e = salvo();
        when(envios.daVenda("v1")).thenReturn(List.of(e));
        service.cancelarDaVenda(venda);
        assertEquals("CANCELADO", e.getSituacao());

        var aCaminho = new Envio(); aCaminho.setId("e2"); aCaminho.setVenda(venda); aCaminho.setSituacao("EM_TRANSITO");
        when(envios.daVenda("v1")).thenReturn(List.of(aCaminho));
        assertEquals("ENVIO_EM_ANDAMENTO", assertThrows(BusinessException.class, () -> service.cancelarDaVenda(venda)).code());
    }

    @Test
    void paginaPublicaMostraSoPrimeiroNomeECidadeESemEventosInternos() {
        criar("AA123456785BR", LocalDate.of(2026, 12, 1));
        var e = salvo();
        when(envios.porToken(e.getTokenPublico())).thenReturn(Optional.of(e));
        var p = service.publico(e.getTokenPublico());
        assertEquals("Maria", p.nome());
        assertEquals("Vitória", p.cidade());
        assertEquals(15L, p.numeroVenda());
        assertEquals(1, p.eventos().size());
        assertEquals("POSTADO", p.eventos().get(0).situacao());
    }

    @Test
    void linkInvalidoCanceladoOuVencidoDaAMesmaResposta() {
        assertEquals("LINK_INVALIDO", assertThrows(BusinessException.class, () -> service.publico("curto")).code());
        var token = CodigoRastreio.novoToken();
        when(envios.porToken(token)).thenReturn(Optional.empty());
        assertEquals("LINK_INVALIDO", assertThrows(BusinessException.class, () -> service.publico(token)).code());

        var vencido = new Envio(); vencido.setId("e3"); vencido.setVenda(venda); vencido.setCliente(venda.getCliente()); vencido.setTokenPublico(token); vencido.setDestinatario("Maria Souza");
        vencido.setSituacao("ENTREGUE"); vencido.setFinalizado(true); vencido.setDataEntrega(OffsetDateTime.parse("2026-10-01T10:00:00-03:00"));
        when(envios.porToken(token)).thenReturn(Optional.of(vencido));
        assertEquals("LINK_INVALIDO", assertThrows(BusinessException.class, () -> service.publico(token)).code());
        vencido.setDataEntrega(OffsetDateTime.parse("2026-11-20T10:00:00-03:00"));
        assertEquals("Maria", service.publico(token).nome()); // entregue há 15 dias: o link ainda abre
    }
}

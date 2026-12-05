package br.com.tapeteskalke.service;

import br.com.tapeteskalke.dto.EnvioDtos.*;
import br.com.tapeteskalke.dto.PageResponse;
import br.com.tapeteskalke.entity.Envio;
import br.com.tapeteskalke.entity.EnvioEvento;
import br.com.tapeteskalke.entity.Venda;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.exception.ResourceNotFoundException;
import br.com.tapeteskalke.repository.EnvioEventoRepository;
import br.com.tapeteskalke.repository.EnvioRepository;
import br.com.tapeteskalke.repository.VendaRepository;
import br.com.tapeteskalke.security.CurrentUser;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Rastreio manual (Fase 1): a loja cadastra o envio, o código e a postagem e registra cada movimentação à mão.
// Não há consulta automática aos Correios: o botão "Abrir nos Correios" leva a pessoa à página oficial com o código preenchido.
@Service
public class EnvioService {
    public static final String LOJA = "Tapetes Kalke";
    /** O link público continua abrindo por este tempo depois que o envio termina (entregue ou devolvido). */
    public static final Duration VALIDADE_LINK = Duration.ofDays(30);
    private static final Set<String> FINAIS = Set.of("ENTREGUE", "DEVOLVIDO", "CANCELADO");
    static final Map<String, String> ROTULO = Map.of("AGUARDANDO_POSTAGEM", "Aguardando postagem", "POSTADO", "Objeto postado", "EM_TRANSITO", "Objeto em trânsito",
            "SAIU_PARA_ENTREGA", "Objeto saiu para entrega ao destinatário", "AGUARDANDO_RETIRADA", "Objeto aguardando retirada", "OCORRENCIA", "Ocorrência na entrega",
            "EM_DEVOLUCAO", "Objeto em devolução ao remetente", "ENTREGUE", "Objeto entregue ao destinatário", "DEVOLVIDO", "Objeto devolvido ao remetente", "CANCELADO", "Envio cancelado");

    private final EnvioRepository envios;
    private final EnvioEventoRepository eventos;
    private final VendaRepository vendas;
    private final PermissionService permissions;
    private final CurrentUser current;
    private final Clock clock;

    public EnvioService(EnvioRepository envios, EnvioEventoRepository eventos, VendaRepository vendas, PermissionService permissions, CurrentUser current, Clock clock) {
        this.envios = envios;
        this.eventos = eventos;
        this.vendas = vendas;
        this.permissions = permissions;
        this.current = current;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResponse<EnvioResumo> page(boolean concluidos, String situacao, String termo, int page, int size) {
        var s = situacao == null ? "" : situacao.trim();
        var t = termo == null ? "" : termo.trim().toLowerCase(Locale.ROOT);
        var pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        var resultado = concluidos ? envios.concluidos(s, t, pr) : envios.emAndamento(s, t, pr);
        return PageResponse.from(resultado.map(e -> {
            var ultimo = eventos.doEnvio(e.getId()).stream().findFirst();
            return new EnvioResumo(e.getId(), e.getVenda().getId(), e.getVenda().getNumeroVenda(), e.getDestinatario(), e.getTransportadora(), e.getCodigoRastreio(),
                    e.getSituacao(), e.isFinalizado(), e.getDataPostagem(), e.getUltimaMovimentacaoEm(), ultimo.map(EnvioEvento::getDescricao).orElse(null),
                    CodigoRastreio.linkCorreios(e.getTransportadora(), e.getCodigoRastreio()));
        }));
    }

    @Transactional(readOnly = true)
    public EnvioDetalhe get(String id) {
        return detalhe(carregar(id));
    }

    @Transactional(readOnly = true)
    public List<EnvioResumo> daVenda(String vendaId) {
        return envios.daVenda(vendaId).stream().map(e -> new EnvioResumo(e.getId(), vendaId, e.getVenda().getNumeroVenda(), e.getDestinatario(), e.getTransportadora(),
                e.getCodigoRastreio(), e.getSituacao(), e.isFinalizado(), e.getDataPostagem(), e.getUltimaMovimentacaoEm(), null,
                CodigoRastreio.linkCorreios(e.getTransportadora(), e.getCodigoRastreio()))).toList();
    }

    @Transactional
    public EnvioDetalhe create(EnvioRequest r) {
        permissions.action("envios_criar");
        var venda = vendas.detail(r.vendaId()).orElseThrow(() -> new ResourceNotFoundException("Venda", r.vendaId()));
        if (!"FINALIZADA".equals(venda.getStatus()))
            throw new BusinessException("VENDA_CANCELADA", "Não é possível enviar uma venda cancelada", HttpStatus.CONFLICT);
        var e = new Envio();
        e.setVenda(venda);
        e.setCliente(venda.getCliente());
        e.setDestinatario(texto(r.destinatario()) == null ? venda.getCliente().getNome() : r.destinatario().trim());
        e.setTransportadora(r.transportadora() == null ? "CORREIOS" : r.transportadora());
        e.setCodigoRastreio(codigo(e.getTransportadora(), r.codigoRastreio(), null));
        e.setValorFrete(r.valorFrete() == null ? BigDecimal.ZERO : r.valorFrete());
        e.setObservacoes(texto(r.observacoes()));
        e.setTokenPublico(CodigoRastreio.novoToken());
        e.setCreatedBy(usuario());
        e.setUpdatedBy(usuario());
        envios.save(e);
        if (r.dataPostagem() != null) postar(e, r.dataPostagem());
        return detalhe(e);
    }

    @Transactional
    public EnvioDetalhe editar(String id, EnvioEditarRequest r) {
        permissions.action("envios_atualizar");
        var e = carregar(id);
        if ("CANCELADO".equals(e.getSituacao())) throw new BusinessException("ENVIO_CANCELADO", "Este envio foi cancelado", HttpStatus.CONFLICT);
        if (texto(r.destinatario()) != null) e.setDestinatario(r.destinatario().trim());
        if (r.transportadora() != null) e.setTransportadora(r.transportadora());
        e.setCodigoRastreio(codigo(e.getTransportadora(), r.codigoRastreio(), e.getId()));
        if (r.valorFrete() != null) e.setValorFrete(r.valorFrete());
        e.setObservacoes(texto(r.observacoes()));
        if (r.dataPostagem() != null && !r.dataPostagem().equals(e.getDataPostagem())) {
            if ("AGUARDANDO_POSTAGEM".equals(e.getSituacao())) postar(e, r.dataPostagem());
            else e.setDataPostagem(validarPostagem(r.dataPostagem()));
        }
        e.setUpdatedBy(usuario());
        return detalhe(e);
    }

    /** Registra uma movimentação informada pela loja. A situação do envio passa a ser a do evento mais recente que tenha situação. */
    @Transactional
    public EnvioDetalhe registrarEvento(String id, EventoRequest r) {
        permissions.action("envios_atualizar");
        var e = carregar(id);
        if (e.isFinalizado()) throw new BusinessException("ENVIO_FINALIZADO", "Este envio já terminou (" + ROTULO.get(e.getSituacao()).toLowerCase(Locale.ROOT) + ")", HttpStatus.CONFLICT);
        var descricao = texto(r.descricao()) != null ? r.descricao().trim() : r.situacao() != null ? ROTULO.get(r.situacao()) : null;
        if (descricao == null) throw new BusinessException("EVENTO_VAZIO", "Escolha a situação ou escreva o que aconteceu", HttpStatus.BAD_REQUEST);
        var quando = r.dataHora() == null ? agora() : r.dataHora();
        if (quando.isAfter(agora().plusMinutes(5))) throw new BusinessException("DATA_FUTURA", "A data da movimentação não pode estar no futuro", HttpStatus.BAD_REQUEST);
        evento(e, "MANUAL", r.situacao(), descricao, texto(r.local()), quando);
        if ("POSTADO".equals(r.situacao()) && e.getDataPostagem() == null) e.setDataPostagem(quando.atZoneSameInstant(clock.getZone()).toLocalDate());
        recalcular(e);
        e.setUpdatedBy(usuario());
        return detalhe(e);
    }

    @Transactional
    public EnvioDetalhe cancelar(String id, CancelarEnvioRequest r) {
        permissions.action("envios_cancelar");
        var e = carregar(id);
        if (e.isFinalizado()) throw new BusinessException("ENVIO_FINALIZADO", "Este envio já terminou e não pode ser cancelado", HttpStatus.CONFLICT);
        encerrarCancelado(e, r.motivo().trim());
        return detalhe(e);
    }

    /** Gera um link novo: o link antigo deixa de abrir. */
    @Transactional
    public EnvioDetalhe novoLink(String id) {
        permissions.action("envios_atualizar");
        var e = carregar(id);
        if ("CANCELADO".equals(e.getSituacao())) throw new BusinessException("ENVIO_CANCELADO", "Este envio foi cancelado", HttpStatus.CONFLICT);
        e.setTokenPublico(CodigoRastreio.novoToken());
        e.setUpdatedBy(usuario());
        return detalhe(e);
    }

    /** Cancelamento da venda: envio ainda não postado é cancelado junto; envio a caminho bloqueia (resolva o envio antes). */
    @Transactional
    public void cancelarDaVenda(Venda v) {
        var lista = envios.daVenda(v.getId());
        for (var e : lista)
            if (!e.isFinalizado() && !"AGUARDANDO_POSTAGEM".equals(e.getSituacao()))
                throw new BusinessException("ENVIO_EM_ANDAMENTO", "Esta venda tem um envio a caminho (" + ROTULO.get(e.getSituacao()).toLowerCase(Locale.ROOT) + "). Cancele ou conclua o envio antes de cancelar a venda", HttpStatus.CONFLICT);
        for (var e : lista) if (!e.isFinalizado()) encerrarCancelado(e, "Venda cancelada");
    }

    /** Página pública do rastreio: a mesma resposta para token inexistente, trocado, cancelado ou vencido. */
    @Transactional(readOnly = true)
    public RastreioPublico publico(String token) {
        var e = (CodigoRastreio.tokenValido(token) ? envios.porToken(token) : Optional.<Envio>empty())
                .filter(x -> !"CANCELADO".equals(x.getSituacao()))
                .filter(x -> !x.isFinalizado() || fimDoEnvio(x).plus(VALIDADE_LINK).isAfter(agora()))
                .orElseThrow(() -> new BusinessException("LINK_INVALIDO", "Link inválido ou expirado. Fale com a loja.", HttpStatus.NOT_FOUND));
        var lista = eventos.doEnvio(e.getId()).stream().filter(x -> !"SISTEMA".equals(x.getOrigem()))
                .map(x -> new EventoPublico(x.getSituacao(), x.getDescricao(), x.getLocal(), x.getDataEvento())).toList();
        return new RastreioPublico(LOJA, CodigoRastreio.primeiroNome(e.getDestinatario()), e.getCliente().getCidade(), e.getVenda().getNumeroVenda(),
                e.getTransportadora(), e.getCodigoRastreio(), e.getSituacao(), e.getDataPostagem(), e.getDataEntrega(),
                CodigoRastreio.linkCorreios(e.getTransportadora(), e.getCodigoRastreio()), lista);
    }

    // ---------- regras internas ----------

    private void postar(Envio e, LocalDate data) {
        e.setDataPostagem(validarPostagem(data));
        evento(e, "MANUAL", "POSTADO", ROTULO.get("POSTADO"), null, data.atTime(LocalTime.NOON).atZone(clock.getZone()).toOffsetDateTime());
        recalcular(e);
    }

    private LocalDate validarPostagem(LocalDate data) {
        if (data.isAfter(LocalDate.now(clock))) throw new BusinessException("DATA_FUTURA", "A data de postagem não pode estar no futuro", HttpStatus.BAD_REQUEST);
        return data;
    }

    private void recalcular(Envio e) {
        var lista = eventos.doEnvio(e.getId());
        lista.stream().map(EnvioEvento::getDataEvento).max(Comparator.naturalOrder()).ifPresent(e::setUltimaMovimentacaoEm);
        var atual = lista.stream().filter(x -> x.getSituacao() != null).max(Comparator.comparing(EnvioEvento::getDataEvento).thenComparing(EnvioEvento::getCreatedAt));
        if (atual.isEmpty()) return;
        e.setSituacao(atual.get().getSituacao());
        e.setFinalizado(FINAIS.contains(e.getSituacao()));
        e.setDataEntrega("ENTREGUE".equals(e.getSituacao()) ? atual.get().getDataEvento() : null);
    }

    private void encerrarCancelado(Envio e, String motivo) {
        evento(e, "SISTEMA", null, "Envio cancelado: " + motivo, null, agora());
        e.setSituacao("CANCELADO");
        e.setFinalizado(true);
        e.setTokenPublico(null);
        e.setCancelledAt(agora());
        e.setCancelledBy(usuario());
        e.setMotivoCancelamento(motivo);
        e.setUpdatedBy(usuario());
    }

    private OffsetDateTime fimDoEnvio(Envio e) {
        return e.getDataEntrega() != null ? e.getDataEntrega() : e.getUltimaMovimentacaoEm() != null ? e.getUltimaMovimentacaoEm() : e.getUpdatedAt();
    }

    private String codigo(String transportadora, String informado, String idAtual) {
        var c = CodigoRastreio.normalizar(informado);
        if (c == null) return null;
        if (!CodigoRastreio.valido(transportadora, c))
            throw new BusinessException("CODIGO_INVALIDO", "CORREIOS".equals(transportadora)
                    ? "Código dos Correios inválido. Ele tem 13 caracteres, como AA123456785BR: confira as letras e os números"
                    : "Código de rastreio inválido: use de 4 a 40 letras, números ou hífen", HttpStatus.BAD_REQUEST);
        envios.findByTransportadoraAndCodigoRastreio(transportadora, c).filter(x -> !x.getId().equals(idAtual)).ifPresent(x -> {
            throw new BusinessException("CODIGO_DUPLICADO", "Este código de rastreio já está no envio da venda #" + x.getVenda().getNumeroVenda(), HttpStatus.CONFLICT);
        });
        return c;
    }

    private void evento(Envio e, String origem, String situacao, String descricao, String local, OffsetDateTime quando) {
        var ev = new EnvioEvento();
        ev.setEnvio(e);
        ev.setOrigem(origem);
        ev.setSituacao(situacao);
        ev.setDescricao(descricao);
        ev.setLocal(local);
        ev.setDataEvento(quando);
        ev.setCreatedAt(agora());
        ev.setCreatedBy(usuario());
        ev.setUpdatedBy(usuario());
        eventos.saveAndFlush(ev);
    }

    private Envio carregar(String id) {
        return envios.detail(id).orElseThrow(() -> new ResourceNotFoundException("Envio", id));
    }

    private EnvioDetalhe detalhe(Envio e) {
        var lista = eventos.doEnvio(e.getId()).stream()
                .map(x -> new EventoResponse(x.getId(), x.getOrigem(), x.getSituacao(), x.getDescricao(), x.getLocal(), x.getDataEvento())).toList();
        var produtos = e.getVenda().getItens().stream().map(i -> i.getProduto().getNome()).distinct().collect(Collectors.joining(", "));
        return new EnvioDetalhe(e.getId(), e.getVenda().getId(), e.getVenda().getNumeroVenda(), e.getCliente().getId(), e.getCliente().getNome(), e.getCliente().getTelefone(),
                e.getDestinatario(), produtos, e.getTransportadora(), e.getCodigoRastreio(), e.getSituacao(), e.isFinalizado(), e.getDataPostagem(), e.getDataEntrega(),
                e.getValorFrete(), e.getObservacoes(), e.getTokenPublico(), CodigoRastreio.linkCorreios(e.getTransportadora(), e.getCodigoRastreio()),
                e.getMotivoCancelamento(), lista);
    }

    private OffsetDateTime agora() {
        return OffsetDateTime.now(clock);
    }

    private String usuario() {
        return current.require().id();
    }

    private static String texto(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

package br.com.tapeteskalke.service;

import br.com.tapeteskalke.dto.ContasReceberDtos.*;
import br.com.tapeteskalke.dto.PageResponse;
import br.com.tapeteskalke.entity.Cliente;
import br.com.tapeteskalke.entity.Parcela;
import br.com.tapeteskalke.entity.ParcelaPagamento;
import br.com.tapeteskalke.entity.Venda;
import br.com.tapeteskalke.exception.AccessDeniedBusinessException;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.exception.ResourceNotFoundException;
import br.com.tapeteskalke.repository.ParcelaPagamentoRepository;
import br.com.tapeteskalke.repository.ParcelaRepository;
import br.com.tapeteskalke.security.CurrentUser;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Crediário da própria loja: gera as parcelas da venda, registra os recebimentos (inteiros ou parciais) e os estornos.
// Sem juros nem multa por enquanto: o saldo de uma parcela é sempre valor − pago.
@Service
public class ContasReceberService {
    public static final String CREDIARIO = "CREDIARIO";
    public static final int MAXIMO_PARCELAS = 24;
    /** Aviso do Dashboard: parcelas que vencem de hoje até daqui a 3 dias. */
    public static final int DIAS_AVISO = 3;
    private static final LocalDate INICIO = LocalDate.of(1900, 1, 1);
    private static final LocalDate FIM = LocalDate.of(9999, 12, 31);

    private final ParcelaRepository parcelas;
    private final ParcelaPagamentoRepository pagamentos;
    private final PermissionService permissions;
    private final CodigoService codigos;
    private final CurrentUser current;
    private final Clock clock;

    public ContasReceberService(ParcelaRepository parcelas, ParcelaPagamentoRepository pagamentos, PermissionService permissions, CodigoService codigos, CurrentUser current, Clock clock) {
        this.parcelas = parcelas;
        this.pagamentos = pagamentos;
        this.permissions = permissions;
        this.codigos = codigos;
        this.current = current;
        this.clock = clock;
    }

    // ---------- venda no crediário ----------

    /** Divide o total em n parcelas iguais (em centavos, para baixo); os centavos que sobram vão na primeira. */
    public static List<BigDecimal> dividir(BigDecimal total, int n) {
        var base = total.divide(BigDecimal.valueOf(n), 2, RoundingMode.DOWN);
        var primeira = total.subtract(base.multiply(BigDecimal.valueOf(n - 1))).setScale(2, RoundingMode.UNNECESSARY);
        var lista = new ArrayList<BigDecimal>();
        lista.add(primeira);
        for (int i = 1; i < n; i++) lista.add(base);
        return lista;
    }

    /** Confere os dados do crediário e o limite de crédito do cliente antes de gravar a venda. */
    public void validar(Cliente cliente, BigDecimal total, LocalDate dataVenda, CrediarioRequest c) {
        if (c == null || c.parcelas() == null || c.primeiroVencimento() == null)
            throw new BusinessException("CREDIARIO_OBRIGATORIO", "No crediário, informe o número de parcelas e o primeiro vencimento", HttpStatus.UNPROCESSABLE_ENTITY);
        if (c.parcelas() < 1 || c.parcelas() > MAXIMO_PARCELAS)
            throw new BusinessException("PARCELAS_INVALIDAS", "O crediário aceita de 1 a " + MAXIMO_PARCELAS + " parcelas", HttpStatus.UNPROCESSABLE_ENTITY);
        if (c.primeiroVencimento().isBefore(dataVenda))
            throw new BusinessException("VENCIMENTO_INVALIDO", "O primeiro vencimento não pode ser antes da data da venda", HttpStatus.UNPROCESSABLE_ENTITY);
        if (c.primeiroVencimento().isAfter(dataVenda.plusYears(1)))
            throw new BusinessException("VENCIMENTO_INVALIDO", "O primeiro vencimento precisa ser em até 1 ano", HttpStatus.UNPROCESSABLE_ENTITY);
        if (total.compareTo(BigDecimal.valueOf(c.parcelas()).movePointLeft(2)) < 0)
            throw new BusinessException("CREDIARIO_SEM_VALOR", "O total da venda é pequeno demais para " + c.parcelas() + " parcelas", HttpStatus.UNPROCESSABLE_ENTITY);
        if (cliente.getLimiteCredito() == null) return;
        var emAberto = parcelas.emAbertoDoCliente(cliente.getId());
        if (emAberto.add(total).compareTo(cliente.getLimiteCredito()) <= 0) return;
        if (!c.excederLimite())
            throw new BusinessException("LIMITE_CREDITO_EXCEDIDO", "Passa do limite de crédito de " + cliente.getNome() + ": limite " + reais(cliente.getLimiteCredito())
                    + ", já em aberto " + reais(emAberto) + ", esta venda " + reais(total) + ". Só quem tem a permissão \"Vender no crediário acima do limite\" pode confirmar.", HttpStatus.UNPROCESSABLE_ENTITY);
        if (!permissions.pode("crediario_exceder_limite"))
            throw new AccessDeniedBusinessException("Sem permissão para vender no crediário acima do limite de crédito do cliente");
    }

    /** Gera as parcelas mensais da venda (chamado depois que a venda é gravada). */
    @Transactional
    public List<Parcela> gerarParcelas(Venda v, CrediarioRequest c) {
        var valores = dividir(v.getTotalVenda(), c.parcelas());
        var lista = new ArrayList<Parcela>();
        for (int i = 0; i < valores.size(); i++) {
            var p = new Parcela();
            p.setVenda(v);
            p.setCliente(v.getCliente());
            p.setNumero(i + 1);
            p.setTotalParcelas(valores.size());
            p.setValor(valores.get(i));
            p.setVencimento(c.primeiroVencimento().plusMonths(i));
            p.setCreatedBy(usuario());
            p.setUpdatedBy(usuario());
            lista.add(parcelas.save(p));
        }
        return lista;
    }

    /** Venda cancelada: as parcelas em aberto são canceladas; recebimentos já feitos ficam registrados (a devolução é combinada à parte). */
    @Transactional
    public BigDecimal cancelarDaVenda(Venda v) {
        var recebido = BigDecimal.ZERO;
        for (var p : parcelas.daVenda(v.getId())) {
            recebido = recebido.add(p.getValorPago());
            if ("ABERTA".equals(p.getStatus())) {
                p.setStatus("CANCELADA");
                p.setUpdatedBy(usuario());
            }
        }
        return recebido;
    }

    // ---------- tela Contas a receber ----------

    @Transactional(readOnly = true)
    public PageResponse<ParcelaResponse> page(String filtro, String clienteId, LocalDate de, LocalDate ate, int page, int size) {
        var f = Filtro.de(filtro);
        var pr = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return PageResponse.from(parcelas.buscar(f.status, f.vencidas, hoje(), texto(clienteId), de == null ? INICIO : de, ate == null ? FIM : ate, pr).map(this::response));
    }

    @Transactional(readOnly = true)
    public List<ParcelaResponse> todas(String filtro, String clienteId, LocalDate de, LocalDate ate) {
        var f = Filtro.de(filtro);
        return parcelas.todas(f.status, f.vencidas, hoje(), texto(clienteId), de == null ? INICIO : de, ate == null ? FIM : ate).stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public Resumo resumo() {
        var hoje = hoje();
        var aberto = parcelas.abertasEntre(INICIO, FIM).get(0);
        var vencidas = parcelas.abertasEntre(INICIO, hoje.minusDays(1)).get(0);
        var logo = parcelas.abertasEntre(hoje, hoje.plusDays(DIAS_AVISO)).get(0);
        return new Resumo(dinheiro(aberto[1]), ((Number) vencidas[0]).longValue(), dinheiro(vencidas[1]), ((Number) logo[0]).longValue(), dinheiro(logo[1]));
    }

    @Transactional(readOnly = true)
    public List<ParcelaResponse> daVenda(String vendaId) {
        return parcelas.daVenda(vendaId).stream().map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public List<PagamentoResponse> pagamentos(String parcelaId) {
        parcelas.detalhe(parcelaId).orElseThrow(() -> new ResourceNotFoundException("Parcela", parcelaId));
        return pagamentos.daParcela(parcelaId).stream().map(ContasReceberService::pagamento).toList();
    }

    @Transactional(readOnly = true)
    public CrediarioCliente doCliente(Cliente c) {
        var emAberto = dinheiro(parcelas.emAbertoDoCliente(c.getId()));
        var vencido = dinheiro(parcelas.vencidoDoCliente(c.getId(), hoje()));
        var limite = c.getLimiteCredito();
        return new CrediarioCliente(limite, emAberto, vencido, limite == null ? null : limite.subtract(emAberto).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP));
    }

    /**
     * Registra um recebimento (inteiro ou parcial). Quando o saldo zera, a parcela fica PAGA.
     * A tela manda uma Idempotency-Key por recebimento: clique duplo ou reenvio depois de queda de internet
     * devolvem o mesmo resultado sem lançar o valor de novo. A parcela fica travada durante o lançamento.
     */
    @Transactional
    public ParcelaResponse receber(String parcelaId, ReceberRequest r, String chave) {
        permissions.action("contas_receber_receber");
        if (chave == null || chave.isBlank() || chave.length() > 80)
            throw new BusinessException("IDEMPOTENCY_KEY_OBRIGATORIA", "Informe Idempotency-Key", HttpStatus.BAD_REQUEST);
        var p = parcelas.travada(parcelaId).orElseThrow(() -> new ResourceNotFoundException("Parcela", parcelaId));
        var anterior = pagamentos.findByIdempotencyKey(chave);
        if (anterior.isPresent()) {
            if (!parcelaId.equals(anterior.get().getParcela().getId()))
                throw new BusinessException("IDEMPOTENCY_KEY_EM_USO", "Idempotency-Key já usada em outro recebimento", HttpStatus.CONFLICT);
            return response(p);
        }
        if (!"ABERTA".equals(p.getStatus()))
            throw new BusinessException("PARCELA_NAO_ABERTA", "PAGA".equals(p.getStatus()) ? "Esta parcela já está paga" : "Esta parcela foi cancelada junto com a venda", HttpStatus.CONFLICT);
        var valor = r.valor().setScale(2, RoundingMode.UNNECESSARY);
        if (valor.compareTo(p.saldo()) > 0)
            throw new BusinessException("VALOR_ACIMA_DO_SALDO", "O valor passa do que falta nesta parcela (" + reais(p.saldo()) + ")", HttpStatus.UNPROCESSABLE_ENTITY);
        if (CREDIARIO.equals(r.formaRecebimento()))
            throw new BusinessException("FORMA_INVALIDA", "Escolha como o dinheiro foi recebido (PIX, dinheiro, cartão...)", HttpStatus.UNPROCESSABLE_ENTITY);
        codigos.require(CodigoService.Tabela.FORMA_PAGAMENTO, r.formaRecebimento());
        var data = r.data() == null ? hoje() : r.data();
        if (data.isAfter(hoje())) throw new BusinessException("DATA_FUTURA", "A data do recebimento não pode estar no futuro", HttpStatus.UNPROCESSABLE_ENTITY);
        var x = new ParcelaPagamento();
        x.setParcela(p);
        x.setValor(valor);
        x.setFormaRecebimento(r.formaRecebimento());
        x.setDataPagamento(data);
        x.setObservacoes(texto(r.observacoes()).isEmpty() ? null : r.observacoes().trim());
        x.setIdempotencyKey(chave);
        x.setCreatedBy(usuario());
        x.setUpdatedBy(usuario());
        pagamentos.save(x);
        p.setValorPago(p.getValorPago().add(valor));
        if (p.saldo().signum() == 0) {
            p.setStatus("PAGA");
            p.setPagoEm(data);
        }
        p.setUpdatedBy(usuario());
        return response(p);
    }

    /** Estorna um recebimento lançado errado: o valor volta a ficar em aberto na parcela. Nada é apagado. */
    @Transactional
    public ParcelaResponse estornar(String pagamentoId, EstornoRequest r) {
        permissions.action("contas_receber_estornar");
        var x = pagamentos.travado(pagamentoId).orElseThrow(() -> new ResourceNotFoundException("Recebimento", pagamentoId));
        if (x.isEstornado()) throw new BusinessException("JA_ESTORNADO", "Este recebimento já foi estornado", HttpStatus.CONFLICT);
        var p = parcelas.travada(x.getParcela().getId()).orElseThrow(() -> new ResourceNotFoundException("Parcela", x.getParcela().getId()));
        x.setEstornado(true);
        x.setEstornadoEm(OffsetDateTime.now(clock));
        x.setEstornadoPor(usuario());
        x.setMotivoEstorno(r.motivo().trim());
        x.setUpdatedBy(usuario());
        p.setValorPago(p.getValorPago().subtract(x.getValor()));
        if ("PAGA".equals(p.getStatus())) {
            p.setStatus("ABERTA");
            p.setPagoEm(null);
        }
        p.setUpdatedBy(usuario());
        return response(p);
    }

    // ---------- apoio ----------

    private record Filtro(String status, boolean vencidas) {
        static Filtro de(String filtro) {
            return switch (filtro == null ? "" : filtro) {
                case "ABERTAS" -> new Filtro("ABERTA", false);
                case "VENCIDAS" -> new Filtro("ABERTA", true);
                case "PAGAS" -> new Filtro("PAGA", false);
                case "CANCELADAS" -> new Filtro("CANCELADA", false);
                case "TODAS", "" -> new Filtro("", false);
                default -> throw new BusinessException("FILTRO_INVALIDO", "Filtro inválido: " + filtro, HttpStatus.BAD_REQUEST);
            };
        }
    }

    ParcelaResponse response(Parcela p) {
        var hoje = hoje();
        var vencida = "ABERTA".equals(p.getStatus()) && p.getVencimento().isBefore(hoje);
        return new ParcelaResponse(p.getId(), p.getVenda().getId(), p.getVenda().getNumeroVenda(), p.getCliente().getId(), p.getCliente().getNome(), p.getCliente().getTelefone(),
                p.getNumero(), p.getTotalParcelas(), p.getValor(), p.getValorPago(), "CANCELADA".equals(p.getStatus()) ? BigDecimal.ZERO.setScale(2) : p.saldo(),
                p.getVencimento(), p.getStatus(), vencida ? "VENCIDA" : p.getStatus(), vencida ? ChronoUnit.DAYS.between(p.getVencimento(), hoje) : 0, p.getPagoEm());
    }

    private static PagamentoResponse pagamento(ParcelaPagamento x) {
        return new PagamentoResponse(x.getId(), x.getValor(), x.getFormaRecebimento(), x.getDataPagamento(), x.getObservacoes(), x.isEstornado(), x.getEstornadoEm(), x.getMotivoEstorno());
    }

    private static BigDecimal dinheiro(Object o) {
        return (o == null ? BigDecimal.ZERO : new BigDecimal(o.toString())).setScale(2, RoundingMode.HALF_UP);
    }

    static String reais(BigDecimal v) {
        return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(v).replace(' ', ' ');
    }

    private LocalDate hoje() {
        return LocalDate.now(clock);
    }

    private String usuario() {
        return current.require().id();
    }

    private static String texto(String s) {
        return s == null ? "" : s.trim();
    }
}

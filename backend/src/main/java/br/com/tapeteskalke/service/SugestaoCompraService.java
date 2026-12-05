package br.com.tapeteskalke.service;

import br.com.tapeteskalke.dto.OperacaoDtos.CompraItem;
import br.com.tapeteskalke.dto.OperacaoDtos.CompraRequest;
import br.com.tapeteskalke.dto.OperacaoDtos.CompraResponse;
import br.com.tapeteskalke.repository.OrdemProducaoRepository;
import br.com.tapeteskalke.repository.ProdutoRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// O que comprar de matéria-prima: o que as ordens abertas vão consumir + o estoque mínimo de produção − o saldo atual.
// "Gerar compra" transforma os itens marcados em compras de verdade, uma por fornecedor, pelo mesmo CompraService da tela Compras.
@Service
public class SugestaoCompraService {
    public record SugestaoItem(String produtoId, String nome, String unidade, BigDecimal saldo, BigDecimal comprometido, BigDecimal minimo,
                               BigDecimal falta, String fornecedorId, String fornecedor, BigDecimal custoUnitario, BigDecimal custoEstimado) {}

    public record ItemGerar(@NotBlank String produtoId,
                            @NotBlank(message = "Escolha o fornecedor de todos os itens marcados") String fornecedorId,
                            @NotNull @DecimalMin(value = "0.001", message = "A quantidade precisa ser maior que zero") BigDecimal quantidade,
                            @NotNull @DecimalMin(value = "0.00", message = "O custo não pode ser negativo") BigDecimal precoUnitario) {}

    public record GerarComprasRequest(LocalDate dataCompra, @NotEmpty(message = "Marque ao menos um item") List<@Valid ItemGerar> itens) {}

    static final String OBSERVACAO = "Gerada pela sugestão de compra";

    private final ProdutoRepository produtos;
    private final OrdemProducaoRepository ordens;
    private final CompraService compras;
    private final PermissionService permissions;
    private final Clock clock;

    public SugestaoCompraService(ProdutoRepository produtos, OrdemProducaoRepository ordens, CompraService compras, PermissionService permissions, Clock clock) {
        this.produtos = produtos;
        this.ordens = ordens;
        this.compras = compras;
        this.permissions = permissions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<SugestaoItem> calcular() {
        var comprometido = new HashMap<String, BigDecimal>();
        for (var linha : ordens.comprometidoPorMateria()) comprometido.put((String) linha[0], (BigDecimal) linha[1]);
        var lista = new ArrayList<SugestaoItem>();
        for (var p : produtos.materiasPrimasAtivas()) {
            var usado = comprometido.getOrDefault(p.getId(), BigDecimal.ZERO);
            var falta = usado.add(p.getEstoqueMinimoProducao()).subtract(p.getEstoqueProducao());
            if (falta.signum() <= 0) continue;
            var f = p.getFornecedorPrincipal();
            lista.add(new SugestaoItem(p.getId(), p.getNome(), p.getUnidadeMedida(), p.getEstoqueProducao(), usado, p.getEstoqueMinimoProducao(),
                    falta, f == null ? null : f.getId(), f == null ? null : f.getNomeEmpresa(), p.getPrecoCusto(),
                    falta.multiply(p.getPrecoCusto()).setScale(2, java.math.RoundingMode.HALF_UP)));
        }
        lista.sort(Comparator.comparing(SugestaoItem::custoEstimado).reversed().thenComparing(SugestaoItem::nome));
        return lista;
    }

    // Tudo numa transação só: se uma das compras falhar, nenhuma fica registrada e o estoque não muda.
    @Transactional
    public List<CompraResponse> gerarCompras(GerarComprasRequest r) {
        permissions.action("compras_criar");
        var porFornecedor = new LinkedHashMap<String, List<CompraItem>>();
        for (var i : r.itens())
            porFornecedor.computeIfAbsent(i.fornecedorId().trim(), k -> new ArrayList<>())
                    .add(new CompraItem(i.produtoId(), "PRODUCAO", i.quantidade(), i.precoUnitario()));
        var data = r.dataCompra() == null ? LocalDate.now(clock) : r.dataCompra();
        var criadas = new ArrayList<CompraResponse>();
        for (var grupo : porFornecedor.entrySet())
            criadas.add(compras.create(new CompraRequest(grupo.getKey(), null, data, grupo.getValue(), OBSERVACAO)));
        return criadas;
    }
}

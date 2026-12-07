package br.com.tapeteskalke.controller;

import static br.com.tapeteskalke.service.ExcelService.Tipo.*;

import br.com.tapeteskalke.dto.ApiResponse;
import br.com.tapeteskalke.dto.ContasReceberDtos.*;
import br.com.tapeteskalke.service.ContasReceberService;
import br.com.tapeteskalke.service.ExcelService;
import br.com.tapeteskalke.service.ExcelService.Aba;
import br.com.tapeteskalke.service.ExcelService.Coluna;
import br.com.tapeteskalke.service.PermissionService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class ContasReceberController {
    private static final Map<String, String> SITUACAO = Map.of("ABERTA", "Em aberto", "VENCIDA", "Vencida", "PAGA", "Paga", "CANCELADA", "Cancelada");
    private static final Map<String, String> FILTRO = Map.of("ABERTAS", "Em aberto", "VENCIDAS", "Vencidas", "PAGAS", "Pagas", "CANCELADAS", "Canceladas", "TODAS", "Todas");

    private final ContasReceberService service;
    private final PermissionService permissions;
    private final ExcelService excel;

    public ContasReceberController(ContasReceberService service, PermissionService permissions, ExcelService excel) {
        this.service = service;
        this.permissions = permissions;
        this.excel = excel;
    }

    @GetMapping("/api/v1/contas-receber")
    public ApiResponse<?> list(@RequestParam(defaultValue = "ABERTAS") String filtro, @RequestParam(required = false) String clienteId,
                               @RequestParam(required = false) LocalDate de, @RequestParam(required = false) LocalDate ate,
                               @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        permissions.page("contas_receber");
        return ApiResponse.ok(service.page(filtro, clienteId, de, ate, page, size));
    }

    @GetMapping("/api/v1/contas-receber/resumo")
    public ApiResponse<Resumo> resumo() {
        permissions.page("contas_receber");
        return ApiResponse.ok(service.resumo());
    }

    @GetMapping("/api/v1/contas-receber/{id}/pagamentos")
    public ApiResponse<List<PagamentoResponse>> pagamentos(@PathVariable String id) {
        permissions.page("contas_receber");
        return ApiResponse.ok(service.pagamentos(id));
    }

    @PostMapping("/api/v1/contas-receber/{id}/receber")
    public ApiResponse<ParcelaResponse> receber(@PathVariable String id, @Valid @RequestBody ReceberRequest r,
                                           @RequestHeader(value = "Idempotency-Key", required = false) String chave) {
        return ApiResponse.ok(service.receber(id, r, chave), "Recebimento registrado");
    }

    @PostMapping("/api/v1/contas-receber/pagamentos/{id}/estornar")
    public ApiResponse<ParcelaResponse> estornar(@PathVariable String id, @Valid @RequestBody EstornoRequest r) {
        return ApiResponse.ok(service.estornar(id, r), "Recebimento estornado");
    }

    // Parcelas de uma venda (linha "Itens" do histórico de vendas).
    @GetMapping("/api/v1/vendas/{id}/parcelas")
    public ApiResponse<List<ParcelaResponse>> daVenda(@PathVariable String id) {
        permissions.page("vendas");
        return ApiResponse.ok(service.daVenda(id));
    }

    @GetMapping("/api/v1/contas-receber/exportar")
    public ResponseEntity<byte[]> exportar(@RequestParam(defaultValue = "ABERTAS") String filtro, @RequestParam(required = false) String clienteId,
                                           @RequestParam(required = false) LocalDate de, @RequestParam(required = false) LocalDate ate) {
        permissions.page("contas_receber");
        var lista = service.todas(filtro, clienteId, de, ate);
        var subtitulo = "Filtro: " + FILTRO.getOrDefault(filtro, filtro) + (de != null || ate != null ? " · vencimento " + (de == null ? "…" : de) + " a " + (ate == null ? "…" : ate) : "");
        return excel.exportar("contas-a-receber", new Aba("Contas a receber", List.of(new Coluna("Vencimento", DATA), new Coluna("Cliente", TEXTO), new Coluna("Telefone", TEXTO),
                new Coluna("Venda", NUMERO), new Coluna("Parcela", TEXTO), new Coluna("Valor", MOEDA), new Coluna("Recebido", MOEDA), new Coluna("Falta receber", MOEDA),
                new Coluna("Situação", TEXTO), new Coluna("Dias de atraso", NUMERO), new Coluna("Pago em", DATA)),
                lista.stream().map(p -> Arrays.<Object>asList(p.vencimento(), p.cliente(), p.telefone(), p.numeroVenda(), p.numero() + "/" + p.totalParcelas(), p.valor(), p.valorPago(),
                        p.saldo(), SITUACAO.getOrDefault(p.situacao(), p.situacao()), p.diasAtraso(), p.pagoEm())).toList(),
                "Contas a receber (crediário)", subtitulo, true));
    }
}

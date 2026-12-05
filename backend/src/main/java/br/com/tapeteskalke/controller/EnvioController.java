package br.com.tapeteskalke.controller;

import br.com.tapeteskalke.dto.ApiResponse;
import br.com.tapeteskalke.dto.EnvioDtos.*;
import br.com.tapeteskalke.security.PublicRateLimiter;
import br.com.tapeteskalke.service.EnvioService;
import br.com.tapeteskalke.service.PermissionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class EnvioController {
    private final EnvioService service;
    private final PermissionService permissions;
    private final PublicRateLimiter limiter;

    public EnvioController(EnvioService service, PermissionService permissions, PublicRateLimiter limiter) {
        this.service = service;
        this.permissions = permissions;
        this.limiter = limiter;
    }

    @GetMapping("/api/v1/envios")
    public ApiResponse<?> list(@RequestParam(defaultValue = "false") boolean concluidos, @RequestParam(required = false) String situacao,
                               @RequestParam(required = false) String search, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "50") int size) {
        permissions.page("envios");
        return ApiResponse.ok(service.page(concluidos, situacao, search, page, size));
    }

    @GetMapping("/api/v1/envios/{id}")
    public ApiResponse<EnvioDetalhe> get(@PathVariable String id) {
        permissions.page("envios");
        return ApiResponse.ok(service.get(id));
    }

    @GetMapping("/api/v1/vendas/{id}/envios")
    public ApiResponse<?> daVenda(@PathVariable String id) {
        permissions.page("envios");
        return ApiResponse.ok(service.daVenda(id));
    }

    @PostMapping("/api/v1/envios")
    public ResponseEntity<ApiResponse<EnvioDetalhe>> create(@Valid @RequestBody EnvioRequest r) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok(service.create(r)));
    }

    @PutMapping("/api/v1/envios/{id}")
    public ApiResponse<EnvioDetalhe> editar(@PathVariable String id, @Valid @RequestBody EnvioEditarRequest r) {
        return ApiResponse.ok(service.editar(id, r));
    }

    @PostMapping("/api/v1/envios/{id}/eventos")
    public ApiResponse<EnvioDetalhe> evento(@PathVariable String id, @Valid @RequestBody EventoRequest r) {
        return ApiResponse.ok(service.registrarEvento(id, r));
    }

    @PostMapping("/api/v1/envios/{id}/cancelar")
    public ApiResponse<EnvioDetalhe> cancelar(@PathVariable String id, @Valid @RequestBody CancelarEnvioRequest r) {
        return ApiResponse.ok(service.cancelar(id, r));
    }

    @PostMapping("/api/v1/envios/{id}/novo-link")
    public ApiResponse<EnvioDetalhe> novoLink(@PathVariable String id) {
        return ApiResponse.ok(service.novoLink(id));
    }

    // Página pública do rastreio (sem login): só o primeiro nome, a cidade e as movimentações. Nunca consulta os Correios.
    @GetMapping("/api/v1/publico/rastreio/{token}")
    public ResponseEntity<ApiResponse<RastreioPublico>> publico(@PathVariable String token, HttpServletRequest request) {
        limiter.permitir(PortfolioController.ipDe(request));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.ok(service.publico(token)));
    }
}

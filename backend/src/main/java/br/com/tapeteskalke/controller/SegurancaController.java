package br.com.tapeteskalke.controller;

import br.com.tapeteskalke.dto.ApiResponse;
import br.com.tapeteskalke.service.EventoSegurancaService;
import br.com.tapeteskalke.service.EventoSegurancaService.EventoResponse;
import br.com.tapeteskalke.service.EventoSegurancaService.Resumo;
import java.util.List;
import org.springframework.web.bind.annotation.*;

// Avisos de acesso suspeito (só Dono/Administrador): sininho do menu, aviso no Dashboard e botão "Fui eu / ok".
@RestController
@RequestMapping("/api/v1/seguranca/eventos")
public class SegurancaController {
    private final EventoSegurancaService service;

    public SegurancaController(EventoSegurancaService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<EventoResponse>> listar(@RequestParam(defaultValue = "true") boolean pendentes) {
        return ApiResponse.ok(service.listar(pendentes));
    }

    @GetMapping("/resumo")
    public ApiResponse<Resumo> resumo() {
        return ApiResponse.ok(service.resumo());
    }

    @PostMapping("/{id}/ok")
    public ApiResponse<EventoResponse> ok(@PathVariable String id) {
        return ApiResponse.ok(service.marcarVisto(id));
    }

    @PostMapping("/ok-todos")
    public ApiResponse<Integer> okTodos() {
        return ApiResponse.ok(service.marcarTodosVistos());
    }
}

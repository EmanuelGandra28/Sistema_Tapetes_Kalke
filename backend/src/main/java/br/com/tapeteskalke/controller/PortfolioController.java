package br.com.tapeteskalke.controller;

import br.com.tapeteskalke.dto.ApiResponse;
import br.com.tapeteskalke.security.PublicRateLimiter;
import br.com.tapeteskalke.service.PermissionService;
import br.com.tapeteskalke.service.PortfolioService;
import br.com.tapeteskalke.service.ProdutoImagemService;
import br.com.tapeteskalke.service.PublicacaoSiteService;
import br.com.tapeteskalke.security.ClientIp;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PortfolioController {
    private final PortfolioService service;
    private final PublicRateLimiter limiter;
    private final PublicacaoSiteService publicacao;
    private final PermissionService permissions;
    private final ProdutoImagemService imagens;

    public PortfolioController(PortfolioService service, PublicRateLimiter limiter, PublicacaoSiteService publicacao, PermissionService permissions, ProdutoImagemService imagens) {
        this.imagens = imagens;
        this.service = service;
        this.limiter = limiter;
        this.publicacao = publicacao;
        this.permissions = permissions;
    }

    // Leitura pública (sem login) usada pelo site de portfólio na hora de gerar as páginas.
    @GetMapping("/api/v1/publico/catalogo")
    public ResponseEntity<ApiResponse<?>> catalogo(HttpServletRequest request) {
        limiter.permitir(ipDe(request));
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofSeconds(60)).cachePublic()).body(ApiResponse.ok(service.catalogo()));
    }

    // Foto pública do catálogo, com marca d'água "Tapetes Kalke" (a original guardada não muda).
    @GetMapping("/api/v1/publico/fotos/{token}")
    public ResponseEntity<byte[]> foto(@PathVariable String token) {
        return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(Duration.ofHours(12)).cachePublic()).body(imagens.fotoPublica(token));
    }

    // Botão "Atualizar site" (exige login e a permissão portfolio_publicar).
    @PostMapping("/api/v1/portfolio/publicar")
    public ApiResponse<?> publicar() {
        permissions.action("portfolio_publicar");
        publicacao.publicar();
        return ApiResponse.ok(null, "Atualização do site pedida. Ela leva de 2 a 5 minutos.");
    }

    // A regra do IP (último valor do X-Forwarded-For, acrescentado pelo proxy do Render) fica em ClientIp.
    static String ipDe(HttpServletRequest request) {
        return ClientIp.de(request);
    }
}

package br.com.tapeteskalke.security;
import br.com.tapeteskalke.repository.UsuarioRepository;
import br.com.tapeteskalke.service.EventoSegurancaService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
@Component public class JwtAuthenticationFilter extends OncePerRequestFilter {
 private final JwtTokenService tokens; private final UsuarioRepository users; private final UsuarioRateLimiter limite; private final EventoSegurancaService eventos;
 public JwtAuthenticationFilter(JwtTokenService tokens,UsuarioRepository users,UsuarioRateLimiter limite,EventoSegurancaService eventos){this.tokens=tokens;this.users=users;this.limite=limite;this.eventos=eventos;}
 // O cargo vem do banco a cada requisição: usuário desativado ou com cargo alterado perde o acesso antigo na hora.
 // A versão de sessão no token precisa bater com a do banco; logout e troca de senha a incrementam.
 // Quem está logado também tem limite de uso (UsuarioRateLimiter); ao passar, recebe 429 e o dono ganha um aviso.
 @Override protected void doFilterInternal(HttpServletRequest request,HttpServletResponse response,FilterChain chain) throws ServletException,IOException {
  UserPrincipal principal=null; String header=request.getHeader("Authorization");
  if(header!=null&&header.startsWith("Bearer ")) try { Claims c=tokens.parse(header.substring(7)); Number sv=c.get(JwtTokenService.SESSION_CLAIM,Number.class); var sessao=users.activeSession(c.getSubject()).filter(s->sv!=null&&s.getVersao()==sv.longValue()); if(sessao.isPresent()){principal=new UserPrincipal(c.getSubject(),c.get("email",String.class),sessao.get().getRole()); SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(principal,null,principal.getAuthorities()));} else SecurityContextHolder.clearContext(); } catch(Exception ignored) { SecurityContextHolder.clearContext(); principal=null; }
  if(principal!=null){ var r=limite.conferir(principal.id(),request.getRequestURI()); if(r!=UsuarioRateLimiter.Resultado.LIBERADO){ if(r==UsuarioRateLimiter.Resultado.BLOQUEADO_PRIMEIRA_VEZ) eventos.registrar(EventoSegurancaService.USO_EXCESSIVO,principal.id(),principal.email(),(UsuarioRateLimiter.exportacao(request.getRequestURI())?"Mais de "+UsuarioRateLimiter.MAXIMO_EXPORTACOES_POR_MINUTO+" exportações":"Mais de "+UsuarioRateLimiter.MAXIMO_GERAL_POR_MINUTO+" requisições")+" em 1 minuto"); SecurityContextHolder.clearContext(); muitasRequisicoes(request,response); return; } }
  chain.doFilter(request,response); }
 private static void muitasRequisicoes(HttpServletRequest request,HttpServletResponse response) throws IOException { response.setStatus(429); response.setHeader("Retry-After","60"); response.setContentType("application/json"); response.setCharacterEncoding("UTF-8"); String caminho=request.getRequestURI().replace("\\","\\\\").replace("\"","\\\""); String corpo="{\"success\":false,\"data\":null,\"message\":\"Muitas requisições. Aguarde um minuto e tente de novo\",\"errorCode\":\"MUITAS_REQUISICOES\",\"timestamp\":\""+OffsetDateTime.now(ZoneId.of("America/Sao_Paulo"))+"\",\"path\":\""+caminho+"\"}"; response.getOutputStream().write(corpo.getBytes(StandardCharsets.UTF_8)); }
}

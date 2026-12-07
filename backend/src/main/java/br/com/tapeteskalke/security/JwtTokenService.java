package br.com.tapeteskalke.security;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.MacAlgorithm;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
// Tokens de acesso assinados com HMAC. O algoritmo é fixado na subida da API (HS512 com segredo de 64+ bytes,
// senão HS256) e conferido em cada token: um token com outro "alg" no cabeçalho é recusado.
// Há dois tipos: "access" (sessão normal) e "2fa" (intermediário, só serve para enviar o código do app autenticador).
@Service public class JwtTokenService {
 // Valores de exemplo publicados no repositório: aceitar qualquer um deles permitiria forjar tokens.
 private static final List<String> PLACEHOLDERS=List.of("change-this","replace-with","change_me","changeme");
 public static final String SESSION_CLAIM="sv";
 public static final String TYPE_CLAIM="typ";
 public static final String TYPE_ACCESS="access";
 public static final String TYPE_2FA="2fa";
 /** Validade do token intermediário da verificação em duas etapas. */
 public static final long TWO_FACTOR_SECONDS=300;
 private final SecretKey key; private final MacAlgorithm alg; private final long expirationSeconds;
 public JwtTokenService(@Value("${app.jwt.secret:}") String secret,@Value("${app.jwt.expiration-seconds}") long expirationSeconds) { validate(secret); var bytes=secret.getBytes(StandardCharsets.UTF_8); this.key=Keys.hmacShaKeyFor(bytes); this.alg=bytes.length>=64?Jwts.SIG.HS512:Jwts.SIG.HS256; this.expirationSeconds=expirationSeconds; }
 static void validate(String secret) { if(secret==null||secret.isBlank()) throw new IllegalStateException("JWT_SECRET não configurado. Defina um valor aleatório com ao menos 32 bytes no .env"); if(secret.getBytes(StandardCharsets.UTF_8).length<32) throw new IllegalStateException("JWT_SECRET precisa ter ao menos 32 bytes"); var lower=secret.toLowerCase(); if(PLACEHOLDERS.stream().anyMatch(lower::contains)) throw new IllegalStateException("JWT_SECRET ainda é o valor de exemplo. Gere um segredo aleatório"); }
 public String issue(String userId,String email,String role,long sessionVersion) { return build(userId,email,role,sessionVersion,TYPE_ACCESS,expirationSeconds); }
 /** Token curto entregue depois da senha certa, quando o usuário tem verificação em duas etapas ligada. */
 public String issueTwoFactor(String userId,long sessionVersion) { return build(userId,null,null,sessionVersion,TYPE_2FA,TWO_FACTOR_SECONDS); }
 private String build(String userId,String email,String role,long sessionVersion,String type,long seconds) { Instant now=Instant.now(); var b=Jwts.builder().subject(userId).claim(TYPE_CLAIM,type).claim(SESSION_CLAIM,sessionVersion).issuedAt(Date.from(now)).expiration(Date.from(now.plusSeconds(seconds))); if(email!=null)b.claim("email",email); if(role!=null)b.claim("role",role); return b.signWith(key,alg).compact(); }
 /** Token de acesso válido (assinatura, algoritmo, validade). Tokens antigos sem "typ" são aceitos como acesso. */
 public Claims parse(String token) { var c=parseAny(token); var t=c.get(TYPE_CLAIM,String.class); if(t!=null&&!TYPE_ACCESS.equals(t)) throw new JwtException("Token não é de acesso"); return c; }
 public Claims parseTwoFactor(String token) { var c=parseAny(token); if(!TYPE_2FA.equals(c.get(TYPE_CLAIM,String.class))) throw new JwtException("Token não é da verificação em duas etapas"); return c; }
 private Claims parseAny(String token) { var jws=Jwts.parser().verifyWith(key).build().parseSignedClaims(token); if(!alg.getId().equals(jws.getHeader().getAlgorithm())) throw new JwtException("Algoritmo inesperado"); var c=jws.getPayload(); if(c.getExpiration()==null) throw new JwtException("Token sem validade"); return c; }
 public long expirationSeconds() { return expirationSeconds; }
 public String algorithm() { return alg.getId(); }
}

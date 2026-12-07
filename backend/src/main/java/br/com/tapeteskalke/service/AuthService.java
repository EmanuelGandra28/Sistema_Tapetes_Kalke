package br.com.tapeteskalke.service;
import br.com.tapeteskalke.dto.AuthDtos.*;
import br.com.tapeteskalke.dto.SegurancaDtos.LoginDoisFatoresRequest;
import br.com.tapeteskalke.entity.Usuario;
import br.com.tapeteskalke.exception.BusinessException;
import br.com.tapeteskalke.repository.UsuarioRepository;
import br.com.tapeteskalke.security.*;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
// Login: a mesma mensagem para e-mail inexistente, usuário inativo e senha errada, e o mesmo tempo de resposta
// (o bcrypt roda contra um hash falso quando o usuário não existe). Com a verificação em duas etapas ligada,
// a senha certa só rende um token intermediário de 5 minutos; o acesso sai depois do código do app.
@Service public class AuthService {
 private final UsuarioRepository users; private final PasswordEncoder encoder; private final JwtTokenService tokens; private final PermissionService permissions; private final LoginAttemptService attempts; private final DoisFatoresService doisFatores; private final EventoSegurancaService eventos;
 /** Hash de uma senha aleatória, só para gastar o mesmo tempo do bcrypt quando o e-mail não existe. */
 private final String hashFalso;
 public AuthService(UsuarioRepository users,PasswordEncoder encoder,JwtTokenService tokens,PermissionService permissions,LoginAttemptService attempts,DoisFatoresService doisFatores,EventoSegurancaService eventos){this.users=users;this.encoder=encoder;this.tokens=tokens;this.permissions=permissions;this.attempts=attempts;this.doisFatores=doisFatores;this.eventos=eventos;this.hashFalso=encoder.encode(UUID.randomUUID().toString());}
 @Transactional public LoginResponse login(LoginRequest r,String ip){
  var email=r.email().trim(); attempts.checkAllowed(email,ip);
  var user=users.findByEmailIgnoreCaseAndAtivoTrue(email).orElse(null);
  boolean senhaOk=encoder.matches(r.senha(),user==null?hashFalso:user.getSenhaHash());
  if(user==null||!senhaOk){ int falhas=attempts.failed(email,ip); if(falhas==LoginAttemptService.maxFailures()) eventos.registrar(EventoSegurancaService.LOGIN_BLOQUEADO,user==null?null:user.getId(),email,falhas+" senhas erradas seguidas; bloqueado por 15 minutos"+(user==null?" (e-mail não cadastrado ou inativo)":"")); throw invalid(); }
  attempts.succeeded(email,ip);
  if(user.isTotpAtivo()) return LoginResponse.desafio(tokens.issueTwoFactor(user.getId(),user.getSessaoVersao()),JwtTokenService.TWO_FACTOR_SECONDS);
  return concluir(user); }
 @Transactional public LoginResponse loginDoisFatores(LoginDoisFatoresRequest r){
  io.jsonwebtoken.Claims c; try{c=tokens.parseTwoFactor(r.token());}catch(Exception e){throw expirado();}
  var user=users.findById(c.getSubject()).filter(Usuario::isAtivo).orElseThrow(this::expirado);
  Number sv=c.get(JwtTokenService.SESSION_CLAIM,Number.class);
  if(sv==null||sv.longValue()!=user.getSessaoVersao()||!user.isTotpAtivo()) throw expirado();
  doisFatores.verificarNoLogin(user,r.codigo());
  return concluir(user); }
 private LoginResponse concluir(Usuario u){ eventos.acessoConcluido(u.getId(),u.getEmail()); var role=u.getCargo().getCodigo(); var user=new UserResponse(u.getId(),u.getNome(),u.getEmail(),role,u.getTema(),permissions.pagesFor(role),permissions.actionsFor(role),u.isTotpAtivo()); return LoginResponse.acesso(tokens.issue(u.getId(),u.getEmail(),role,u.getSessaoVersao()),tokens.expirationSeconds(),user); }
 @Transactional public void logout(UserPrincipal p){users.revokeSessions(p.id());}
 @Transactional(readOnly=true) public UserResponse me(UserPrincipal p){var u=users.findById(p.id());return new UserResponse(p.id(),u.map(Usuario::getNome).orElse(p.email()),p.email(),p.role(),u.map(Usuario::getTema).orElse("verde"),permissions.pagesFor(p.role()),permissions.actionsFor(p.role()),u.map(Usuario::isTotpAtivo).orElse(false));}
 @Transactional public void alterarTema(UserPrincipal p,String tema){users.findById(p.id()).ifPresent(u->u.setTema(tema));}
 private BusinessException invalid(){return new BusinessException("CREDENCIAIS_INVALIDAS","E-mail ou senha inválidos",HttpStatus.UNAUTHORIZED);}
 private BusinessException expirado(){return new BusinessException("DESAFIO_2FA_EXPIRADO","A etapa do código expirou. Entre de novo com e-mail e senha",HttpStatus.UNAUTHORIZED);}
}

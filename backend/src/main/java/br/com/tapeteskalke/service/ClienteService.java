package br.com.tapeteskalke.service;
import br.com.tapeteskalke.dto.*; import br.com.tapeteskalke.dto.ClienteDtos.*; import br.com.tapeteskalke.entity.Cliente; import br.com.tapeteskalke.exception.ResourceNotFoundException; import br.com.tapeteskalke.repository.ClienteRepository; import br.com.tapeteskalke.util.Normalizer; import java.time.*; import org.springframework.data.domain.*; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional;
@Service public class ClienteService { private final ClienteRepository repo; private final AuditService audit; private final Clock clock; private final br.com.tapeteskalke.repository.VendaRepository vendas; public ClienteService(ClienteRepository repo,AuditService audit,Clock clock,br.com.tapeteskalke.repository.VendaRepository vendas){this.repo=repo;this.audit=audit;this.clock=clock;this.vendas=vendas;}
 @Transactional(readOnly=true) public Historico historico(String id){
  var c=active(id);
  var lista=vendas.historyByClient(id).stream().map(v->new HistoricoVenda(v.getId(),v.getNumeroVenda(),v.getDataVenda(),v.getStatus(),v.getFormaPagamento(),v.getDesconto(),v.getTotalVenda(),v.getItens().stream().map(i->new HistoricoItem(i.getProdutoNomeSnapshot(),i.getQuantidade(),i.getPrecoUnitario(),i.getSubtotal(),SobMedida.descrever(i.getLarguraM(),i.getComprimentoM(),i.getAreaM2(),i.getPrecoM2()))).toList())).toList();
  var finalizadas=lista.stream().filter(v->"FINALIZADA".equals(v.status())).toList();
  var total=finalizadas.stream().map(HistoricoVenda::total).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add);
  var ticket=finalizadas.isEmpty()?java.math.BigDecimal.ZERO:total.divide(java.math.BigDecimal.valueOf(finalizadas.size()),2,java.math.RoundingMode.HALF_UP);
  var ultima=finalizadas.stream().map(HistoricoVenda::data).max(LocalDate::compareTo).orElse(null);
  return new Historico(response(c),total,finalizadas.size(),ticket,ultima,lista);}
 @Transactional(readOnly=true) public PageResponse<Response> list(String search,int page,int size){return PageResponse.from(repo.search(search==null?"":search.trim(),PageRequest.of(page,Math.min(Math.max(size,1),100),Sort.by("nome"))).map(this::response));}
 @Transactional(readOnly=true) public Response get(String id){return response(active(id));}
 // Todos os clientes ativos, para exportação.
 @Transactional(readOnly=true) public java.util.List<Response> todos(){return repo.search("",PageRequest.of(0,10000,Sort.by("nome"))).map(this::response).getContent();}
 @Transactional public Response create(Request r){var c=new Cliente();copy(c,r);audit.created(c);return response(repo.save(c));}
 @Transactional public Response update(String id,Request r){var c=active(id);copy(c,r);audit.changed(c);return response(c);}
 @Transactional public void delete(String id){var c=active(id);c.setAtivo(false);c.setDeletedAt(OffsetDateTime.now(clock));c.setDeletedBy(audit.userId());audit.changed(c);}
 public Cliente active(String id){return repo.activeById(id).orElseThrow(()->new ResourceNotFoundException("Cliente",id));}
 private void copy(Cliente c,Request r){c.setNome(r.nome().trim());c.setTelefone(Normalizer.digits(r.telefone()));c.setEmail(Normalizer.blankToNull(r.email()));c.setRazaoSocial(Normalizer.blankToNull(r.razaoSocial()));c.setCnpj(Normalizer.digits(r.cnpj()));c.setEndereco(Normalizer.blankToNull(r.endereco()));c.setBairro(Normalizer.blankToNull(r.bairro()));c.setCidade(Normalizer.blankToNull(r.cidade()));c.setCep(Normalizer.digits(r.cep()));c.setDataNascimento(r.dataNascimento());c.setObservacoes(Normalizer.blankToNull(r.observacoes()));if(r.statusCadastral()!=null)c.setStatusCadastral(r.statusCadastral());}
 public Response response(Cliente c){return new Response(c.getId(),c.getNome(),c.getTelefone(),c.getEmail(),c.getCidade(),c.getStatusCadastral(),classification(c),c.getUltimaCompra(),c.getTotalCompras(),c.isAtivo(),c.getRazaoSocial(),c.getCnpj(),c.getEndereco(),c.getBairro(),c.getCep(),c.getDataNascimento(),c.getObservacoes());}
 private String classification(Cliente c){if("INATIVO".equals(c.getStatusCadastral()))return "INATIVO";if(c.getUltimaCompra()==null)return "NOVO";long months=java.time.temporal.ChronoUnit.MONTHS.between(c.getUltimaCompra().withDayOfMonth(1),LocalDate.now(clock).withDayOfMonth(1));return months>=2?"ATENCAO_INATIVO":months>=1?"ATENCAO":"ATIVO";}
}
# Sistema Tapetes Kalke

Sistema de gestão da loja (vendas, estoque, compras, produção, entregas e relatórios). As telas são em React e a API em Java 21/Spring Boot.

## Onde cada parte fica no ar

| Parte | Serviço | Atualiza sozinho? |
|---|---|---|
| Telas (site) | GitHub Pages: `https://emanuelgandra28.github.io/Sistema_Tapetes_Kalke/` | Sim, a cada push na `main` |
| API Java | Render (plano grátis) | Sim, a cada push na `main` |
| Banco de dados | Supabase (PostgreSQL) | As tabelas são criadas e atualizadas pela própria API (Flyway) |

No plano grátis, o Render "adormece" a API depois de 15 minutos sem uso. O primeiro acesso depois disso leva cerca de 1 minuto; os seguintes são normais.

## Publicar pela primeira vez

Isso só precisa ser feito uma vez.

### 1. Banco no Supabase

1. Em [supabase.com/dashboard](https://supabase.com/dashboard), crie um projeto novo (por exemplo, `tapetes-kalke`). Anote a senha do banco escolhida na criação.
2. Abra **Connect** (botão no topo do projeto) e escolha **Session pooler**. Use esses dados no Render:
   - `DB_URL`: `jdbc:postgresql://<host do pooler>:5432/postgres?sslmode=require` (por exemplo, `aws-0-sa-east-1.pooler.supabase.com`).
   - `DB_USERNAME`: o usuário mostrado, no formato `postgres.<id-do-projeto>`.
   - `DB_PASSWORD`: a senha do banco.

   Use o **Session pooler**, não a "Direct connection": o Render não acessa a conexão direta.

Não é preciso rodar nenhum SQL no Supabase: a API cria todas as tabelas ao iniciar. A migration `V8` também liga o RLS em todas as tabelas, então elas não ficam expostas pela API REST automática do Supabase.

### 2. API no Render

1. Em [render.com](https://render.com), entre com a conta do GitHub.
2. Clique em **New > Blueprint** e escolha este repositório. O Render lê o `render.yaml` e cria o serviço `tapetes-kalke-api`.
3. Preencha as variáveis pedidas:
   - `DB_URL`, `DB_USERNAME` e `DB_PASSWORD`: os dados do Supabase.
   - `BOOTSTRAP_ADMIN_EMAIL` e `BOOTSTRAP_ADMIN_PASSWORD`: o e-mail e a senha do primeiro usuário (cargo ADMINISTRADOR, com os mesmos poderes do DONO). Use uma senha nova, que você não use em outros lugares.

   O `JWT_SECRET` e a `TOTP_ENCRYPTION_KEY` (chave que cifra o segredo da verificação em duas etapas) são gerados automaticamente pelo Render. Se o serviço foi criado à mão (sem o Blueprint), crie `TOTP_ENCRYPTION_KEY` em **Environment** com 32+ caracteres aleatórios (`openssl rand -base64 32`) e **não troque depois** que alguém ligar a verificação em duas etapas. `API_DOCS_ENABLED` fica `false` (Swagger desligado e rotas dele fechadas em produção).
4. Aguarde o primeiro deploy (alguns minutos). O endereço fica parecido com `https://tapetes-kalke-api.onrender.com`; abra `.../actuator/health` e confira se aparece `{"status":"UP"}`.

O `backend/Dockerfile` é só a receita que o Render usa para montar a API. Você não precisa instalar nem usar Docker.

### 3. Telas no GitHub Pages

1. No GitHub, abra **Settings > Secrets and variables > Actions > Variables** e crie a variável `API_URL` com o endereço do Render terminado em `/api/v1` (por exemplo, `https://tapetes-kalke-api.onrender.com/api/v1`).
2. Em **Settings > Pages**, escolha **GitHub Actions** como fonte.
3. Em **Actions > Publicar telas no GitHub Pages**, clique em **Run workflow** (ou faça um push que altere algo em `frontend/`).

### 4. Primeiro acesso

1. Entre com o e-mail e a senha do `BOOTSTRAP_ADMIN_*`.
2. Em **Configurações**, troque a senha e cadastre os demais usuários.
3. No Render, apague a variável `BOOTSTRAP_ADMIN_PASSWORD`: ela só é usada para criar o primeiro usuário.

## Rodar no computador (opcional)

Só é necessário para desenvolver. Para usar o sistema, basta o site publicado.

1. Copie `.env.example` para `.env` e preencha os segredos. `JWT_SECRET` é obrigatório: a API não inicia sem um segredo aleatório de ao menos 32 bytes.
2. Tenha um PostgreSQL 16 rodando (instalado no Windows) com o banco `tapetes_kalke` criado.
3. Em `backend`, execute `mvn spring-boot:run`.
4. Em `frontend`, execute `npm install` e `npm run dev`, e abra `http://localhost:5173`.

A documentação da API fica em `/swagger-ui/index.html` quando `API_DOCS_ENABLED=true`.

## Testes automáticos

A cada push, o GitHub roda os testes do backend e o lint e build das telas (**Actions > Testes**). Um X vermelho no commit indica que algo quebrou.

## Atualização de 05/12/2026

- **Gerar compra pela Sugestão de compra** (Estoque → Sugestão de compra): marque os itens, ajuste quantidade e custo (o custo vem do preço de custo do produto) e clique em **Gerar compra**. É criada uma compra por fornecedor principal, pelo mesmo serviço da tela Compras (mesmas regras de estoque, tudo numa transação: se uma falhar, nenhuma é gravada). Produto sem fornecedor exige escolher um. Exige a permissão "Criar compra". Endpoint: `POST /api/v1/estoque/sugestao-compra/gerar`.
- **Número da compra**: a migration `V23__numero_compra.sql` cria o número sequencial (as compras antigas são numeradas pela ordem de criação). Ela roda sozinha no Supabase no próximo deploy da API.
- **Ajuda que aponta para a tela**: no passeio da primeira visita, cada passo com `alvo` (em `frontend/src/content/ajuda.js`) destaca o elemento marcado com `data-ajuda="<alvo>"` e mostra um balão com Próximo/Voltar/Pular; Esc fecha. Se o elemento não estiver na tela, o passo aparece no painel lateral.
- **Configurações → Mensagens → "Enviar teste para o meu número"**: abre o WhatsApp (link `wa.me`, com 55) com a prévia preenchida com dados de exemplo. Não usa o gateway. O número fica guardado só no navegador.
- **Ícones do aplicativo** (`frontend/public`): refeitos com a mesma arte da logomarca (`components/Logo.jsx`).
- **Tapete sob medida** (migration `V24__sob_medida_preco_m2.sql`): o produto ganha `preco_m2`; o item da venda pode levar `larguraM` e `comprimentoM` (até 20 m, 2 casas). O servidor calcula área e preço (`SobMedida`), não baixa o estoque e abre uma ordem de produção de encomenda (`origem = VENDA`) ligada à venda e ao item. A ficha técnica do produto vendido por m² vale para 1 m². Cancelar a venda cancela a ordem aberta; ordem já finalizada põe o tapete no estoque comercial. `GET /api/v1/vendas/{id}/itens` traz medidas e ordem.
- **Rastreio manual de envios** (migration `V25__envio_rastreio.sql`, tabelas `envio` e `envio_evento`): tela Envios (`/envios`), sem consulta automática aos Correios. Código S10 validado pelo dígito verificador, link para a página oficial dos Correios com o código preenchido, movimentações registradas à mão, link público `GET /api/v1/publico/rastreio/{token}` (token aleatório de 43 caracteres, só primeiro nome e cidade, limite de 30 consultas/min por IP, expira 30 dias após a entrega) e página `/rastreio/:token` nas telas. Botão `wa.me` com o texto "Envio de encomendas" de Mensagens. Permissões `envios`, `envios_criar`, `envios_atualizar`, `envios_cancelar`.
- **Crediário e Contas a receber** (migration `V26__crediario_contas_receber.sql`, tabelas `parcela` e `parcela_pagamento`, forma de pagamento `CREDIARIO`, `cliente.limite_credito`): parcelas mensais geradas com a venda (centavos na 1ª), recebimento inteiro ou parcial, estorno com motivo (não apaga), cancelamento da venda cancela as parcelas em aberto, aviso no Dashboard, Excel (`/api/v1/contas-receber/exportar`) e lembrete `wa.me` (texto "Lembrete de parcela" em Mensagens). Permissões `contas_receber`, `contas_receber_receber`, `contas_receber_estornar` e `crediario_exceder_limite` (por padrão só o dono). Sem juros nem multa.

As migrations V24, V25 e V26 rodam sozinhas no Supabase no próximo deploy da API.

## Atualização de 07/12/2026 (segurança)

- **Verificação em duas etapas (TOTP)** opcional por usuário, recomendada ao Dono/Administrador: Configurações mostra QR code + chave, confirma com código e gera 10 códigos de recuperação (só o hash bcrypt fica no banco). Login com 2FA devolve um token intermediário de 5 minutos (`POST /api/v1/auth/login/2fa`), que não serve como acesso. Desligar ou gerar novos códigos exige senha + código; o Dono/Administrador pode desligar a de outro usuário (`POST /api/v1/usuarios/{id}/2fa/desativar`). Segredo TOTP cifrado com AES-256-GCM (variável `TOTP_ENCRYPTION_KEY`); o mesmo código não vale duas vezes; 5 erros bloqueiam por 15 minutos.
- **Avisos de segurança** (`evento_seguranca`): login bloqueado, código 2FA errado repetido, entrada de IP + navegador nunca vistos (`usuario_acesso_conhecido`), senha alterada/redefinida, 2FA ligada/desligada, código de recuperação usado. Sininho e aviso no Dashboard para Dono/Administrador, com "Fui eu / ok" (`/api/v1/seguranca/eventos`).
- **Login**: mesma mensagem e mesmo tempo (bcrypt contra hash falso) para e-mail inexistente, inativo ou senha errada; limite de tentativas pelo IP real (último valor do `X-Forwarded-For` do Render). JWT com algoritmo fixo (HS512 com segredo de 64+ bytes, senão HS256) conferido em cada token.
- **Sem lançamento em dobro**: recebimento de parcela exige `Idempotency-Key` (reenvio devolve o mesmo resultado); cancelamento de venda/compra/ordem e finalização de ordem travam a linha (`SELECT ... FOR UPDATE`) antes de conferir o status.
- **Fotos públicas com marca d'água**: o catálogo público expõe só um token por foto (`produto_imagem.token_publico`) e `GET /api/v1/publico/fotos/{token}` entrega um JPG com "Tapetes Kalke" no canto (só de tapetes no site); a original continua só em `/api/v1/imagens/{id}`. O site portfólio passou a baixar desta rota (publique a API antes do site).
- **Cabeçalhos**: API com HSTS, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy` e CSP; Swagger só abre com `API_DOCS_ENABLED=true`. Telas com `<meta>` Content-Security-Policy (só o próprio site e a origem de `VITE_API_URL`, sem `unsafe-eval`) e `referrer` `strict-origin-when-cross-origin`; build sem `.map`.
- **Dependências**: Spring Boot 3.5.16, springdoc 2.8.17, jjwt 0.12.7, POI 5.5.1, TwelveMonkeys imageio-webp; front com react-router 7.18.7, vite 6.4.6, axios 1.22, vitest 5 e sem `zod`/`@hookform/resolvers` (não usados). `.github/dependabot.yml` abre pedidos de atualização semanais (Maven, npm e GitHub Actions).
- **Limite de uso para quem está logado**: até 600 requisições e 15 exportações para Excel por minuto, por usuário; acima disso a API responde 429 e o Dono/Administrador recebe o aviso "Muitas requisições ou exportações em pouco tempo".
- **Primeiro administrador**: só é criado com o banco sem nenhum usuário, e nesse caso o sistema não sobe se `BOOTSTRAP_ADMIN_PASSWORD` for a de exemplo ou fraca (mínimo 12 caracteres, 3 tipos entre minúsculas, maiúsculas, números e símbolos, sem palavras óbvias como "senha", "admin" ou "kalke"). Com usuários já cadastrados, a variável é ignorada.
- **Prova de autoria nas fotos**: o JPG da rota pública leva, escondido no arquivo (marcador COM), o aviso de direitos e o código da foto.
- **Direitos**: o arquivo `LICENSE` deixa claro que o repositório é público só para a publicação gratuita e que todos os direitos são reservados.

A migration `V27__seguranca_2fa_eventos.sql` roda sozinha no Supabase no próximo deploy.

## Atualização de 14/12/2026 (login e servidor dormindo)

Só telas; a API e o banco não mudam.

- **Login em monitor largo**: `main.login` (e `main.centered`) sai do limite `max-width:1500px` do `main`, então o fundo cobre a largura toda.
- **Sessão vencida volta ao login sozinha**: `frontend/src/utils/sessao.js` lê o `exp` do JWT (sem conferir assinatura; quem decide continua sendo a API). O `AuthContext` agenda o fim da sessão para o vencimento, confere de novo em `focus`/`visibilitychange` e, ao restaurar a sessão com token vencido, vai direto ao login. O aviso "Sua sessão expirou" aparece uma vez na tela de login (`sessionStorage` `tk_aviso_login`).
- **Servidor dormindo**: o interceptor do axios avisa quando uma chamada com sessão aberta falha por rede ou 502/503/504. O `Layout` mostra a faixa "Sem resposta do servidor" e o `AuthContext` chama `GET /auth/me` a cada 10 s (com `semAvisoServidorFora`): resposta boa recarrega todas as consultas (`invalidateQueries`); 401/403 leva ao login.
- **Novidades**: versão `2026.12.14` em `frontend/src/content/novidades.js`. Regra: toda mudança visível na tela ganha uma versão no topo, para o pop-up abrir no 1º login depois da publicação.

## Documentos internos

Prompts, planejamentos, briefings, a visão geral e o histórico de novidades ficam na pasta `privado/`, que está no `.gitignore` e não vai para o GitHub.

## Decisões de integridade

- Valores monetários e quantidades usam `BigDecimal`.
- Venda, compra, produção, cancelamentos e ajustes são transacionais.
- Produtos são bloqueados pessimisticamente durante alterações de saldo; o banco também impede saldos negativos.
- Estoque comercial e de produção são independentes e todo movimento gera histórico.
- Cancelamentos preservam histórico e emitem movimentos de estorno.
- A API é a fonte de verdade para preço, saldo, totais e permissões.

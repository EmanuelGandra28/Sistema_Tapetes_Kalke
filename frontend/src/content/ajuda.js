// Ajuda de cada tela. Um passo com `alvo` é apontado por um balão no passeio da primeira visita: o elemento da tela precisa ter data-ajuda="<alvo>" (sem ele, o passo aparece no painel lateral).
// Um passo com `acao` só aparece para quem tem aquela permissão (o vendedor não vê "Cancelar venda" se não pode cancelar).
// `rota` liga a ajuda ao endereço da tela; `pagina` é a permissão de página exigida.
export const AJUDA = {
  dashboard: {
    rota: '/dashboard', pagina: 'dashboard', titulo: 'Dashboard',
    resumo: 'A visão do dia: quanto a loja vendeu, o que precisa de atenção no estoque e na produção, e as entregas de hoje. Cada pessoa vê só os blocos do seu cargo.',
    passos: [
      { texto: 'Olhe primeiro os cartões do topo: vendas de hoje, vendas do mês (com a comparação com o mês passado), valor médio por venda e lucro bruto.' },
      { alvo: 'dashboard-estoque', texto: 'Em "Estoque que exige atenção", veja os tapetes baixos ou esgotados. Um aviso de "sem ficha técnica" significa que a produção automática não consegue abrir ordem para aquele tapete.' },
      { alvo: 'dashboard-entregas', texto: 'Em "Entregas de hoje", confira horário, cliente e bairro de cada entrega pendente.' },
      { texto: 'Em "Clientes", veja quantos estão há mais de 2 meses sem comprar: são os candidatos a uma mensagem de volta.' },
      { alvo: 'dashboard-seguranca', texto: 'Para o Dono e o Administrador: o quadro "Avisos de segurança" (e o sininho no alto da tela) mostra login bloqueado por senha errada, código do app errado várias vezes, entrada de um aparelho ou rede nunca vistos e mudanças de senha ou da verificação em duas etapas. Se foi alguém da loja, clique em "Fui eu / ok". Se não reconhece, troque a senha da pessoa e ligue a verificação em duas etapas.', acao: 'configuracoes_editar' }
    ],
    exemplos: ['Terça de manhã: o dashboard mostra 3 tapetes "Baixo". Você abre Ordens de produção e confere se já existe uma ordem automática para eles.'],
    duvidas: [
      { p: 'Por que não vejo alguns blocos?', r: 'Cada cargo vê só o que precisa. O Dono ajusta isso em Configurações → Permissões.' },
      { p: 'Os números estão zerados.', r: 'Os valores contam vendas finalizadas. Venda cancelada não entra.' },
      { p: 'Apareceu "Sem resposta do servidor" no topo.', r: 'O servidor dorme quando o sistema fica um tempo sem uso e leva até 1 minuto para acordar. Não precisa apertar F5: a tela tenta de novo a cada 10 segundos e se atualiza sozinha.' },
      { p: 'A tela voltou para o login sozinha.', r: 'Por segurança, cada entrada vale 1 hora. Depois disso o sistema pede o login de novo, mesmo com a tela parada.' }
    ]
  },
  clientes: {
    rota: '/clientes', pagina: 'clientes', titulo: 'Clientes',
    resumo: 'Cadastro de clientes e acompanhamento de quem está sumido. O sistema calcula a situação de cada um pela data da última compra.',
    passos: [
      { alvo: 'clientes-busca', texto: 'Use a busca para achar por nome, telefone ou cidade. Ela espera você parar de digitar para consultar.' },
      { alvo: 'clientes-novo', texto: 'Clique em "Novo cliente" e preencha ao menos nome e telefone (com DDD).', acao: 'clientes_criar' },
      { texto: 'Veja a etiqueta de cada cliente: Novo (nunca comprou), Ativo, Atenção (1 mês sem comprar) ou Atenção (Inativo) (2 meses ou mais).' },
      { texto: 'Nos clientes com 2 meses ou mais sem comprar, "Chamar no WhatsApp" abre a conversa com a mensagem pronta. O texto é editado em Configurações → Mensagens.' },
      { texto: '"Histórico" mostra todas as compras do cliente.' },
      { texto: 'Use "Editar" para corrigir dados e "Excluir" para tirar da lista; o histórico de vendas é mantido.', acao: 'clientes_editar' }
    ],
    exemplos: ['A Maria não compra há 3 meses: o cartão dela mostra "Atenção (Inativo)". Você clica em "Chamar no WhatsApp", confere o texto e envia.'],
    duvidas: [
      { p: 'O botão de WhatsApp está cinza.', r: 'O cliente está sem telefone válido. Edite o cadastro e informe DDD + número.' },
      { p: 'O botão não aparece.', r: 'Ele só aparece com 2 meses ou mais sem comprar.' }
    ]
  },
  reativacao: {
    rota: '/reativacao', pagina: 'reativacao', titulo: 'Reativação de clientes',
    resumo: 'Traz de volta pelo WhatsApp quem está há 2 meses ou mais sem comprar. Você monta a campanha, aprova, e o sistema envia até 3 mensagens a cada cliente, no horário comercial.',
    passos: [
      { texto: 'Confira o painel do topo: se o envio está ligado, quantas mensagens do plano já foram usadas no mês e se está dentro do horário (8h às 20h).' },
      { texto: 'Em "Quem pode receber" estão os clientes com 2 meses ou mais sem comprar, telefone válido e autorização registrada. Para aparecer, registre a autorização na tela de Clientes.' },
      { texto: 'Clique em "Nova campanha", dê um nome, marque os clientes e escolha os dias entre as mensagens e o máximo por dia.', acao: 'reativacao_gerenciar' },
      { texto: 'A campanha nasce como rascunho. Só depois de "Aprovar e iniciar" as mensagens começam a sair.', acao: 'reativacao_gerenciar' },
      { texto: 'Use "Pausar" ou "Cancelar campanha" a qualquer momento. Quem responder, ou pedir para sair, para de receber.', acao: 'reativacao_gerenciar' },
      { texto: '"Ver resultados" mostra quantos receberam, quantos responderam, o que disseram e quantos voltaram a comprar em até 30 dias.' }
    ],
    exemplos: ['Em novembro há 30 clientes autorizados sem comprar. Você cria a campanha "Volta de novembro", marca os 30, aprova e acompanha os resultados nos dias seguintes.'],
    duvidas: [
      { p: 'Posso mandar para qualquer cliente?', r: 'Não. Só para quem autorizou. A autorização é registrada na tela de Clientes, e o cliente pode pedir para sair respondendo SAIR.' },
      { p: 'Os textos podem ser mudados?', r: 'Sim, em Configurações → Mensagens (as 3 mensagens da reativação).' },
      { p: 'Aprovei e nada foi enviado.', r: 'As mensagens só saem entre 8h e 20h, respeitando o limite por dia e a cota do mês. O painel do topo mostra o motivo.' }
    ]
  },
  produtos: {
    rota: '/produtos', pagina: 'produtos', titulo: 'Estoque e produtos',
    resumo: 'Os tapetes e as matérias-primas. Cada produto tem dois saldos separados: o Comercial (pronto para vender) e o de Produção (matéria-prima para fabricar).',
    passos: [
      { alvo: 'produtos-busca', texto: 'Em "Produtos", busque pelo nome ou código de barras. A coluna Status mostra OK, Baixo ou Esgotado.' },
      { alvo: 'produtos-novo', texto: 'Cadastre com "Novo produto": nome, tipo, preço de custo e de venda, e o estoque mínimo. O mínimo é a quantidade que dispara o alerta.', acao: 'produtos_criar' },
      { texto: '"Fotos" permite anexar até 8 imagens por produto; a primeira vira a principal e aparece nas listas e nas ordens de produção.', acao: 'produtos_imagens' },
      { texto: 'Para um tapete aparecer no site da loja, edite o produto e, em "Site (portfólio)", escolha "Sim, à venda" (com preço) ou "Só como foto na galeria". Escolha também a linha e coloque fotos no botão "Fotos". O quadro colorido logo abaixo diz se o tapete vai aparecer no site e, se não, por quê.', acao: 'produtos_editar' },
      { alvo: 'atualizar-site', texto: 'O site se atualiza sozinho a cada 6 horas. Para ver a mudança antes, use "Atualizar site" no topo da tela; ela aparece em 2 a 5 minutos.', acao: 'portfolio_publicar' },
      { texto: '"Ficha técnica" é a receita: quanto de cada matéria-prima vai em uma unidade do tapete. Sem ela, a produção automática não abre ordem.', acao: 'produtos_editar' },
      { texto: '"Ajustar estoque" corrige o saldo (positivo ou negativo) e exige um motivo, que fica registrado.', acao: 'estoque_ajustar' },
      { alvo: 'estoque-abas', texto: 'Na aba "Movimentações" veja toda entrada e saída, com saldo antes e depois e quem fez. "Inventário" compara a contagem física com o sistema; "Sugestão de compra" lista o que falta de matéria-prima.' },
      { alvo: 'gerar-compra', texto: 'Na "Sugestão de compra", marque os itens, ajuste a quantidade e o custo se precisar e clique em "Gerar compra": o sistema cria uma compra para cada fornecedor e já dá entrada no estoque de produção. Produto sem fornecedor pede que você escolha um.', acao: 'compras_criar' }
    ],
    exemplos: ['Você contou 12 tapetes na prateleira e o sistema diz 14. Em "Ajustar estoque" lance -2 com o motivo "contagem física".'],
    duvidas: [
      { p: 'O saldo pode ficar negativo?', r: 'Não. O sistema recusa a operação que deixaria o saldo abaixo de zero.' },
      { p: 'Qual a diferença entre os dois estoques?', r: 'Comercial é o que está pronto para vender. Produção é a matéria-prima guardada para fabricar.' }
    ]
  },
  vendas: {
    rota: '/vendas', pagina: 'vendas', titulo: 'Vendas',
    resumo: 'Registro das vendas. O servidor recalcula preços e totais, baixa o estoque e atualiza o histórico do cliente sozinho.',
    passos: [
      { texto: 'Escolha o cliente e o produto, informe a quantidade e clique em "Adicionar item". Repita para cada tapete.', acao: 'vendas_criar' },
      { texto: 'Escolha a forma de pagamento, dê desconto se for o caso e confira o total.', acao: 'vendas_criar' },
      { texto: 'No "Crediário da loja", informe o número de parcelas e o 1º vencimento: as outras vencem no mesmo dia dos meses seguintes, sem juros. A prévia mostra cada parcela.', acao: 'vendas_criar' },
      { alvo: 'vendas-finalizar', texto: 'Clique em "Finalizar venda". Pagando por PIX, o QR Code aparece na hora.', acao: 'vendas_criar' },
      { texto: 'No histórico, filtre por período e use "Exportar Excel". O histórico é dividido em páginas. Em "Itens", a venda no crediário mostra também as parcelas.' },
      { texto: '"Enviar" cadastra o envio da venda pelos Correios (tela Envios).', acao: 'envios_criar' },
      { texto: '"Cancelar venda" devolve o estoque e pede o motivo. Se a entrega já saiu para a rota, o cancelamento é bloqueado. As parcelas em aberto do crediário são canceladas junto.', acao: 'vendas_cancelar' }
    ],
    exemplos: ['Cliente leva 2 tapetes e ganha R$ 20 de desconto: adicione os 2 itens, digite 20 em Desconto e finalize.',
      'Venda de R$ 1.000,00 em 3 vezes no crediário: as parcelas ficam R$ 333,34 + R$ 333,33 + R$ 333,33 (o centavo que sobra vai na primeira).'],
    duvidas: [
      { p: 'Cliquei duas vezes em Finalizar. Duplicou?', r: 'Não. A mesma tentativa nunca gera duas vendas.' },
      { p: 'Não acho o produto.', r: 'Só aparecem produtos ativos e marcados como "pode ser vendido".' },
      { p: 'O crediário foi recusado por limite.', r: 'O cliente tem um limite de crédito no cadastro e a venda passaria dele (somando o que já está em aberto). Quem tem a permissão "Vender no crediário acima do limite" (por padrão, o dono) vê uma caixa para confirmar.' },
      { p: 'Cancelei uma venda no crediário que já tinha parcela paga.', r: 'As parcelas em aberto são canceladas. O que já foi recebido continua registrado em Contas a receber; a devolução do dinheiro é combinada com o cliente fora do sistema.' }
    ]
  },
  compras: {
    rota: '/compras', pagina: 'compras', titulo: 'Compras',
    resumo: 'Entrada de mercadoria e matéria-prima. Ao registrar, o estoque aumenta.',
    passos: [
      { texto: 'A lista mostra cada compra com número, data, fornecedor, total e situação (Finalizada ou Cancelada). Ela é dividida em páginas.' },
      { alvo: 'compras-nova', texto: 'Clique em "Nova compra", escolha o fornecedor (ou digite um nome) e a data.', acao: 'compras_criar' },
      { texto: 'Adicione os itens, o destino do estoque (Comercial ou Produção), a quantidade e o preço unitário.', acao: 'compras_criar' },
      { texto: 'Para desfazer, use "Cancelar compra" com o motivo. Se o estoque já foi usado, o cancelamento é bloqueado.', acao: 'compras_cancelar' }
    ],
    exemplos: ['Chegaram 50 kg de malha: registre o item com destino "Produção" para o saldo de matéria-prima subir.'],
    duvidas: [{ p: 'A compra entra no custo do tapete?', r: 'O custo usado nos relatórios vem do preço de custo do produto. Atualize o custo quando o fornecedor mudar o preço.' }, { p: 'Dá para gerar a compra sem digitar tudo?', r: 'Sim. Em Estoque → Sugestão de compra, marque o que falta e use "Gerar compra". As compras criadas aparecem aqui com número.' }]
  },
  fornecedores: {
    rota: '/fornecedores', pagina: 'fornecedores', titulo: 'Fornecedores',
    resumo: 'Cadastro das empresas de quem a loja compra.',
    passos: [
      { texto: 'Cadastre empresa, CNPJ, telefone e e-mail.' },
      { texto: 'O fornecedor cadastrado pode ser escolhido na tela de Compras e no cadastro do produto.' }
    ],
    exemplos: [], duvidas: []
  },
  funcionarios: {
    rota: '/funcionarios', pagina: 'funcionarios', titulo: 'Funcionários',
    resumo: 'Cadastro da equipe: cargo, situação, contato e salário (o salário só aparece para Dono e Gerente).',
    passos: [
      { texto: 'Cadastre cada pessoa com cargo e data de contratação.', acao: 'funcionarios_criar' },
      { texto: 'Para o entregador ver as próprias entregas, o e-mail do cadastro de funcionário deve ser o mesmo do usuário dele.' },
      { texto: 'Marque Férias ou Inativo em vez de excluir, para manter o histórico.', acao: 'funcionarios_editar' }
    ],
    exemplos: [], duvidas: [{ p: 'Funcionário é a mesma coisa que usuário?', r: 'Não. Usuário é quem entra no sistema (Configurações → Usuários); funcionário é o cadastro da pessoa na loja. Ligam-se pelo e-mail.' }]
  },
  'ordens-producao': {
    rota: '/ordens-producao', pagina: 'producao', titulo: 'Ordens de produção',
    resumo: 'Controle do que está sendo fabricado. Ao finalizar uma ordem, a matéria-prima sai do estoque de produção e o tapete pronto entra no estoque comercial.',
    passos: [
      { alvo: 'producao-nova', texto: 'Clique em "Nova ordem", escolha o tapete e a quantidade. As matérias-primas vêm da ficha técnica.', acao: 'producao_criar' },
      { texto: 'Cada ordem mostra a foto do tapete para a equipe saber qual modelo produzir.' },
      { texto: 'Ordens com a etiqueta "Automática" foram abertas pelo sistema quando o estoque chegou ao mínimo.' },
      { texto: 'Quando o tapete ficar pronto, clique em "Finalizar".', acao: 'producao_finalizar' },
      { texto: '"Cancelar ordem" só funciona em ordens ainda abertas.', acao: 'producao_cancelar' }
    ],
    exemplos: ['O estoque do "Tapete Floral" caiu ao mínimo: surge uma ordem automática. Quando a produção terminar, finalize para o saldo voltar.'],
    duvidas: [{ p: 'Por que não abriu ordem automática?', r: 'Ou o produto está sem ficha técnica, ou já existe uma ordem aberta para ele.' }]
  },
  entregas: {
    rota: '/entregas', pagina: 'entregas', titulo: 'Entregas',
    resumo: 'Agendamento e acompanhamento das entregas. Cada venda finalizada pode ter uma entrega.',
    passos: [
      { alvo: 'entregas-nova', texto: 'Clique em "Nova entrega", escolha a venda, a data, o horário, o entregador e o frete, e confirme em "Agendar entrega".', acao: 'entregas_criar' },
      { texto: 'Se deixar o endereço em branco, vale o do cliente.' },
      { texto: 'Atualize o andamento: Agendada → Em rota → Entregue, ou "Não entregue" para reagendar.', acao: 'entregas_atualizar_status' },
      { texto: 'O entregador vê apenas as entregas dele.' }
    ],
    exemplos: [], duvidas: [{ p: 'Cancelei a venda. E a entrega?', r: 'A entrega pendente é cancelada junto. Se já estiver em rota, o cancelamento da venda é bloqueado.' }]
  },
  contasReceber: {
    rota: '/contas-receber', pagina: 'contas_receber', titulo: 'Contas a receber',
    resumo: 'Parcelas das vendas feitas no crediário da loja: o que está em aberto, o que venceu e o que já foi pago.',
    passos: [
      { alvo: 'contas-resumo', texto: 'No alto, o total em aberto, as parcelas vencidas e as que vencem em até 3 dias. Clique em "Vencidas" para ver só elas.' },
      { alvo: 'contas-abas', texto: 'Use as abas (Em aberto, Vencidas, Pagas, Canceladas, Todas) e filtre por cliente ou pelo período de vencimento.' },
      { alvo: 'contas-receber', texto: '"Receber" registra o pagamento: o valor (pode ser só uma parte), a forma (PIX, dinheiro, cartão...) e a data. Quando falta zero, a parcela fica paga.', acao: 'contas_receber_receber' },
      { texto: '"Recebimentos" mostra o que já foi pago na parcela. Lançou errado? Use "Estornar" e escreva o motivo: o valor volta a ficar em aberto e nada é apagado.', acao: 'contas_receber_estornar' },
      { texto: '"Lembrar pelo WhatsApp" abre a conversa com o cliente e um texto pronto (edite o texto em Configurações → Mensagens → Lembrete de parcela).' },
      { texto: '"Exportar Excel" gera a planilha com os filtros escolhidos e os totais.' }
    ],
    exemplos: ['Parcela de R$ 300,00 e a cliente pagou R$ 100,00 em dinheiro: em "Receber", troque o valor para 100 e escolha Dinheiro. A parcela continua em aberto com R$ 200,00.'],
    duvidas: [
      { p: 'Tem juros ou multa por atraso?', r: 'Não, por enquanto. A tela mostra os dias de atraso, mas o valor da parcela não muda.' },
      { p: 'Onde vejo quanto um cliente deve?', r: 'Em Clientes → Histórico do cliente: aparecem o total em aberto, o vencido, o limite e o disponível. Também dá para filtrar esta tela pelo cliente.' },
      { p: 'Como defino o limite de crédito?', r: 'No cadastro do cliente, campo "Limite do crediário". Vazio = sem limite.' }
    ]
  },
  envios: {
    rota: '/envios', pagina: 'envios', titulo: 'Envios (rastreio)',
    resumo: 'Tapetes enviados pelos Correios ou por outra transportadora. O sistema não consulta os Correios sozinho: a loja registra o código, a postagem e cada movimentação.',
    passos: [
      { alvo: 'envios-novo', texto: 'Clique em "Novo envio" (ou em "Enviar" na linha da venda, em Vendas), escolha a venda e, se já tiver, o código de rastreio e a data de postagem.', acao: 'envios_criar' },
      { alvo: 'envios-abas', texto: '"Em andamento" mostra primeiro o que está parado há mais tempo. "Concluídos" guarda os entregues, devolvidos e cancelados.' },
      { texto: 'Em "Detalhes", use "Abrir nos Correios": a página oficial abre com o código preenchido. Confira as movimentações por lá.' },
      { texto: 'Ainda em "Detalhes", registre cada movimentação nova: a situação (Em trânsito, Saiu para entrega, Entregue...), a data e hora e o local.', acao: 'envios_atualizar' },
      { texto: '"Copiar link de rastreio" ou "Enviar link pelo WhatsApp" manda ao cliente uma página só dele, que mostra o primeiro nome, a cidade e as movimentações.' }
    ],
    exemplos: ['Postou hoje o pedido 15 com o código AA123456785BR: em Vendas, clique em "Enviar" na venda 15, digite o código e a data de hoje. O envio já fica como "Postado". Depois copie o link e mande para a cliente.'],
    duvidas: [
      { p: 'Por que o sistema não atualiza sozinho?', r: 'A página dos Correios tem uma verificação contra robôs, e a consulta automática exige contrato com os Correios. Por isso, nesta fase, as movimentações são registradas à mão.' },
      { p: 'O código foi recusado.', r: 'O código dos Correios tem 13 caracteres (2 letras, 9 números e 2 letras, como AA123456785BR) e o 11º caractere é um dígito de conferência. Um número trocado é detectado na hora.' },
      { p: 'O cliente vê meus dados?', r: 'Não. A página do cliente mostra só o primeiro nome, a cidade, o número do pedido e as movimentações. Telefone, endereço, valores e observações ficam só no sistema.' },
      { p: 'Mandei o link para a pessoa errada.', r: 'Use "Gerar link novo": o link antigo deixa de abrir. O link também deixa de abrir 30 dias depois da entrega e quando o envio é cancelado.' },
      { p: 'Cancelei a venda. E o envio?', r: 'Envio ainda não postado é cancelado junto. Se já estiver a caminho, o cancelamento da venda é bloqueado até você cancelar ou concluir o envio.' }
    ]
  },
  despesas: {
    rota: '/despesas', pagina: 'despesas', titulo: 'Despesas',
    resumo: 'Salários, fretes, manutenção e outros gastos. Entram nas linhas de despesa dos relatórios.',
    passos: [
      { texto: 'A lista mostra as despesas lançadas, da mais recente para a mais antiga, com tipo, descrição e valor.' },
      { alvo: 'despesas-nova', texto: 'Clique em "Nova despesa", escolha o tipo, a data e o valor.', acao: 'despesas_criar' },
      { texto: 'Errou? "Editar despesa" corrige os dados.', acao: 'despesas_editar' },
      { texto: '"Excluir despesa" pede o motivo: ela some das listas e dos relatórios, mas fica registrada com quem excluiu.', acao: 'despesas_excluir' }
    ],
    exemplos: ['Lançou R$ 1.200 em vez de R$ 120: use "Editar despesa" e corrija o valor; o relatório se ajusta sozinho.'],
    duvidas: []
  },
  relatorios: {
    rota: '/relatorios', pagina: 'relatorios', titulo: 'Relatórios',
    resumo: 'Como a loja está indo, em gráficos e em frases simples, para o período que você escolher.',
    passos: [
      { alvo: 'relatorios-periodo', texto: 'Escolha o período pelos atalhos (Hoje, 7 dias, Este mês...) ou pelas datas.' },
      { alvo: 'relatorios-abas', texto: 'A aba "Resumo" compara o período com o anterior: setas verdes melhoram, vermelhas pioram.' },
      { texto: '"Produtos que mais dão dinheiro" separa os Campeões, os Intermediários e a Cauda.' },
      { texto: '"Quanto sobra em cada tapete" mostra o lucro de cada produto; Boa = 30% ou mais, Atenção = 15 a 30%, Baixa = abaixo, Prejuízo = negativa.' },
      { alvo: 'relatorios-imprimir', texto: '"Exportar Excel" baixa a planilha; "Imprimir / salvar em PDF" abre a impressão com o cabeçalho da loja (escolha "Salvar como PDF").' }
    ],
    exemplos: [], duvidas: [{ p: 'O que é o período anterior?', r: 'O mesmo número de dias logo antes do período escolhido. Se você olha 10 dias, compara com os 10 anteriores.' }]
  },
  configuracoes: {
    rota: '/configuracoes', pagina: 'configuracoes', titulo: 'Configurações',
    resumo: 'Sua senha, o tema visual e, para quem tem permissão, usuários, permissões, dados da loja e mensagens automáticas.',
    passos: [
      { alvo: 'minha-senha', texto: 'Em "Minha senha" você troca a sua senha. Os outros aparelhos conectados saem da conta.' },
      { alvo: 'dois-fatores', texto: 'Em "Verificação em duas etapas", ligue a proteção extra: além da senha, o login pede o código de 6 números do app autenticador do celular (Google Authenticator ou Microsoft Authenticator). Leia o QR code, digite o código e guarde os 10 códigos de recuperação. Recomendado para o Dono e o Administrador.' },
      { alvo: 'tema', texto: 'Escolha o tema que for mais confortável; ele fica salvo na sua conta.' },
      { alvo: 'config-abas', texto: 'Na aba "Mensagens", edite os textos enviados aos clientes. Use os botões de campos e confira a prévia antes de salvar. Para ver como fica no celular, use "Enviar teste para o meu número": o WhatsApp abre com a prévia pronta.', acao: 'mensagens_gerenciar' },
      { texto: 'Em "Alerta de produção por WhatsApp", informe o número da dona e ligue o aviso: quando o sistema abrir uma ordem automática, ela recebe a lista dos tapetes e as fotos.', acao: 'configuracoes_editar' },
      { texto: 'Em "Permissões", o Dono define o que cada cargo pode ver e fazer.', acao: 'configuracoes_editar' }
    ],
    exemplos: [], duvidas: [{ p: 'Como rever os tutoriais?', r: 'Em Configurações → Geral, use o botão "Rever os tutoriais das telas".' },
      { p: 'Perdi o celular com o app autenticador. E agora?', r: 'Na tela de entrada, digite um dos códigos de recuperação no lugar do código do app (cada um serve uma vez). Sem os códigos, peça ao Dono ou Administrador: em Configurações → Usuários, o botão "Desligar 2 etapas" libera a sua conta para entrar só com a senha; depois ligue de novo com o celular novo.' },
      { p: 'Troquei de celular.', r: 'Antes de apagar o app do celular antigo, desligue a verificação em duas etapas (pede senha e código) e ligue de novo no celular novo. Se já trocou, use um código de recuperação para entrar.' },
      { p: 'O código não é aceito.', r: 'O código muda a cada 30 segundos e cada um vale uma vez só. Confira se a hora do celular está automática. Depois de 5 códigos errados o login fica bloqueado por 15 minutos e o Dono recebe um aviso.' }]
  }
};

// Dicas curtas ao lado de campos difíceis.
export const DICAS = {
  estoqueMinimo: 'Quando o saldo chegar a este número (ou menos), o produto aparece como "Baixo" e, se tiver ficha técnica, o sistema abre uma ordem de produção.',
  fichaTecnica: 'É a receita do tapete: quanto de cada matéria-prima entra em 1 unidade. Com ela, a ordem de produção já vem preenchida.'
};

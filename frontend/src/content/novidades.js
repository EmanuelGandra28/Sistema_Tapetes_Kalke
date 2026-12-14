// Novidades de cada atualização, da mais nova para a mais antiga. Ao publicar uma atualização, acrescente uma versão NO TOPO desta lista
// (e atualize o privado/NOVIDADES_DO_SISTEMA.md, que fica só no computador): no primeiro login depois dela, cada pessoa vê o que mudou. `id` forma a marca "novidades:<id>" na conta do usuário.
// Um item com `pagina` ou `acao` só aparece para quem tem essa permissão (ninguém vê novidade de uma tela que não pode abrir).
export const NOVIDADES = [
  {
    id: '2026.12.14', data: '2026-12-14', titulo: 'Login em qualquer tela e volta sozinha quando o servidor acorda',
    itens: [
      { titulo: 'Volta sozinha para o login', texto: 'Cada entrada vale 1 hora. Quando ela vence, a tela vai sozinha para o login com o aviso "Sua sessão expirou", mesmo parada e com o servidor dormindo. Não precisa mais apertar F5.' },
      { titulo: 'Aviso de servidor acordando', texto: 'Se o sistema ficou um tempo sem uso, a faixa amarela "Sem resposta do servidor" aparece no topo enquanto ele acorda (até 1 minuto). A tela tenta de novo a cada 10 segundos e se atualiza sozinha quando ele volta.' },
      { titulo: 'Login em monitor grande', texto: 'A tela de login agora ocupa a tela inteira em qualquer monitor, sem a faixa de outra cor do lado.' }
    ]
  },
  {
    id: '2026.12.07', data: '2026-12-07', titulo: 'Mais segurança: verificação em duas etapas e avisos de acesso',
    itens: [
      { titulo: 'Verificação em duas etapas', texto: 'Em Configurações, ligue a "Verificação em duas etapas": além da senha, o login pede o código de 6 números do app autenticador do celular (Google Authenticator ou Microsoft Authenticator). Guarde os códigos de recuperação para o caso de perder o celular. Recomendado para o Dono e o Administrador.', rota: '/configuracoes' },
      { titulo: 'Avisos de segurança', texto: 'O sininho no alto da tela e um quadro no Dashboard avisam de senha errada repetida, código errado, entrada de aparelho ou rede novos e mudanças de senha. Confira e clique em "Fui eu / ok".', acao: 'configuracoes_editar', rota: '/dashboard' },
      { titulo: 'Recebimento sem lançamento em dobro', texto: 'Clicar duas vezes em "Receber" ou reenviar depois de uma queda de internet não lança mais o mesmo valor duas vezes na parcela.', pagina: 'contas_receber', rota: '/contas-receber' },
      { titulo: 'Fotos do site com marca d’água', texto: 'As fotos dos tapetes no site da loja passam a sair com a marca "Tapetes Kalke" discreta no canto, e o rodapé do site avisa que designs e fotos são protegidos. As fotos guardadas no sistema continuam originais.', acao: 'produtos_editar', rota: '/produtos' },
      { titulo: 'Aviso de uso exagerado', texto: 'Se alguém fizer exportações para o Excel ou consultas demais em 1 minuto (como um robô copiando os dados da loja), o sistema pede para aguardar e avisa o Dono e o Administrador no sininho.', acao: 'configuracoes_editar', rota: '/dashboard' }
    ]
  },
  {
    id: '2026.12.05', data: '2026-12-05', titulo: 'Sob medida, crediário, rastreio de envios, gerar compra e mais',
    itens: [
      { titulo: 'Tapete sob medida com preço por m²', texto: 'Cadastre o "Preço por m²" no produto. Na venda, marque "Sob medida", informe largura e comprimento e o sistema calcula o preço. O tapete não sai do estoque: vira uma ordem de produção de encomenda ligada à venda.', acao: 'vendas_criar', rota: '/vendas' },
      { titulo: 'Venda no crediário da loja', texto: 'Escolha "Crediário da loja" no pagamento, o número de parcelas e o 1º vencimento. As parcelas são mensais, sem juros, e o centavo que sobra vai na primeira.', acao: 'vendas_criar', rota: '/vendas' },
      { titulo: 'Contas a receber', texto: 'Nova tela com as parcelas em aberto, vencidas e pagas. Registre o recebimento (inteiro ou parcial), estorne com motivo, exporte para o Excel e lembre o cliente pelo WhatsApp. O Dashboard avisa das vencidas e das que vencem em 3 dias.', pagina: 'contas_receber', rota: '/contas-receber' },
      { titulo: 'Limite de crédito do cliente', texto: 'No cadastro do cliente, o campo "Limite do crediário" impede vender acima do limite (só quem tem permissão pode confirmar). O histórico do cliente mostra quanto ele tem em aberto.', acao: 'clientes_editar', rota: '/clientes' },
      { titulo: 'Envios pelos Correios com rastreio', texto: 'Na tela Envios (ou em "Enviar", na venda), cadastre o código de rastreio e a postagem, registre as movimentações e mande ao cliente o link da página de rastreio dele. "Abrir nos Correios" mostra a página oficial com o código preenchido.', pagina: 'envios', rota: '/envios' },
      { titulo: 'Gerar compra pela Sugestão de compra', texto: 'Em Estoque → Sugestão de compra, marque os itens, ajuste a quantidade e o custo se precisar e clique em "Gerar compra". O sistema cria uma compra para cada fornecedor e já dá entrada no estoque de produção. Produto sem fornecedor pede a escolha de um.', acao: 'compras_criar', rota: '/produtos' },
      { titulo: 'Compras com número', texto: 'Cada compra agora tem um número (nº 1, nº 2...), mostrado na lista de Compras e depois de gerar uma compra pela sugestão.', pagina: 'compras', rota: '/compras' },
      { titulo: 'Ajuda que aponta para a tela', texto: 'No passeio da primeira visita, cada passo destaca o botão ou campo de verdade e mostra um balão ao lado dele, com Próximo, Voltar e Pular. A tecla Esc fecha.' },
      { titulo: 'Testar mensagem no seu WhatsApp', texto: 'Em Configurações → Mensagens, ao editar um texto, o botão "Enviar teste para o meu número" abre o WhatsApp com a prévia pronta (com dados de exemplo). O número fica guardado só no seu navegador.', acao: 'mensagens_gerenciar', rota: '/configuracoes' },
      { titulo: 'Saber se o tapete vai aparecer no site', texto: 'Ao editar um produto, a seção "Site (portfólio)" mostra um quadro: verde quando o tapete vai aparecer no site (com avisos se faltar preço, linha ou foto) e amarelo quando não vai, explicando o motivo.', acao: 'produtos_editar', rota: '/produtos' },
      { titulo: 'Ícone do aplicativo com a logomarca', texto: 'O ícone do sistema instalado no celular e no computador agora é igual à logomarca da loja. Se o ícone antigo continuar aparecendo, remova o atalho e instale de novo.' }
    ]
  },
  {
    id: '2026.11.21', data: '2026-11-21', titulo: 'Relatórios, fotos, mensagens e reativação de clientes',
    itens: [
      { titulo: 'Relatórios com gráficos e frases simples', texto: 'A aba Resumo mostra quanto você vendeu e quanto sobrou, comparando com o período anterior, com gráficos de vendas por dia, forma de pagamento e produtos mais vendidos. Há atalhos de período (hoje, 7 dias, este mês...).', pagina: 'relatorios', rota: '/relatorios' },
      { titulo: 'Curva ABC e margem mais fáceis de entender', texto: '"Produtos que mais dão dinheiro" separa Campeões, Intermediários e Cauda. "Quanto sobra em cada tapete" mostra o lucro de cada produto com cores: Boa, Atenção, Baixa e Prejuízo.', pagina: 'relatorios', rota: '/relatorios' },
      { titulo: 'Excel melhor e impressão em PDF', texto: 'As planilhas saem com a marca da loja, período, filtros e totais. O botão "Imprimir / salvar em PDF" gera um relatório com cabeçalho da loja.', pagina: 'relatorios', rota: '/relatorios' },
      { titulo: 'Fotos nos produtos', texto: 'Em Estoque, o botão "Fotos" anexa até 8 imagens por produto. A foto principal aparece na lista de produtos e nas ordens de produção, para saber qual modelo produzir.', pagina: 'produtos', rota: '/produtos' },
      { titulo: 'Reativação de clientes pelo WhatsApp', texto: 'Monte campanhas para quem está há 2 meses ou mais sem comprar. Você aprova antes de qualquer envio, cada cliente recebe até 3 mensagens e quem responde ou pede para sair para de receber. Veja os resultados e quantos voltaram a comprar.', pagina: 'reativacao', rota: '/reativacao' },
      { titulo: 'Autorização de WhatsApp do cliente', texto: 'Na tela de Clientes, registre que o cliente autorizou receber mensagens. Sem essa autorização, ele nunca recebe campanhas.', acao: 'clientes_consentimento', rota: '/clientes' },
      { titulo: 'Botão de WhatsApp do cliente melhorado', texto: 'Agora o link já vai com o código do Brasil e uma mensagem pronta com o nome do cliente. O botão aparece com 2 meses ou mais sem comprar.', pagina: 'clientes', rota: '/clientes' },
      { titulo: 'Aba Mensagens nas Configurações', texto: 'Edite os textos que o sistema envia aos clientes, com campos automáticos, prévia, histórico e a opção de restaurar o texto padrão.', acao: 'mensagens_gerenciar', rota: '/configuracoes' },
      { titulo: 'Alerta de produção para a dona', texto: 'Quando o estoque de um tapete chega ao mínimo e o sistema abre uma ordem automática, a dona recebe no WhatsApp a lista dos tapetes e até 3 fotos. Ative em Configurações.', acao: 'configuracoes_editar', rota: '/configuracoes' },
      { titulo: 'Editar e excluir despesas', texto: 'Errou um valor? Agora dá para corrigir uma despesa ou excluí-la (com o motivo registrado).', acao: 'despesas_editar', rota: '/despesas' },
      { titulo: 'Ajuda em todas as telas', texto: 'O botão "Ajuda" explica cada tela passo a passo. Na primeira vez que você abre uma tela, um passeio rápido aparece sozinho. Para ver de novo: Configurações → Rever os tutoriais.' },
      { titulo: 'Listas em páginas', texto: 'Vendas, compras, ordens de produção, despesas, clientes e produtos agora aparecem em páginas, para o sistema continuar rápido com o tempo.' }
    ]
  }
];

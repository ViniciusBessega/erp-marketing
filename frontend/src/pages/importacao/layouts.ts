import type { TipoImportacao } from '../../types/importacao'

export interface ColunaLayout {
  nome: string
  obrigatoria: boolean
  explicacao: string
}

export interface LayoutImportacao {
  descricao: string
  colunas: ColunaLayout[]
  /** Avisos importantes mostrados em destaque */
  avisos: string[]
  /** Tela onde o usuário confere o que foi importado */
  destino: { caminho: string; rotulo: string }
}

/** Ordem recomendada: cada tipo usa o que os anteriores cadastraram. */
export const ORDEM_IMPORTACAO: TipoImportacao[] = ['CATEGORIAS', 'PRODUTOS', 'CLIENTES', 'ESTOQUE', 'VENDAS']

/** Texto de ajuda de cada tipo de arquivo, mostrado na tela de nova importação (RF35). */
export const LAYOUTS: Record<TipoImportacao, LayoutImportacao> = {
  CATEGORIAS: {
    descricao: 'Cria as categorias. Cada linha é uma categoria; subcategorias são opcionais.',
    colunas: [
      {
        nome: 'caminho',
        obrigatoria: true,
        explicacao:
          'Nome da categoria. Ex.: Vestidos. Subcategorias são opcionais: escreva os níveis separados por ">", até 3. Ex.: Vestuário > Feminino > Vestidos. Os níveis que faltam são criados.',
      },
    ],
    avisos: [],
    destino: { caminho: '/categorias', rotulo: 'Ver categorias' },
  },
  PRODUTOS: {
    descricao: 'Cadastra produtos. As categorias precisam existir antes.',
    colunas: [
      { nome: 'nome', obrigatoria: true, explicacao: 'Nome do produto.' },
      { nome: 'categoria', obrigatoria: true, explicacao: 'Nome da categoria. Ex.: Vestidos. Se for subcategoria, o caminho completo: Vestuário > Feminino > Vestidos.' },
      { nome: 'descricao', obrigatoria: false, explicacao: 'Descrição livre.' },
      { nome: 'preco', obrigatoria: true, explicacao: 'Preço de venda. Ex.: 149,90.' },
      { nome: 'preco_promocional', obrigatoria: false, explicacao: 'Preço na promoção, menor que o preço. Se preencher, preencha também o início e o fim.' },
      { nome: 'promocao_inicio', obrigatoria: false, explicacao: 'Primeiro dia da promoção (dd/mm/aaaa).' },
      { nome: 'promocao_fim', obrigatoria: false, explicacao: 'Último dia da promoção (dd/mm/aaaa).' },
    ],
    avisos: [],
    destino: { caminho: '/produtos', rotulo: 'Ver produtos' },
  },
  CLIENTES: {
    descricao: 'Cadastra clientes pessoa física ou empresa.',
    colunas: [
      { nome: 'tipo_pessoa', obrigatoria: false, explicacao: 'FISICA ou JURIDICA (empresa). Vazio = pessoa física.' },
      { nome: 'nome', obrigatoria: true, explicacao: 'Nome da pessoa ou razão social da empresa.' },
      { nome: 'cpf', obrigatoria: false, explicacao: 'Só para pessoa física. Pode ter pontos e traço.' },
      { nome: 'cnpj', obrigatoria: false, explicacao: 'Obrigatório para empresa.' },
      { nome: 'inscricao_estadual', obrigatoria: false, explicacao: 'Só para empresa.' },
      { nome: 'nome_fantasia', obrigatoria: false, explicacao: 'Só para empresa.' },
      { nome: 'email', obrigatoria: false, explicacao: 'E-mail.' },
      { nome: 'telefone', obrigatoria: false, explicacao: 'Telefone.' },
      { nome: 'data_nascimento', obrigatoria: false, explicacao: 'Só para pessoa física (dd/mm/aaaa).' },
      { nome: 'genero', obrigatoria: false, explicacao: 'Só para pessoa física: FEMININO, MASCULINO, OUTRO ou NAO_INFORMADO.' },
      { nome: 'cidade', obrigatoria: false, explicacao: 'Cidade.' },
      { nome: 'uf', obrigatoria: false, explicacao: 'Sigla do estado, ex.: RS.' },
      { nome: 'pais', obrigatoria: false, explicacao: 'País.' },
      {
        nome: 'consentimento_lgpd_em',
        obrigatoria: false,
        explicacao: 'Data em que a pessoa autorizou o uso dos dados para marketing (dd/mm/aaaa). Vazio = sem consentimento.',
      },
    ],
    avisos: ['Só preencha o consentimento LGPD se o cliente realmente autorizou o uso dos dados.'],
    destino: { caminho: '/clientes', rotulo: 'Ver clientes' },
  },
  ESTOQUE: {
    descricao: 'Lança o saldo inicial de cada produto em cada loja. Lojas e produtos precisam existir antes.',
    colunas: [
      { nome: 'loja', obrigatoria: true, explicacao: 'Nome da loja, igual ao cadastrado.' },
      { nome: 'produto', obrigatoria: true, explicacao: 'Nome do produto, igual ao cadastrado.' },
      { nome: 'quantidade', obrigatoria: true, explicacao: 'Saldo atual da loja (número inteiro).' },
      { nome: 'estoque_minimo', obrigatoria: false, explicacao: 'Abaixo dele o sistema avisa (número inteiro).' },
    ],
    avisos: ['Produto que já tem saldo na loja não é aceito: para corrigir um saldo, use o ajuste na tela de estoque.'],
    destino: { caminho: '/estoque', rotulo: 'Ver estoque' },
  },
  VENDAS: {
    descricao:
      'Importa vendas antigas para as análises. Cada linha é um item; as linhas seguidas com o mesmo código formam uma venda e repetem os dados dela.',
    colunas: [
      { nome: 'codigo_venda', obrigatoria: true, explicacao: 'Código da venda no sistema antigo. Deixe as linhas da mesma venda juntas.' },
      { nome: 'data_hora', obrigatoria: true, explicacao: 'Data e hora da venda (dd/mm/aaaa hh:mm).' },
      { nome: 'loja', obrigatoria: true, explicacao: 'Nome da loja, igual ao cadastrado.' },
      { nome: 'canal', obrigatoria: true, explicacao: 'BALCAO ou ONLINE, conforme o tipo da loja.' },
      { nome: 'plataforma', obrigatoria: false, explicacao: 'Só em venda online: nome da plataforma cadastrada na loja.' },
      { nome: 'forma_pagamento', obrigatoria: true, explicacao: 'DINHEIRO, PIX, DEBITO, CREDITO, BOLETO ou OUTRO.' },
      { nome: 'cliente_documento', obrigatoria: false, explicacao: 'CPF ou CNPJ de um cliente já cadastrado. Vazio = venda anônima.' },
      { nome: 'produto', obrigatoria: true, explicacao: 'Nome do produto, igual ao cadastrado.' },
      { nome: 'quantidade', obrigatoria: true, explicacao: 'Quantidade vendida (número inteiro).' },
      { nome: 'preco_unitario', obrigatoria: true, explicacao: 'Preço praticado por unidade. Ex.: 149,90.' },
      { nome: 'desconto', obrigatoria: false, explicacao: 'Desconto em R$ sobre a linha inteira.' },
    ],
    avisos: [
      'As vendas importadas são histórico: não mexem no saldo do estoque (o saldo atual vem da importação de estoque).',
      'Uma venda com um código já importado é recusada, para não contar a mesma venda duas vezes.',
    ],
    destino: { caminho: '/vendas', rotulo: 'Ver vendas' },
  },
}

// Espelho dos DTOs do back-end (pacote importacao.dto)

export type TipoImportacao = 'CATEGORIAS' | 'PRODUTOS' | 'CLIENTES' | 'ESTOQUE' | 'VENDAS'
export type StatusImportacao = 'VALIDADA' | 'CONFIRMADA' | 'DESCARTADA'

/** Erro de uma linha do arquivo. campo nulo = erro da linha inteira. */
export interface ErroLinha {
  linha: number
  campo: string | null
  mensagem: string
}

export interface ImportacaoResumo {
  id: number
  tipo: TipoImportacao
  arquivoNome: string
  status: StatusImportacao
  totalLinhas: number
  linhasComErro: number
  criadaEm: string
  usuarioNome: string
  /** Preenchida quando a importação foi confirmada e depois desfeita */
  desfeitaEm: string | null
}

/** "extends": tem todos os campos do resumo e mais a lista de erros */
export interface ImportacaoDetalhe extends ImportacaoResumo {
  /** Confirmada e com a origem dos dados registrada: o descarte desfaz o que ela gravou */
  podeDesfazer: boolean
  erros: ErroLinha[]
}

/** O que o descarte de uma importação confirmada faz com os dados, por tipo (texto da confirmação). */
export const EFEITO_DESFAZER: Record<TipoImportacao, string> = {
  CATEGORIAS: 'As categorias criadas por ela serão excluídas (as que já existiam antes continuam).',
  PRODUTOS: 'Os produtos criados por ela serão excluídos, junto com as imagens.',
  CLIENTES: 'Os clientes criados por ela serão excluídos, junto com o histórico de consentimento LGPD.',
  ESTOQUE: 'O saldo que ela lançou sai do estoque e as entradas dela somem do histórico. O estoque mínimo não muda.',
  VENDAS: 'As vendas criadas por ela serão excluídas (elas não mexeram no estoque, então o saldo não muda).',
}

export const ROTULO_TIPO_IMPORTACAO: Record<TipoImportacao, string> = {
  CATEGORIAS: 'Categorias',
  PRODUTOS: 'Produtos',
  CLIENTES: 'Clientes',
  ESTOQUE: 'Saldos de estoque',
  VENDAS: 'Vendas',
}

export const ROTULO_STATUS_IMPORTACAO: Record<StatusImportacao, string> = {
  VALIDADA: 'Aguardando confirmação',
  CONFIRMADA: 'Confirmada',
  DESCARTADA: 'Descartada',
}

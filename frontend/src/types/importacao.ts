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
}

/** "extends": tem todos os campos do resumo e mais a lista de erros */
export interface ImportacaoDetalhe extends ImportacaoResumo {
  erros: ErroLinha[]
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

// Espelho dos DTOs do pacote estoque do back-end

export type SituacaoEstoque = 'SEM_SALDO' | 'ABAIXO_MINIMO' | 'COM_SALDO'

export const SITUACOES_ESTOQUE: { valor: SituacaoEstoque; rotulo: string }[] = [
  { valor: 'COM_SALDO', rotulo: 'Com saldo' },
  { valor: 'SEM_SALDO', rotulo: 'Sem saldo' },
  { valor: 'ABAIXO_MINIMO', rotulo: 'Abaixo do mínimo' },
]

export type TipoMovimentacao = 'ENTRADA' | 'SAIDA_VENDA' | 'AJUSTE' | 'DEVOLUCAO_CANCELAMENTO'

export const ROTULO_MOVIMENTACAO: Record<TipoMovimentacao, string> = {
  ENTRADA: 'Entrada',
  SAIDA_VENDA: 'Saída por venda',
  AJUSTE: 'Ajuste',
  DEVOLUCAO_CANCELAMENTO: 'Devolução (cancelamento)',
}

export interface Saldo {
  produtoId: number
  produtoNome: string
  categoriaCaminho: string
  produtoAtivo: boolean
  lojaId: number
  lojaNome: string
  quantidade: number
  estoqueMinimo: number
  abaixoMinimo: boolean
}

export interface Movimentacao {
  id: number
  tipo: TipoMovimentacao
  quantidade: number
  dataHora: string
  usuarioNome: string
  vendaId: number | null
  observacao: string | null
}

export interface ProdutoParado {
  produtoId: number
  produtoNome: string
  lojaId: number
  lojaNome: string
  saldo: number
  ultimaVenda: string | null
  diasParado: number
}

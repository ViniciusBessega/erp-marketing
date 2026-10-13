import type { QueryClient } from '@tanstack/react-query'

/**
 * Venda e cancelamento mudam o saldo: marca como desatualizadas todas as consultas que mostram estoque,
 * para que o TanStack Query as busque de novo quando a tela for aberta.
 */
export function invalidarVendasEEstoque(queryClient: QueryClient) {
  for (const chave of ['vendas', 'venda', 'produtos', 'produto', 'estoque', 'movimentacoes', 'alertas-estoque', 'produtos-parados']) {
    queryClient.invalidateQueries({ queryKey: [chave] })
  }
}

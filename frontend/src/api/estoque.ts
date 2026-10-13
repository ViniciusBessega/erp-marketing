import type { Movimentacao, ProdutoParado, Saldo, SituacaoEstoque } from '../types/estoque'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

export interface FiltroSaldos {
  lojaId: number
  nome?: string
  categoriaId?: number
  situacao?: SituacaoEstoque
  page: number
  size: number
}

export async function listarSaldos(filtro: FiltroSaldos) {
  const { data } = await api.get<Pagina<Saldo>>('/estoque', { params: { ...filtro, sort: 'produto.nome' } })
  return data
}

export async function listarMovimentacoes(lojaId: number, produtoId: number, page: number, size: number) {
  const { data } = await api.get<Pagina<Movimentacao>>(
    `/estoque/lojas/${lojaId}/produtos/${produtoId}/movimentacoes`,
    { params: { page, size } },
  )
  return data
}

export async function registrarEntrada(produtoId: number, lojaId: number, quantidade: number, observacao: string) {
  const { data } = await api.post<Saldo>('/estoque/entradas', { produtoId, lojaId, quantidade, observacao })
  return data
}

export async function registrarAjuste(produtoId: number, lojaId: number, saldoContado: number, motivo: string) {
  const { data } = await api.post<Saldo>('/estoque/ajustes', { produtoId, lojaId, saldoContado, motivo })
  return data
}

export async function definirEstoqueMinimo(produtoId: number, lojaId: number, estoqueMinimo: number) {
  const { data } = await api.put<Saldo>(`/estoque/lojas/${lojaId}/produtos/${produtoId}/minimo`, { estoqueMinimo })
  return data
}

export async function buscarAlertasEstoque() {
  const { data } = await api.get<{ abaixoDoMinimo: number }>('/estoque/alertas')
  return data
}

export async function listarProdutosParados(lojaId?: number) {
  const { data } = await api.get<ProdutoParado[]>('/estoque/produtos-parados', { params: { lojaId } })
  return data
}

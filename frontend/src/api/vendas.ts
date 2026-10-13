import type { Pagina } from '../types/pagina'
import type { CanalVenda, FormaPagamento, StatusVenda, VendaDetalhe, VendaEntrada, VendaResumo } from '../types/venda'
import { api } from './cliente'

export interface FiltroVendas {
  /** AAAA-MM-DD */
  dataInicio?: string
  dataFim?: string
  lojaId?: number
  canal?: CanalVenda
  formaPagamento?: FormaPagamento
  clienteId?: number
  produtoId?: number
  status?: StatusVenda
  page: number
  size: number
}

/** Sem "sort": o back ordena da mais recente para a mais antiga. */
export async function listarVendas(filtro: FiltroVendas) {
  const { data } = await api.get<Pagina<VendaResumo>>('/vendas', { params: filtro })
  return data
}

export async function buscarVenda(id: number) {
  const { data } = await api.get<VendaDetalhe>(`/vendas/${id}`)
  return data
}

export async function registrarVenda(venda: VendaEntrada) {
  const { data } = await api.post<VendaDetalhe>('/vendas', venda)
  return data
}

export async function cancelarVenda(id: number) {
  const { data } = await api.post<VendaDetalhe>(`/vendas/${id}/cancelar`)
  return data
}

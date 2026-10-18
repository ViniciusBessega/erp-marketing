import type {
  AnaliseClientes,
  AnaliseVendas,
  Dashboard,
  FiltroAnalise,
  ItemVendido,
  VendasProduto,
} from '../types/analise'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

/** Converte o filtro da tela nos parâmetros da URL; campos vazios ficam de fora (o back usa o padrão). */
function parametros(filtro: FiltroAnalise) {
  return {
    dataInicio: filtro.dataInicio?.format('YYYY-MM-DD'),
    dataFim: filtro.dataFim?.format('YYYY-MM-DD'),
    lojaId: filtro.lojaId || undefined,
    canal: filtro.canal || undefined,
  }
}

export async function buscarDashboard(filtro: FiltroAnalise) {
  const { data } = await api.get<Dashboard>('/analises/dashboard', { params: parametros(filtro) })
  return data
}

export async function buscarAnaliseVendas(filtro: FiltroAnalise) {
  const { data } = await api.get<AnaliseVendas>('/analises/vendas', { params: parametros(filtro) })
  return data
}

export async function buscarAnaliseClientes(filtro: FiltroAnalise) {
  const { data } = await api.get<AnaliseClientes>('/analises/clientes', { params: parametros(filtro) })
  return data
}

/** Totais do produto por loja e por mês. Também serve ao Operador (só as lojas dele). */
export async function buscarVendasProduto(produtoId: number, filtro: FiltroAnalise) {
  const { data } = await api.get<VendasProduto>(`/produtos/${produtoId}/vendas/resumo`, { params: parametros(filtro) })
  return data
}

/** Histórico do produto, item a item, da venda mais recente para a mais antiga (inclui as canceladas). */
export async function listarHistoricoProduto(produtoId: number, filtro: FiltroAnalise, page: number, size: number) {
  const { data } = await api.get<Pagina<ItemVendido>>(`/produtos/${produtoId}/vendas`, {
    params: { ...parametros(filtro), page, size },
  })
  return data
}

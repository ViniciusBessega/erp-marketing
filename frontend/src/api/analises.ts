import type { AnaliseClientes, AnaliseVendas, Dashboard, FiltroAnalise } from '../types/analise'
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

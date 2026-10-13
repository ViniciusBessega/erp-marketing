import type { Loja, LojaEntrada, LojaResumo, TipoLoja } from '../types/loja'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

export interface FiltroLojas {
  nome?: string
  tipo?: TipoLoja
  ativo?: boolean
  page: number
  size: number
}

export async function listarLojas(filtro: FiltroLojas) {
  const { data } = await api.get<Pagina<Loja>>('/lojas', { params: { ...filtro, sort: 'nome' } })
  return data
}

/** Lojas ativas que o usuário pode usar (Operador: só as vinculadas). */
export async function buscarLojasOpcoes() {
  const { data } = await api.get<LojaResumo[]>('/lojas/opcoes')
  return data
}

/** Loja completa, com as plataformas (o Operador só consegue buscar as lojas dele). */
export async function buscarLoja(id: number) {
  const { data } = await api.get<Loja>(`/lojas/${id}`)
  return data
}

export async function criarLoja(loja: LojaEntrada) {
  const { data } = await api.post<Loja>('/lojas', loja)
  return data
}

export async function editarLoja(id: number, loja: LojaEntrada) {
  const { data } = await api.put<Loja>(`/lojas/${id}`, loja)
  return data
}

export async function alterarSituacaoLoja(id: number, ativo: boolean) {
  const { data } = await api.patch<Loja>(`/lojas/${id}/${ativo ? 'ativar' : 'desativar'}`)
  return data
}

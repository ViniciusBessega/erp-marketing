import type { CategoriaNo } from '../types/catalogo'
import { api } from './cliente'

export async function buscarArvoreCategorias() {
  const { data } = await api.get<CategoriaNo[]>('/categorias/arvore')
  return data
}

export async function criarCategoria(nome: string, categoriaPaiId: number | null) {
  const { data } = await api.post<CategoriaNo>('/categorias', { nome, categoriaPaiId })
  return data
}

export async function renomearCategoria(id: number, nome: string) {
  const { data } = await api.put<CategoriaNo>(`/categorias/${id}`, { nome })
  return data
}

export async function alterarSituacaoCategoria(id: number, ativo: boolean) {
  const { data } = await api.patch<CategoriaNo>(`/categorias/${id}/${ativo ? 'ativar' : 'desativar'}`)
  return data
}

export async function excluirCategoria(id: number) {
  await api.delete(`/categorias/${id}`)
}

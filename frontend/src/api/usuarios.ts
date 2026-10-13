import type { Pagina } from '../types/pagina'
import type { Perfil, Usuario, UsuarioCriacao, UsuarioEdicao } from '../types/usuario'
import { api } from './cliente'

export interface FiltroUsuarios {
  nome?: string
  perfil?: Perfil
  ativo?: boolean
  page: number
  size: number
}

export async function listarUsuarios(filtro: FiltroUsuarios) {
  const { data } = await api.get<Pagina<Usuario>>('/usuarios', { params: { ...filtro, sort: 'nome' } })
  return data
}

export async function criarUsuario(usuario: UsuarioCriacao) {
  const { data } = await api.post<Usuario>('/usuarios', usuario)
  return data
}

export async function editarUsuario(id: number, usuario: UsuarioEdicao) {
  const { data } = await api.put<Usuario>(`/usuarios/${id}`, usuario)
  return data
}

export async function alterarSituacaoUsuario(id: number, ativo: boolean) {
  const { data } = await api.patch<Usuario>(`/usuarios/${id}/${ativo ? 'ativar' : 'desativar'}`)
  return data
}

export async function redefinirSenha(id: number, novaSenha: string) {
  await api.put(`/usuarios/${id}/senha`, { novaSenha })
}

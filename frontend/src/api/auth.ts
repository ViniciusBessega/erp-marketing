import type { LoginResposta, Usuario } from '../types/usuario'
import { api } from './cliente'

export async function login(login: string, senha: string) {
  const { data } = await api.post<LoginResposta>('/auth/login', { login, senha })
  return data
}

export async function buscarUsuarioLogado() {
  const { data } = await api.get<Usuario>('/auth/me')
  return data
}

export async function trocarMinhaSenha(senhaAtual: string, novaSenha: string) {
  await api.put('/auth/minha-senha', { senhaAtual, novaSenha })
}

import type { Usuario } from '../types/usuario'

// A sessão (token + usuário) fica no localStorage para sobreviver a um F5.
// Funções simples, sem React, porque o Axios também precisa ler o token.

const CHAVE = 'erp-marketing.sessao'

export interface Sessao {
  token: string
  usuario: Usuario
}

export function lerSessao(): Sessao | null {
  const texto = localStorage.getItem(CHAVE)
  return texto ? (JSON.parse(texto) as Sessao) : null
}

export function salvarSessao(sessao: Sessao) {
  localStorage.setItem(CHAVE, JSON.stringify(sessao))
}

export function limparSessao() {
  localStorage.removeItem(CHAVE)
}

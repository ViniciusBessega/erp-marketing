import axios from 'axios'
import { lerSessao, limparSessao } from '../auth/sessao'

// Instância única do Axios usada por todas as chamadas à API.
export const api = axios.create({ baseURL: '/api' })

// Antes de cada requisição: injeta o token JWT no cabeçalho Authorization.
api.interceptors.request.use((config) => {
  const sessao = lerSessao()
  if (sessao) {
    config.headers.Authorization = `Bearer ${sessao.token}`
  }
  return config
})

// Depois de cada resposta: se o back responder 401 (token expirado, usuário desativado),
// limpa a sessão e volta para o login. O próprio login é exceção, para mostrar "senha inválida".
api.interceptors.response.use(
  (resposta) => resposta,
  (erro) => {
    const ehLogin = erro.config?.url?.includes('/auth/login')
    if (erro.response?.status === 401 && !ehLogin) {
      limparSessao()
      window.location.href = '/login'
    }
    return Promise.reject(erro)
  },
)

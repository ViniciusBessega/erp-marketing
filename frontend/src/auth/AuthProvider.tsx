import { useEffect, useState, type ReactNode } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { buscarUsuarioLogado, login } from '../api/auth'
import type { Usuario } from '../types/usuario'
import { AuthContext } from './contexto'
import { lerSessao, limparSessao, salvarSessao } from './sessao'

/** Guarda quem está logado e oferece entrar() e sair() para toda a aplicação. */
export function AuthProvider({ children }: { children: ReactNode }) {
  // useState: o valor inicial vem do localStorage (sessão de antes do F5).
  // Quando chamamos setUsuario, o React redesenha quem usa este contexto.
  const [usuario, setUsuario] = useState<Usuario | null>(() => lerSessao()?.usuario ?? null)
  const queryClient = useQueryClient()

  // useEffect: roda depois que o componente aparece na tela. Aqui, uma vez só ([] = sem dependências):
  // pergunta ao back quem é o usuário do token, para pegar perfil e nome atualizados.
  useEffect(() => {
    const sessao = lerSessao()
    if (!sessao) return
    buscarUsuarioLogado()
      .then((atual) => {
        salvarSessao({ ...sessao, usuario: atual })
        setUsuario(atual)
      })
      .catch(() => {
        // 401 já é tratado pelo interceptor do Axios (volta para o login)
      })
  }, [])

  async function entrar(loginInformado: string, senha: string) {
    const resposta = await login(loginInformado, senha)
    salvarSessao({ token: resposta.token, usuario: resposta.usuario })
    setUsuario(resposta.usuario)
  }

  function sair() {
    limparSessao()
    queryClient.clear() // descarta dados em cache do usuário anterior
    setUsuario(null)
  }

  const valor = {
    usuario,
    ehAdministrador: usuario?.perfil === 'ADMINISTRADOR',
    entrar,
    sair,
  }

  return <AuthContext.Provider value={valor}>{children}</AuthContext.Provider>
}

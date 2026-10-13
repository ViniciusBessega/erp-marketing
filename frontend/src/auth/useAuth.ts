import { useContext } from 'react'
import { AuthContext } from './contexto'

/** Hook próprio: qualquer componente chama useAuth() para saber quem está logado. */
export function useAuth() {
  const valor = useContext(AuthContext)
  if (!valor) {
    throw new Error('useAuth precisa estar dentro de <AuthProvider>')
  }
  return valor
}

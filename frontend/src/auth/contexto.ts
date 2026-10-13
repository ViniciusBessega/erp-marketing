import { createContext } from 'react'
import type { Usuario } from '../types/usuario'

// O "contexto" é uma forma do React compartilhar um valor com todos os componentes
// abaixo do Provider, sem precisar passar por props de pai para filho em cada nível.
export interface ValorAuth {
  usuario: Usuario | null
  ehAdministrador: boolean
  entrar: (login: string, senha: string) => Promise<void>
  sair: () => void
}

export const AuthContext = createContext<ValorAuth | null>(null)

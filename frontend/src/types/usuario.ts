// Espelho dos DTOs do pacote acesso do back-end

export type Perfil = 'ADMINISTRADOR' | 'OPERADOR'

export const PERFIS: { valor: Perfil; rotulo: string }[] = [
  { valor: 'ADMINISTRADOR', rotulo: 'Administrador' },
  { valor: 'OPERADOR', rotulo: 'Operador' },
]

export interface Usuario {
  id: number
  nome: string
  login: string
  perfil: Perfil
  ativo: boolean
  criadoEm: string
}

export interface LoginResposta {
  token: string
  expiraEm: string
  usuario: Usuario
}

export interface UsuarioCriacao {
  nome: string
  login: string
  senha: string
  perfil: Perfil
}

export interface UsuarioEdicao {
  nome: string
  login: string
  perfil: Perfil
}

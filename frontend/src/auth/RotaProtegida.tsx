import { Navigate, Outlet } from 'react-router'
import type { Perfil } from '../types/usuario'
import { useAuth } from './useAuth'

interface Props {
  /** Se informado, só este perfil entra; os demais vão para "sem permissão". */
  perfil?: Perfil
}

/**
 * Envolve um grupo de rotas. Sem login, manda para /login; com perfil errado, para /sem-permissao.
 * <Outlet /> é onde o React Router desenha a rota filha que casou com a URL.
 * Atenção: isto só esconde telas; quem realmente protege os dados é o back-end (@PreAuthorize).
 */
export function RotaProtegida({ perfil }: Props) {
  const { usuario } = useAuth()
  if (!usuario) {
    return <Navigate to="/login" replace />
  }
  if (perfil && usuario.perfil !== perfil) {
    return <Navigate to="/sem-permissao" replace />
  }
  return <Outlet />
}

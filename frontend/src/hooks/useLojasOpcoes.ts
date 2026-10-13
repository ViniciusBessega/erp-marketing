import { useQuery } from '@tanstack/react-query'
import { buscarLojasOpcoes } from '../api/lojas'

/** Lojas ativas que o usuário pode usar (Operador: só as vinculadas). Compartilhado por várias telas. */
export function useLojasOpcoes() {
  return useQuery({ queryKey: ['lojas', 'opcoes'], queryFn: buscarLojasOpcoes })
}

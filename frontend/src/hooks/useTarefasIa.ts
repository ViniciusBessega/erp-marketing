import { useQuery } from '@tanstack/react-query'
import { listarTarefasIa } from '../api/campanhas'
import { tarefaAtiva } from '../types/campanha'

/**
 * Lista dos pedidos à IA interna. Enquanto algum estiver na fila ou rodando, consulta o servidor a cada 3 s
 * ("polling"); quando todos terminam, para. Quem faz um pedido novo invalida a consulta ['tarefas-ia'], e aí a
 * lista é buscada de novo e o polling recomeça.
 *
 * Um hook próprio (função que começa com "use" e usa outros hooks) deixa várias telas usarem a mesma lógica.
 * Como a queryKey é a mesma, o TanStack Query guarda uma cópia só e faz uma consulta só, por mais telas que usem.
 */
export function useTarefasIa(habilitado = true) {
  return useQuery({
    queryKey: ['tarefas-ia'],
    queryFn: listarTarefasIa,
    enabled: habilitado,
    refetchInterval: (consulta) => (consulta.state.data?.some(tarefaAtiva) ? 3000 : false),
  })
}

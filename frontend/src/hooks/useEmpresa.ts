import { useQuery } from '@tanstack/react-query'
import { buscarEmpresa } from '../api/empresa'

/**
 * useQuery (TanStack Query) busca dados do servidor e guarda em cache pela "queryKey".
 * Vários componentes podem chamar useEmpresa() ao mesmo tempo: a requisição é feita uma vez só.
 * Devolve { data, isLoading, error, ... }; data é null enquanto a empresa não foi cadastrada.
 */
export function useEmpresa() {
  return useQuery({ queryKey: ['empresa'], queryFn: buscarEmpresa })
}

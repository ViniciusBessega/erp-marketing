import { useQuery } from '@tanstack/react-query'
import { buscarArvoreCategorias } from '../api/categorias'
import type { CategoriaNo } from '../types/catalogo'

/** Árvore de categorias, compartilhada pela tela de categorias e pelos seletores. */
export function useArvoreCategorias() {
  return useQuery({ queryKey: ['categorias'], queryFn: buscarArvoreCategorias })
}

/** "Achata" a árvore numa lista simples (pai antes dos filhos), útil para selects. */
export function listarCategorias(nos: CategoriaNo[]): CategoriaNo[] {
  return nos.flatMap((no) => [no, ...listarCategorias(no.filhos)])
}

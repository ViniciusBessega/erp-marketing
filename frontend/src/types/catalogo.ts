// Espelho dos DTOs do pacote catalogo do back-end
import type { Saldo } from './estoque'

export interface CategoriaNo {
  id: number
  nome: string
  nivel: number
  ativo: boolean
  /** Ex.: "Roupas › Feminino › Vestidos" */
  caminho: string
  /** Sem subcategorias: pode receber produtos (RN08) */
  folha: boolean
  quantidadeProdutos: number
  filhos: CategoriaNo[]
}

export type FiltroPromocao = 'EM_PROMOCAO' | 'SEM_PROMOCAO'

export interface ProdutoResumo {
  id: number
  nome: string
  categoriaId: number
  categoriaCaminho: string
  preco: number
  precoPromocional: number | null
  promocaoInicio: string | null
  promocaoFim: string | null
  emPromocao: boolean
  ativo: boolean
  saldo: number
  /** Id da imagem principal, para pedir a miniatura (null = produto sem imagem) */
  imagemPrincipalId: number | null
}

export interface ProdutoImagem {
  id: number
  mimeType: string
  principal: boolean
  criadoEm: string
}

export interface ProdutoDetalhe extends Omit<ProdutoResumo, 'saldo' | 'imagemPrincipalId'> {
  descricao: string | null
  criadoEm: string
  imagens: ProdutoImagem[]
  saldos: Saldo[]
}

export interface ProdutoEntrada {
  categoriaId: number
  nome: string
  descricao: string
  preco: number
  precoPromocional: number | null
  /** Datas no formato AAAA-MM-DD */
  promocaoInicio: string | null
  promocaoFim: string | null
}

export const MAXIMO_IMAGENS = 10

import type { FiltroPromocao, ProdutoDetalhe, ProdutoEntrada, ProdutoImagem, ProdutoResumo } from '../types/catalogo'
import type { SituacaoEstoque } from '../types/estoque'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

export interface FiltroProdutos {
  nome?: string
  categoriaId?: number
  ativo?: boolean
  promocao?: FiltroPromocao
  lojaId?: number
  estoque?: SituacaoEstoque
  page: number
  size: number
}

export async function listarProdutos(filtro: FiltroProdutos) {
  const { data } = await api.get<Pagina<ProdutoResumo>>('/produtos', { params: { ...filtro, sort: 'nome' } })
  return data
}

export async function buscarProduto(id: number) {
  const { data } = await api.get<ProdutoDetalhe>(`/produtos/${id}`)
  return data
}

export async function criarProduto(produto: ProdutoEntrada) {
  const { data } = await api.post<ProdutoDetalhe>('/produtos', produto)
  return data
}

export async function editarProduto(id: number, produto: ProdutoEntrada) {
  const { data } = await api.put<ProdutoDetalhe>(`/produtos/${id}`, produto)
  return data
}

export async function alterarSituacaoProduto(id: number, ativo: boolean) {
  const { data } = await api.patch<ProdutoDetalhe>(`/produtos/${id}/${ativo ? 'ativar' : 'desativar'}`)
  return data
}

/** Bytes da imagem como Blob (a rota exige o token, então não dá para usar direto no <img src>). */
export async function buscarImagemProduto(produtoId: number, imagemId: number) {
  const { data } = await api.get<Blob>(`/produtos/${produtoId}/imagens/${imagemId}`, { responseType: 'blob' })
  return data
}

/** Miniatura pequena (PNG, até 96 px) gerada pelo back, para as listas. */
export async function buscarMiniaturaProduto(produtoId: number, imagemId: number) {
  const { data } = await api.get<Blob>(`/produtos/${produtoId}/imagens/${imagemId}/miniatura`, {
    responseType: 'blob',
  })
  return data
}

export async function enviarImagemProduto(produtoId: number, arquivo: File) {
  const formulario = new FormData()
  formulario.append('arquivo', arquivo)
  const { data } = await api.post<ProdutoImagem>(`/produtos/${produtoId}/imagens`, formulario)
  return data
}

export async function definirImagemPrincipal(produtoId: number, imagemId: number) {
  await api.patch(`/produtos/${produtoId}/imagens/${imagemId}/principal`)
}

export async function excluirImagemProduto(produtoId: number, imagemId: number) {
  await api.delete(`/produtos/${produtoId}/imagens/${imagemId}`)
}

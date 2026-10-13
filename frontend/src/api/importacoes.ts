import type { ImportacaoDetalhe, ImportacaoResumo, StatusImportacao, TipoImportacao } from '../types/importacao'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

export interface FiltroImportacoes {
  tipo?: TipoImportacao
  status?: StatusImportacao
  page: number
  size: number
}

export async function listarImportacoes(filtro: FiltroImportacoes) {
  const { data } = await api.get<Pagina<ImportacaoResumo>>('/importacoes', { params: filtro })
  return data
}

export async function buscarImportacao(id: number) {
  const { data } = await api.get<ImportacaoDetalhe>(`/importacoes/${id}`)
  return data
}

/**
 * Passo 1: envia o arquivo para validação. FormData monta o corpo "multipart/form-data",
 * o mesmo formato de um formulário HTML com campo de arquivo.
 */
export async function validarImportacao(tipo: TipoImportacao, arquivo: File) {
  const corpo = new FormData()
  corpo.append('tipo', tipo)
  corpo.append('arquivo', arquivo)
  const { data } = await api.post<ImportacaoDetalhe>('/importacoes/validar', corpo)
  return data
}

/** Passo 2: reenvia o mesmo arquivo (o servidor não guarda o conteúdo) para gravar os dados. */
export async function confirmarImportacao(id: number, arquivo: File) {
  const corpo = new FormData()
  corpo.append('arquivo', arquivo)
  const { data } = await api.post<ImportacaoDetalhe>(`/importacoes/${id}/confirmar`, corpo)
  return data
}

export async function descartarImportacao(id: number) {
  const { data } = await api.post<ImportacaoDetalhe>(`/importacoes/${id}/descartar`)
  return data
}

/**
 * Baixa o CSV modelo. A rota exige o token, então não dá para usar um link comum: o Axios busca o arquivo
 * como blob, criamos uma URL local para ele e "clicamos" num link invisível para o navegador salvar.
 */
export async function baixarModelo(tipo: TipoImportacao) {
  const { data } = await api.get<Blob>(`/importacoes/modelos/${tipo}`, { responseType: 'blob' })
  const url = URL.createObjectURL(data)
  const link = document.createElement('a')
  link.href = url
  link.download = `modelo-${tipo.toLowerCase()}.csv`
  link.click()
  URL.revokeObjectURL(url)
}

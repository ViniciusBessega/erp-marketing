import type { CampanhaEntrada } from '../types/campanha'
import type { Pagina } from '../types/pagina'
import type {
  Avaliacao,
  CargaInicial,
  Comparacao,
  ComparacaoResumo,
  ContextoSlmDetalhe,
  ContextoSlmResumo,
  FinalidadeContexto,
  ProgressoCarga,
  ResultadoModelo,
  SituacaoSlm,
} from '../types/slm'
import { api } from './cliente'

export async function buscarSituacaoSlm() {
  const { data } = await api.get<SituacaoSlm>('/slm/situacao')
  return data
}

export async function buscarCargaInicial() {
  const { data } = await api.get<CargaInicial>('/slm/carga-inicial')
  return data
}

/** Inicia em segundo plano: a resposta chega na hora, e o progresso é consultado depois. */
export async function iniciarCargaInicial() {
  const { data } = await api.post<ProgressoCarga>('/slm/carga-inicial')
  return data
}

export interface FiltroContextos {
  finalidade?: FinalidadeContexto
  page: number
  size: number
}

export async function listarContextos(filtro: FiltroContextos) {
  const { data } = await api.get<Pagina<ContextoSlmResumo>>('/slm/contextos', { params: filtro })
  return data
}

export async function buscarContexto(id: number) {
  const { data } = await api.get<ContextoSlmDetalhe>(`/slm/contextos/${id}`)
  return data
}

// ---------------------------------------------------------------- comparação de modelos

export interface ComparacaoEntrada {
  modelos: string[]
  repeticoes: number
  temperatura: number
  pedido: CampanhaEntrada
}

export async function iniciarComparacao(entrada: ComparacaoEntrada) {
  const { data } = await api.post<Comparacao>('/slm/comparacoes', entrada)
  return data
}

export async function listarComparacoes(page: number, size: number) {
  const { data } = await api.get<Pagina<ComparacaoResumo>>('/slm/comparacoes', { params: { page, size } })
  return data
}

export async function buscarComparacao(id: number) {
  const { data } = await api.get<Comparacao>(`/slm/comparacoes/${id}`)
  return data
}

export async function avaliarResultado(comparacaoId: number, resultadoId: number, avaliacao: Avaliacao) {
  const { data } = await api.put<ResultadoModelo>(
    `/slm/comparacoes/${comparacaoId}/resultados/${resultadoId}/avaliacao`,
    avaliacao,
  )
  return data
}

/** O CSV vem como Blob (arquivo), para ser baixado pelo navegador. */
export async function baixarCsvComparacao(id: number) {
  const { data } = await api.get<Blob>(`/slm/comparacoes/${id}/csv`, { responseType: 'blob' })
  return data
}

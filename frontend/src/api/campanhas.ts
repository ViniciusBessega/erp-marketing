import type {
  CampanhaDetalhe,
  CampanhaEntrada,
  CampanhaResumo,
  CanalAlvo,
  FormatoCampanha,
  OrigemCampanha,
  RedeSocialCampanha,
  StatusCampanha,
  Sugestoes,
} from '../types/campanha'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

/**
 * Chamadas que esperam a IA interna: ela pode levar até o tempo limite do back (60 s por padrão, mais a
 * nova tentativa). O Axios espera um pouco mais que isso antes de desistir.
 */
export const TEMPO_LIMITE_IA_MS = 150_000

export interface FiltroCampanhas {
  status?: StatusCampanha
  lojaId?: number
  origem?: OrigemCampanha
  page: number
  size: number
}

export async function listarCampanhas(filtro: FiltroCampanhas) {
  const { data } = await api.get<Pagina<CampanhaResumo>>('/campanhas', { params: filtro })
  return data
}

export async function buscarCampanha(id: number) {
  const { data } = await api.get<CampanhaDetalhe>(`/campanhas/${id}`)
  return data
}

/** RF48: sugestões da IA interna para a loja (não grava campanha). */
export async function pedirSugestoes(lojaId: number, canalAlvo?: CanalAlvo, categoriaId?: number) {
  const { data } = await api.post<Sugestoes>(
    '/campanhas/sugestoes',
    { lojaId, canalAlvo, categoriaId },
    { timeout: TEMPO_LIMITE_IA_MS },
  )
  return data
}

/** RF49, RF50: gera o briefing e grava a campanha como rascunho. */
export async function criarCampanha(entrada: CampanhaEntrada) {
  const { data } = await api.post<CampanhaDetalhe>('/campanhas', entrada, { timeout: TEMPO_LIMITE_IA_MS })
  return data
}

export async function regenerarBriefing(id: number, redeSocial?: RedeSocialCampanha, formato?: FormatoCampanha) {
  const { data } = await api.post<CampanhaDetalhe>(
    `/campanhas/${id}/briefing`,
    { redeSocial, formato },
    { timeout: TEMPO_LIMITE_IA_MS },
  )
  return data
}

export async function descartarCampanha(id: number) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/descartar`)
  return data
}

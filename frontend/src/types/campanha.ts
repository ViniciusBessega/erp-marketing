// Espelho dos DTOs do pacote campanha do back-end

import type { TipoLoja } from './loja'
import type { Briefing, ContextoSlmResumo } from './slm'

export type CanalAlvo = 'BALCAO' | 'ONLINE' | 'AMBOS'
export type RedeSocialCampanha = 'INSTAGRAM' | 'FACEBOOK'
export type FormatoCampanha = 'FEED' | 'STORIES'
export type StatusCampanha = 'RASCUNHO' | 'GERADA' | 'APROVADA' | 'PUBLICADA' | 'DESCARTADA'
export type OrigemCampanha = 'MANUAL' | 'SUGESTAO_SLM' | 'DATA_COMEMORATIVA'

export const ROTULO_CANAL_ALVO: Record<CanalAlvo, string> = {
  BALCAO: 'Balcão (loja física)',
  ONLINE: 'Online',
  AMBOS: 'Balcão e online',
}

/** RN02: canais-alvo que cada tipo de loja aceita (mesma regra do back). */
export const CANAIS_ALVO_POR_TIPO: Record<TipoLoja, CanalAlvo[]> = {
  FISICA: ['BALCAO'],
  ONLINE: ['ONLINE'],
  MISTA: ['BALCAO', 'ONLINE', 'AMBOS'],
}

export const ROTULO_REDE: Record<RedeSocialCampanha, string> = {
  INSTAGRAM: 'Instagram',
  FACEBOOK: 'Facebook',
}

export const ROTULO_FORMATO: Record<FormatoCampanha, string> = {
  FEED: 'Feed (quadrado 1:1)',
  STORIES: 'Stories (vertical 9:16)',
}

export const ROTULO_STATUS_CAMPANHA: Record<StatusCampanha, string> = {
  RASCUNHO: 'Rascunho',
  GERADA: 'Gerada',
  APROVADA: 'Aprovada',
  PUBLICADA: 'Publicada',
  DESCARTADA: 'Descartada',
}

export const ROTULO_ORIGEM: Record<OrigemCampanha, string> = {
  MANUAL: 'Escolha do usuário',
  SUGESTAO_SLM: 'Sugestão da IA',
  DATA_COMEMORATIVA: 'Data comemorativa',
}

export interface CampanhaResumo {
  id: number
  criadaEm: string
  status: StatusCampanha
  origem: OrigemCampanha
  lojaId: number
  lojaNome: string
  produtoId: number
  produtoNome: string
  dataComemorativaNome: string | null
  canalAlvo: CanalAlvo
  redeSocial: RedeSocialCampanha
  formato: FormatoCampanha
  baixaConfianca: boolean
}

export interface CampanhaDetalhe {
  id: number
  criadaEm: string
  status: StatusCampanha
  origem: OrigemCampanha
  lojaId: number
  lojaNome: string
  lojaTipo: TipoLoja
  produtoId: number
  produtoNome: string
  categoriaId: number | null
  categoriaNome: string | null
  dataComemorativaId: number | null
  dataComemorativaNome: string | null
  canalAlvo: CanalAlvo
  redeSocial: RedeSocialCampanha
  formato: FormatoCampanha
  baixaConfianca: boolean
  criadaPorNome: string
  briefing: Briefing | null
  envio: ContextoSlmResumo | null
}

/** Pedido de campanha (RF50): produto OU categoria são opcionais */
export interface CampanhaEntrada {
  lojaId: number
  canalAlvo: CanalAlvo
  redeSocial: RedeSocialCampanha
  formato: FormatoCampanha
  produtoId?: number
  categoriaId?: number
  dataComemorativaId?: number
  origem?: OrigemCampanha
}

export interface Sugestao {
  produtoId: number
  produtoNome: string
  categoria: string
  saldo: number
  parado: boolean
  diasSemVenda: number | null
  publico: string
  objetivo: string
  justificativa: string
}

export interface Sugestoes {
  contextoSlmId: number
  baixaConfianca: boolean
  vendasNoPeriodo: number
  minimoVendasAnalise: number
  alertaContexto: boolean
  sugestoes: Sugestao[]
}

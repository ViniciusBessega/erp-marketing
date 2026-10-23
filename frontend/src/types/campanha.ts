// Espelho dos DTOs do pacote campanha do back-end

import type { TipoLoja } from './loja'
import type { Briefing, ContextoSlmResumo } from './slm'
import type { VarianteLogo } from '../api/empresa'
import type { PosicaoLogo } from './configuracao'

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
  publicadaEm: string | null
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
  /** O usuário mudou algum texto do briefing que a IA devolveu (o original fica no envio) */
  briefingEditado: boolean
  envio: ContextoSlmResumo | null
  // ---- conteúdo da IA externa (etapa 8)
  /** A legenda que vale: a editada pelo usuário ou, sem edição, a da versão selecionada */
  legenda: string | null
  legendaEditada: boolean
  /** Termos proibidos encontrados na legenda (RN21): enquanto houver, não dá para aprovar */
  termosNaLegenda: string[]
  /** A legenda fala em promoção, mas o produto não está em promoção hoje (RN12) */
  promocaoForaDoPeriodo: boolean
  /** Versões geradas, da mais nova para a mais antiga (sem a imagem, que é buscada à parte) */
  geracoes: GeracaoResumo[]
  aprovadaEm: string | null
  aprovadaPorNome: string | null
  /** Sem imagem principal, a IA externa gera só a legenda (RN11) */
  produtoTemImagem: boolean
  empresaTemLogo: boolean
  // ---- promoção gravada hoje no produto (vigente, agendada ou vencida); nulos se não houver
  produtoPreco: number
  produtoPrecoPromocional: number | null
  produtoPromocaoInicio: string | null
  produtoPromocaoFim: string | null
  // ---- publicação e resultado (etapa 9)
  publicadaEm: string | null
  /** Publicada: a partir de quando o resultado pode ser medido (publicação + N dias) */
  fimJanela: string | null
  /** O resultado medido (RF60); nulo enquanto a janela não acabou ou a medição não rodou */
  resultado: ResultadoCampanha | null
}

export type CanalVenda = 'BALCAO' | 'ONLINE'

export const ROTULO_CANAL_VENDA: Record<CanalVenda, string> = {
  BALCAO: 'Balcão',
  ONLINE: 'Online',
}

/** Vendas de um canal antes e depois da publicação */
export interface VendasCanal {
  canal: CanalVenda
  qtdAntes: number
  qtdDepois: number
  receitaAntes: number
  receitaDepois: number
}

/**
 * RF60, RN27: vendas do produto principal na loja-alvo nos N dias antes e depois da publicação. Indica associação,
 * não causalidade: os avisos apontam outros fatores do período.
 */
export interface ResultadoCampanha {
  janelaDias: number
  inicioAntes: string
  publicadaEm: string
  fimDepois: string
  qtdAntes: number
  qtdDepois: number
  receitaAntes: number
  receitaDepois: number
  /** Nula quando não houve venda antes (não há base para o percentual) */
  variacaoQuantidade: number | null
  variacaoReceita: number | null
  calculadoEm: string
  porCanal: VendasCanal[]
  avisos: string[]
  /** As vendas do período mudaram desde a medição: medir de novo */
  desatualizado: boolean
}

/** RF61: uma campanha publicada no comparativo */
export interface LinhaComparativo {
  campanhaId: number
  publicadaEm: string
  lojaNome: string
  produtoId: number
  produtoNome: string
  categoriaNome: string
  redeSocial: RedeSocialCampanha
  formato: FormatoCampanha
  canalAlvo: CanalAlvo
  resultado: ResultadoCampanha
}

/** Soma das campanhas de um grupo; em rede, formato e canal o nome é o valor do enum */
export interface GrupoComparativo {
  nome: string
  campanhas: number
  qtdAntes: number
  qtdDepois: number
  receitaAntes: number
  receitaDepois: number
  variacaoQuantidade: number | null
  variacaoReceita: number | null
  campanhasComAviso: number
}

export interface ComparativoResultados {
  campanhas: LinhaComparativo[]
  /** Publicadas ainda sem resultado */
  aguardando: number
  porProduto: GrupoComparativo[]
  porCategoria: GrupoComparativo[]
  porRede: GrupoComparativo[]
  porFormato: GrupoComparativo[]
  porCanal: GrupoComparativo[]
}

/** Promoção que o Administrador grava no produto a partir da proposta da IA */
export interface PromocaoEntrada {
  precoPromocional: number
  inicio: string
  fim: string
}

/** Uma versão de imagem e legenda devolvida pela IA externa */
export interface GeracaoResumo {
  id: number
  criadaEm: string
  promptEnviado: string
  legendaGerada: string
  /** null = só legenda (produto sem foto) */
  imagemMime: string | null
  selecionada: boolean
  chamadaId: number
  /** A versão guardou a imagem sem o logo: dá para trocar posição, tamanho e versão do logo */
  logoAjustavel: boolean
  /** Como o logo está aplicado agora (null sem logo) */
  logoPosicao: PosicaoLogo | null
  /** % do lado menor da imagem, de 10 a 40 */
  logoTamanho: number | null
  logoVariante: VarianteLogo | null
  /** Canto da etiqueta de oferta, que o logo não pode ocupar (null sem promoção) */
  etiquetaPosicao: PosicaoLogo | null
}

/** Uma chamada à IA externa (RF58) */
export interface ChamadaApi {
  id: number
  dataHora: string
  provedor: string
  duracaoMs: number
  sucesso: boolean
  mensagemErro: string | null
}

/** Textos do briefing que o Administrador pode corrigir antes da IA externa */
export interface EdicaoBriefing {
  publico: string
  objetivo: string
  tomVoz: string
  mensagemPrincipal: string
  chamadaParaAcao: string
  promptImagem: string
  /** Em branco = imagem sem letreiro */
  tituloImagem: string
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
  /** O briefing traz também uma proposta de promoção do produto */
  comPromocao?: boolean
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
  /** Só quando a análise de promoção foi pedida: a IA acha que vale fazer promoção do produto? */
  promocaoRecomendada: boolean | null
  motivoPromocao: string | null
}

export interface Sugestoes {
  contextoSlmId: number
  baixaConfianca: boolean
  vendasNoPeriodo: number
  minimoVendasAnalise: number
  alertaContexto: boolean
  sugestoes: Sugestao[]
}

// ---------------------------------------------------------------- pedidos à IA em segundo plano

export type TipoTarefaIa = 'SUGESTOES' | 'BRIEFING' | 'NOVO_BRIEFING' | 'GERACAO'
export type SituacaoTarefaIa = 'NA_FILA' | 'EM_ANDAMENTO' | 'CONCLUIDA' | 'ERRO'

export const ROTULO_SITUACAO_TAREFA: Record<SituacaoTarefaIa, string> = {
  NA_FILA: 'Na fila',
  EM_ANDAMENTO: 'A IA está trabalhando',
  CONCLUIDA: 'Pronto',
  ERRO: 'Não deu certo',
}

/** Um pedido à IA interna que roda no servidor enquanto o usuário faz outra coisa. */
export interface TarefaIa {
  id: number
  tipo: TipoTarefaIa
  descricao: string
  situacao: SituacaoTarefaIa
  usuarioId: number
  criadaEm: string
  iniciadaEm: string | null
  concluidaEm: string | null
  erro: string | null
  /**
   * BRIEFING: a campanha criada (quando termina). NOVO_BRIEFING: a campanha que recebe o briefing.
   * GERACAO: a campanha que recebe a imagem e a legenda da IA externa.
   */
  campanhaId: number | null
  /** SUGESTOES: o pedido, com o canal já resolvido. */
  pedidoSugestoes: { lojaId: number; canalAlvo: CanalAlvo; categoriaId: number | null; comPromocao: boolean | null } | null
  /** SUGESTOES: o resultado, quando termina. */
  sugestoes: Sugestoes | null
}

export function tarefaAtiva(t: TarefaIa) {
  return t.situacao === 'NA_FILA' || t.situacao === 'EM_ANDAMENTO'
}

/** Identifica o ajuste atual do logo de uma versão (muda quando o logo é ajustado e a imagem é refeita). */
export function versaoLogo(g: GeracaoResumo) {
  return `${g.logoPosicao}-${g.logoTamanho}-${g.logoVariante}`
}

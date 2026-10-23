// Espelho dos DTOs do pacote slm do back-end (IA interna)

import type { CanalAlvo, FormatoCampanha, RedeSocialCampanha } from './campanha'

export type FinalidadeContexto = 'CARGA_INICIAL' | 'SUGESTOES' | 'BRIEFING'

export const ROTULO_FINALIDADE: Record<FinalidadeContexto, string> = {
  CARGA_INICIAL: 'Carga inicial',
  SUGESTOES: 'Sugestões',
  BRIEFING: 'Briefing',
}

/** O briefing que a IA interna devolve (RF49) */
export interface Briefing {
  produtoId: number
  publico: string
  objetivo: string
  tomVoz: string
  mensagemPrincipal: string
  chamadaParaAcao: string
  redeSocial: string
  formato: string
  promptImagem: string
  justificativa: string
  avisoDados: string | null
  /** Letreiro que a IA externa escreve na imagem; briefings antigos não têm (null) */
  tituloImagem?: string | null
  /** Proposta de promoção, só quando o Administrador pediu */
  promocao?: PropostaPromocao | null
}

/**
 * Proposta de promoção: a IA decide se vale, por quê, o percentual e quando (em dias a partir de hoje);
 * o ERP calcula o preço e as datas ("sugerido"); "aplicada" é o que o Administrador gravou no produto.
 */
export interface PropostaPromocao {
  recomendada: boolean | null
  motivo: string | null
  comoFazer: string | null
  percentualDesconto: number | null
  inicioEmDias: number | null
  duracaoDias: number | null
  precoSugerido: number | null
  inicioSugerido: string | null
  fimSugerido: string | null
  aplicada: { precoPromocional: number; inicio: string; fim: string; aplicadaEm: string } | null
}

/** Um envio à IA interna (linha de contexto_slm), sem o JSON enviado */
export interface ContextoSlmResumo {
  id: number
  geradoEm: string
  tipo: 'CARGA_INICIAL' | 'ATUALIZACAO'
  finalidade: FinalidadeContexto
  tentativa: number
  modeloSlm: string
  temperatura: number
  numCtx: number
  periodoInicio: string
  periodoFim: string
  duracaoMs: number | null
  tokensEntrada: number | null
  /** Tokens de entrada acima de 90% do num_ctx: o Ollama pode ter cortado o início do contexto */
  alertaContexto: boolean
  aceito: boolean
  erro: string | null
  usuarioNome: string | null
}

export interface ContextoSlmDetalhe {
  resumo: ContextoSlmResumo
  /** Corpo exato enviado ao Ollama */
  conteudo: unknown
  instrucoes: string
  pedido: string
  dadosEnviados: unknown
  resposta: string | null
}

export interface SituacaoSlm {
  url: string
  ollamaAcessivel: boolean
  modeloConfigurado: string
  modeloInstalado: boolean
  modelosInstalados: string[]
  numCtx: number
  temperatura: number
  timeoutSegundos: number
  mensagem: string
}

export interface ProgressoCarga {
  situacao: 'NAO_INICIADA' | 'EM_ANDAMENTO' | 'CONCLUIDA' | 'ERRO'
  percentual: number
  etapa: string | null
  erro: string | null
  inicio: string | null
  fim: string | null
}

export interface DiagnosticoInicial {
  resumo: string
  pontosFortes: string[]
  sazonalidade: string
  oportunidades: string[]
  alertas: string[]
}

export interface CargaInicial {
  progresso: ProgressoCarga
  ultimaCarga: ContextoSlmResumo | null
  diagnostico: DiagnosticoInicial | null
  /** Depois de quantos dias a tela sugere refazer a carga (app.slm.dias-atualizar-carga). */
  diasParaAtualizar: number
  /** A última carga que deu certo passou desse prazo. */
  atualizacaoRecomendada: boolean
}

// ---------------------------------------------------------------- comparação de modelos

export const MODELOS_CANDIDATOS = ['qwen3:4b', 'gemma3:4b', 'llama3.2:3b']

export interface PedidoComparacao {
  lojaId: number
  lojaNome: string
  canalAlvo: CanalAlvo
  redeSocial: RedeSocialCampanha
  formato: FormatoCampanha
  produtoId: number | null
  produtoNome: string | null
  categoriaId: number | null
  categoriaNome: string | null
  dataComemorativaId: number | null
  dataComemorativaNome: string | null
}

export type StatusComparacao = 'EM_ANDAMENTO' | 'CONCLUIDA' | 'INTERROMPIDA'

export const ROTULO_STATUS_COMPARACAO: Record<StatusComparacao, string> = {
  EM_ANDAMENTO: 'Em andamento',
  CONCLUIDA: 'Concluída',
  INTERROMPIDA: 'Interrompida',
}

export interface ComparacaoResumo {
  id: number
  criadaEm: string
  concluidaEm: string | null
  status: StatusComparacao
  modelos: string[]
  repeticoes: number
  temperatura: number
  totalExecucoes: number
  executadas: number
  pedido: PedidoComparacao
}

export interface ResultadoModelo {
  id: number
  modelo: string
  repeticao: number
  seed: number
  executadoEm: string
  jsonValido: boolean
  duracaoMs: number
  cargaMs: number | null
  tokensEntrada: number | null
  tokensSaida: number | null
  tokensPorSegundo: number | null
  alertaContexto: boolean
  briefing: Briefing | null
  resposta: string | null
  erro: string | null
  notaAderenciaDados: number | null
  notaCoerenciaCanal: number | null
  notaQualidadeTexto: number | null
  observacao: string | null
}

export interface ResumoModelo {
  modelo: string
  execucoes: number
  jsonValidos: number
  percentualValidos: number
  duracaoMediaMs: number | null
  duracaoMediaSemCargaMs: number | null
  tokensPorSegundoMedio: number | null
  tokensEntradaMedio: number | null
  alertasContexto: number
  mediaAderenciaDados: number | null
  mediaCoerenciaCanal: number | null
  mediaQualidadeTexto: number | null
  mediaGeral: number | null
  avaliadas: number
}

export interface Comparacao {
  comparacao: ComparacaoResumo
  criadaPorNome: string
  numCtx: number
  mensagemErro: string | null
  conteudo: unknown
  resumo: ResumoModelo[]
  resultados: ResultadoModelo[]
}

export interface Avaliacao {
  notaAderenciaDados: number | null
  notaCoerenciaCanal: number | null
  notaQualidadeTexto: number | null
  observacao: string | null
}

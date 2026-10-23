import type {
  CampanhaDetalhe,
  CampanhaEntrada,
  CampanhaResumo,
  CanalAlvo,
  ChamadaApi,
  ComparativoResultados,
  EdicaoBriefing,
  FormatoCampanha,
  OrigemCampanha,
  PromocaoEntrada,
  RedeSocialCampanha,
  StatusCampanha,
  TarefaIa,
} from '../types/campanha'
import type { PosicaoLogo } from '../types/configuracao'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'
import type { VarianteLogo } from './empresa'

/*
 * Os pedidos à IA (sugestões, briefing, novo briefing e imagem e legenda) rodam em segundo plano no servidor: a resposta
 * vem na hora, com a tarefa, e a tela consulta a tarefa de tempos em tempos (listarTarefasIa / buscarTarefaIa).
 */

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

/** RF48: pede sugestões à IA interna para a loja (não grava campanha). */
export async function pedirSugestoes(lojaId: number, canalAlvo?: CanalAlvo, categoriaId?: number, comPromocao = false) {
  const { data } = await api.post<TarefaIa>('/campanhas/sugestoes', { lojaId, canalAlvo, categoriaId, comPromocao })
  return data
}

/** RF49, RF50: pede o briefing; quando a tarefa termina, a campanha está gravada como rascunho. */
export async function criarCampanha(entrada: CampanhaEntrada) {
  const { data } = await api.post<TarefaIa>('/campanhas', entrada)
  return data
}

/** Gera de novo o briefing; "instrucoes" (opcional) diz à IA o que o usuário quer diferente nesta versão. */
export async function regenerarBriefing(
  id: number,
  redeSocial?: RedeSocialCampanha,
  formato?: FormatoCampanha,
  instrucoes?: string,
  comPromocao = false,
) {
  const { data } = await api.post<TarefaIa>(`/campanhas/${id}/briefing`, {
    redeSocial,
    formato,
    instrucoes,
    comPromocao,
  })
  return data
}

/** Grava os textos do briefing corrigidos pelo usuário; devolve a campanha atualizada. */
export async function editarBriefing(id: number, edicao: EdicaoBriefing) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/briefing`, edicao)
  return data
}

// ---------------------------------------------------------------- IA externa (etapa 8)

/** RF52–RF54: pede imagem e legenda à IA externa (ou gera de novo). Roda em segundo plano: devolve a tarefa. */
export async function gerarConteudo(id: number) {
  const { data } = await api.post<TarefaIa>(`/campanhas/${id}/geracoes`)
  return data
}

/** A imagem de uma versão (já com o logo), como Blob: a rota exige o token, então não dá para usar no <img> direto. */
export async function buscarImagemGeracao(id: number, geracaoId: number) {
  const { data } = await api.get<Blob>(`/campanhas/${id}/geracoes/${geracaoId}/imagem`, { responseType: 'blob' })
  return data
}

/** Volta para uma versão anterior. */
export async function selecionarGeracao(id: number, geracaoId: number) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/geracoes/${geracaoId}/selecionar`)
  return data
}

/** RF54: grava a legenda editada. */
export async function salvarLegenda(id: number, legenda: string) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/legenda`, { legenda })
  return data
}

/** RF55: aprova a campanha. */
export async function aprovarCampanha(id: number) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/aprovar`)
  return data
}

/** RF56: baixa a imagem aprovada. Cria um link temporário para o Blob e "clica" nele para o navegador salvar. */
export async function baixarImagemCampanha(id: number) {
  const { data } = await api.get<Blob>(`/campanhas/${id}/imagem`, { responseType: 'blob' })
  const url = URL.createObjectURL(data)
  const link = document.createElement('a')
  link.href = url
  link.download = `campanha-${id}.png`
  link.click()
  URL.revokeObjectURL(url)
}

/** RF58: as chamadas à IA externa desta campanha. */
export async function listarChamadasApi(id: number) {
  const { data } = await api.get<ChamadaApi[]>(`/campanhas/${id}/chamadas-api`)
  return data
}

/** Grava no produto a promoção revisada pelo Administrador (preço e período); devolve a campanha atualizada. */
export async function aplicarPromocao(id: number, promocao: PromocaoEntrada) {
  const { data } = await api.post<CampanhaDetalhe>(`/campanhas/${id}/promocao`, promocao)
  return data
}

/** RF59: registra a publicação (data e hora no formato "2026-10-20T19:30:00"; sem data = agora). */
export async function publicarCampanha(id: number, publicadaEm?: string) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/publicar`, { publicadaEm })
  return data
}

/** RF60: mede (ou mede de novo) o resultado, se a janela já acabou. */
export async function medirResultado(id: number) {
  const { data } = await api.post<CampanhaDetalhe>(`/campanhas/${id}/resultado`)
  return data
}

export interface FiltroResultados {
  lojaId?: number
  dataInicio?: string
  dataFim?: string
}

/** RF61: comparativo das campanhas publicadas. */
export async function buscarComparativoResultados(filtro: FiltroResultados) {
  const { data } = await api.get<ComparativoResultados>('/campanhas/resultados', { params: filtro })
  return data
}

export async function descartarCampanha(id: number) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/descartar`)
  return data
}

/** Pedidos à IA feitos desde que o servidor ligou, do mais novo para o mais antigo. */
export async function listarTarefasIa() {
  const { data } = await api.get<TarefaIa[]>('/campanhas/tarefas-ia')
  return data
}

export async function buscarTarefaIa(id: number) {
  const { data } = await api.get<TarefaIa>(`/campanhas/tarefas-ia/${id}`)
  return data
}

/** RF11: como aplicar o logo na imagem da campanha. */
export interface AjusteLogo {
  posicao: PosicaoLogo
  /** % do lado menor da imagem, de 10 a 40 */
  tamanho: number
  variante: VarianteLogo
}

/** Prévia do logo com outro ajuste, sem gravar (a imagem vem como Blob, como as outras). */
export async function buscarPreviaLogo(id: number, geracaoId: number, ajuste: AjusteLogo) {
  const { data } = await api.get<Blob>(`/campanhas/${id}/geracoes/${geracaoId}/previa-logo`, {
    params: ajuste,
    responseType: 'blob',
  })
  return data
}

/** Grava o ajuste: o servidor refaz a imagem da versão sem chamar a IA. */
export async function ajustarLogo(id: number, geracaoId: number, ajuste: AjusteLogo) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/geracoes/${geracaoId}/logo`, ajuste)
  return data
}

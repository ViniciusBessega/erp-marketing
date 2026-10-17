import type {
  CampanhaDetalhe,
  CampanhaEntrada,
  CampanhaResumo,
  CanalAlvo,
  EdicaoBriefing,
  FormatoCampanha,
  OrigemCampanha,
  RedeSocialCampanha,
  StatusCampanha,
  TarefaIa,
} from '../types/campanha'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

/*
 * Os pedidos à IA interna (sugestões, briefing, novo briefing) rodam em segundo plano no servidor: a resposta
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
export async function pedirSugestoes(lojaId: number, canalAlvo?: CanalAlvo, categoriaId?: number) {
  const { data } = await api.post<TarefaIa>('/campanhas/sugestoes', { lojaId, canalAlvo, categoriaId })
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
) {
  const { data } = await api.post<TarefaIa>(`/campanhas/${id}/briefing`, { redeSocial, formato, instrucoes })
  return data
}

/** Grava os textos do briefing corrigidos pelo usuário; devolve a campanha atualizada. */
export async function editarBriefing(id: number, edicao: EdicaoBriefing) {
  const { data } = await api.patch<CampanhaDetalhe>(`/campanhas/${id}/briefing`, edicao)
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

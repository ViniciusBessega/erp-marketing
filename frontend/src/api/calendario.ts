import type { DataComemorativa, DataComemorativaEntrada, Ocorrencia, Oportunidade } from '../types/calendario'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

export interface FiltroDatas {
  nome?: string
  ativo?: boolean
  page: number
  size: number
}

export async function listarDatasComemorativas(filtro: FiltroDatas) {
  const { data } = await api.get<Pagina<DataComemorativa>>('/datas-comemorativas', {
    params: { ...filtro, sort: 'nome' },
  })
  return data
}

export async function criarDataComemorativa(dados: DataComemorativaEntrada) {
  const { data } = await api.post<DataComemorativa>('/datas-comemorativas', dados)
  return data
}

export async function editarDataComemorativa(id: number, dados: DataComemorativaEntrada) {
  const { data } = await api.put<DataComemorativa>(`/datas-comemorativas/${id}`, dados)
  return data
}

export async function alterarSituacaoDataComemorativa(id: number, ativo: boolean) {
  const acao = ativo ? 'ativar' : 'desativar'
  const { data } = await api.patch<DataComemorativa>(`/datas-comemorativas/${id}/${acao}`)
  return data
}

/** RF43: datas ativas com o dia calculado no ano. */
export async function buscarCalendario(ano: number) {
  const { data } = await api.get<Ocorrencia[]>('/datas-comemorativas/calendario', { params: { ano } })
  return data
}

/** RF44/RF45: datas dentro da antecedência na data de referência ("aaaa-mm-dd"), com o comparativo. */
export async function buscarOportunidades(dataReferencia: string, lojaId: number | '') {
  const { data } = await api.get<Oportunidade[]>('/datas-comemorativas/oportunidades', {
    params: { data: dataReferencia, lojaId: lojaId || undefined },
  })
  return data
}

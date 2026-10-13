import type { ClienteDetalhe, ClienteEntrada, ClienteOpcao, ClienteResumo, TipoPessoa } from '../types/cliente'
import type { Pagina } from '../types/pagina'
import { api } from './cliente'

export interface FiltroClientes {
  /** Nome, razão social ou nome fantasia */
  nome?: string
  /** CPF ou CNPJ, com ou sem pontuação */
  documento?: string
  tipoPessoa?: TipoPessoa
  ativo?: boolean
  page: number
  size: number
}

export async function listarClientes(filtro: FiltroClientes) {
  const { data } = await api.get<Pagina<ClienteResumo>>('/clientes', { params: { ...filtro, sort: 'nome' } })
  return data
}

/**
 * Até 20 clientes ativos e não anonimizados cujo nome, razão social, nome fantasia, CPF ou CNPJ contém o texto.
 * tipoPessoa vazio = pessoas e empresas.
 */
export async function buscarClientesOpcoes(busca: string, tipoPessoa?: TipoPessoa) {
  const { data } = await api.get<ClienteOpcao[]>('/clientes/opcoes', { params: { busca, tipoPessoa } })
  return data
}

export async function buscarCliente(id: number) {
  const { data } = await api.get<ClienteDetalhe>(`/clientes/${id}`)
  return data
}

export async function criarCliente(cliente: ClienteEntrada) {
  const { data } = await api.post<ClienteDetalhe>('/clientes', cliente)
  return data
}

export async function editarCliente(id: number, cliente: ClienteEntrada) {
  const { data } = await api.put<ClienteDetalhe>(`/clientes/${id}`, cliente)
  return data
}

export async function alterarSituacaoCliente(id: number, ativo: boolean) {
  const { data } = await api.patch<ClienteDetalhe>(`/clientes/${id}/${ativo ? 'ativar' : 'desativar'}`)
  return data
}

export async function anonimizarCliente(id: number) {
  const { data } = await api.post<ClienteDetalhe>(`/clientes/${id}/anonimizar`)
  return data
}

/** dataHora no formato AAAA-MM-DDTHH:mm:ss; sem data = agora (o back preenche). */
export async function registrarConsentimento(id: number, dataHora: string | null) {
  const { data } = await api.post<ClienteDetalhe>(`/clientes/${id}/consentimentos`, { data: dataHora })
  return data
}

export async function revogarConsentimento(id: number, dataHora: string | null) {
  const { data } = await api.patch<ClienteDetalhe>(`/clientes/${id}/consentimentos/revogar`, { data: dataHora })
  return data
}

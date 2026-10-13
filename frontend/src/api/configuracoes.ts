import type { Configuracao, ConfiguracaoEntrada } from '../types/configuracao'
import { api } from './cliente'

export async function buscarConfiguracoes() {
  const { data } = await api.get<Configuracao>('/configuracoes')
  return data
}

export async function salvarConfiguracoes(configuracao: ConfiguracaoEntrada) {
  const { data } = await api.put<Configuracao>('/configuracoes', configuracao)
  return data
}

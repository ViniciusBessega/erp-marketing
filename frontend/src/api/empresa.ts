import type { Empresa, EmpresaDados, IdentidadeVisual, TermoProibido } from '../types/empresa'
import { api } from './cliente'

/** Devolve null enquanto a empresa ainda não foi cadastrada (o back responde 204). */
export async function buscarEmpresa() {
  const resposta = await api.get<Empresa>('/empresa')
  return resposta.status === 204 ? null : resposta.data
}

export async function salvarDadosEmpresa(dados: EmpresaDados) {
  const { data } = await api.put<Empresa>('/empresa', dados)
  return data
}

export async function salvarIdentidadeVisual(identidade: IdentidadeVisual) {
  const { data } = await api.put<Empresa>('/empresa/identidade-visual', identidade)
  return data
}

export async function adicionarTermoProibido(termo: string) {
  const { data } = await api.post<TermoProibido>('/empresa/termos-proibidos', { termo })
  return data
}

export async function removerTermoProibido(id: number) {
  await api.delete(`/empresa/termos-proibidos/${id}`)
}

/** O logo precisa do token, então não dá para usar a URL direto num <img>: baixamos como Blob. */
export async function buscarLogo() {
  const { data } = await api.get<Blob>('/empresa/logo', { responseType: 'blob' })
  return data
}

export async function enviarLogo(arquivo: File) {
  const formulario = new FormData()
  formulario.append('arquivo', arquivo)
  await api.put('/empresa/logo', formulario)
}

export async function removerLogo() {
  await api.delete('/empresa/logo')
}

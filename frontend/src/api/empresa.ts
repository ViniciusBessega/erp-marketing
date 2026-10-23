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

/** Qual logo: o principal ou o alternativo (o mesmo logo em outra cor). */
export type VarianteLogo = 'PRINCIPAL' | 'ALTERNATIVO'

function caminhoLogo(variante: VarianteLogo) {
  return variante === 'ALTERNATIVO' ? '/empresa/logo-alternativo' : '/empresa/logo'
}

/** O logo precisa do token, então não dá para usar a URL direto num <img>: baixamos como Blob. */
export async function buscarLogo(variante: VarianteLogo = 'PRINCIPAL') {
  const { data } = await api.get<Blob>(caminhoLogo(variante), { responseType: 'blob' })
  return data
}

export async function enviarLogo(arquivo: File, variante: VarianteLogo = 'PRINCIPAL') {
  const formulario = new FormData()
  formulario.append('arquivo', arquivo)
  await api.put(caminhoLogo(variante), formulario)
}

export async function removerLogo(variante: VarianteLogo = 'PRINCIPAL') {
  await api.delete(caminhoLogo(variante))
}

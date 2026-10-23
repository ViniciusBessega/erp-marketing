// Espelho dos DTOs do pacote empresa do back-end

export type TomVoz = 'FORMAL' | 'DESCONTRAIDO' | 'JOVEM' | 'TECNICO'
export type RedeSocial = 'INSTAGRAM' | 'FACEBOOK' | 'TIKTOK' | 'OUTRA'
export type PapelCor = 'PRIMARIA' | 'SECUNDARIA' | 'DESTAQUE'

export const TONS_VOZ: { valor: TomVoz; rotulo: string }[] = [
  { valor: 'FORMAL', rotulo: 'Formal' },
  { valor: 'DESCONTRAIDO', rotulo: 'Descontraído' },
  { valor: 'JOVEM', rotulo: 'Jovem' },
  { valor: 'TECNICO', rotulo: 'Técnico' },
]

export const REDES_SOCIAIS: { valor: RedeSocial; rotulo: string }[] = [
  { valor: 'INSTAGRAM', rotulo: 'Instagram' },
  { valor: 'FACEBOOK', rotulo: 'Facebook' },
  { valor: 'TIKTOK', rotulo: 'TikTok' },
  { valor: 'OUTRA', rotulo: 'Outra' },
]

export const PAPEIS_COR: { valor: PapelCor; rotulo: string }[] = [
  { valor: 'PRIMARIA', rotulo: 'Cor primária' },
  { valor: 'SECUNDARIA', rotulo: 'Cor secundária' },
  { valor: 'DESTAQUE', rotulo: 'Cor de destaque' },
]

// Instagram, Facebook e TikTok: só o perfil (@usuario), o back monta o link. OUTRA: link completo.
export interface RedeSocialEntrada {
  rede: RedeSocial
  endereco: string
}

export interface RedeSocialEmpresa extends RedeSocialEntrada {
  link: string
}

export interface CorMarca {
  papel: PapelCor
  hex: string
}

export interface TermoProibido {
  id: number
  termo: string
}

export interface Empresa {
  nome: string
  segmento: string | null
  descricao: string | null
  publicoAlvo: string | null
  slogan: string | null
  tomVoz: TomVoz | null
  tomVozDescricao: string | null
  possuiLogo: boolean
  /** Tem o logo em outra cor (para trocar na imagem da campanha) */
  possuiLogoAlternativo: boolean
  redesSociais: RedeSocialEmpresa[]
  cores: CorMarca[]
  termosProibidos: TermoProibido[]
}

export interface EmpresaDados {
  nome: string
  segmento: string
  descricao: string
  publicoAlvo: string
  redesSociais: RedeSocialEntrada[]
}

export interface IdentidadeVisual {
  slogan: string
  tomVoz: TomVoz | null
  tomVozDescricao: string
  cores: CorMarca[]
}

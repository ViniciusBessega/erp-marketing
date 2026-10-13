// Espelho dos DTOs do pacote loja do back-end

export type TipoLoja = 'FISICA' | 'ONLINE' | 'MISTA'

export const TIPOS_LOJA: { valor: TipoLoja; rotulo: string }[] = [
  { valor: 'FISICA', rotulo: 'Só física' },
  { valor: 'ONLINE', rotulo: 'Só online' },
  { valor: 'MISTA', rotulo: 'Física e online (mista)' },
]

export const UFS = [
  'AC', 'AL', 'AP', 'AM', 'BA', 'CE', 'DF', 'ES', 'GO', 'MA', 'MT', 'MS', 'MG', 'PA',
  'PB', 'PR', 'PE', 'PI', 'RJ', 'RN', 'RS', 'RO', 'RR', 'SC', 'SP', 'SE', 'TO',
]

export interface Plataforma {
  id: number
  nome: string
  link: string
  ativo: boolean
}

export interface Loja {
  id: number
  nome: string
  tipo: TipoLoja
  cep: string | null
  logradouro: string | null
  numero: string | null
  complemento: string | null
  bairro: string | null
  cidade: string | null
  uf: string | null
  horarioFuncionamento: string | null
  ativo: boolean
  plataformas: Plataforma[]
}

export interface LojaResumo {
  id: number
  nome: string
  tipo: TipoLoja
  ativo: boolean
}

export interface LojaEntrada {
  nome: string
  tipo: TipoLoja
  cep: string
  logradouro: string
  numero: string
  complemento: string
  bairro: string
  cidade: string
  uf: string
  horarioFuncionamento: string
  /** Plataformas que devem ficar ativas (id nulo = nova) */
  plataformas: { id: number | null; nome: string; link: string }[]
}

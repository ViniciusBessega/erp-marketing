// Espelho dos DTOs do pacote cliente do back-end

export type TipoPessoa = 'FISICA' | 'JURIDICA'

export const TIPOS_PESSOA: { valor: TipoPessoa; rotulo: string }[] = [
  { valor: 'FISICA', rotulo: 'Pessoa física' },
  { valor: 'JURIDICA', rotulo: 'Empresa' },
]

export type Genero = 'FEMININO' | 'MASCULINO' | 'OUTRO' | 'NAO_INFORMADO'

export const GENEROS: { valor: Genero; rotulo: string }[] = [
  { valor: 'FEMININO', rotulo: 'Feminino' },
  { valor: 'MASCULINO', rotulo: 'Masculino' },
  { valor: 'OUTRO', rotulo: 'Outro' },
  { valor: 'NAO_INFORMADO', rotulo: 'Prefiro não informar' },
]

/** Para empresa, "nome" é a razão social. */
export interface ClienteResumo {
  id: number
  tipoPessoa: TipoPessoa
  nome: string
  nomeFantasia: string | null
  cpf: string | null
  cnpj: string | null
  email: string | null
  telefone: string | null
  cidade: string | null
  uf: string | null
  ativo: boolean
  anonimizado: boolean
  consentimentoAtivo: boolean
}

/** Cliente para os campos de busca (só ativos e não anonimizados) */
export interface ClienteOpcao {
  id: number
  tipoPessoa: TipoPessoa
  nome: string
  nomeFantasia: string | null
  cpf: string | null
  cnpj: string | null
}

export interface Consentimento {
  id: number
  dataAceite: string
  dataRevogacao: string | null
  registradoPorNome: string
  ativo: boolean
}

export interface ClienteDetalhe {
  id: number
  tipoPessoa: TipoPessoa
  nome: string
  nomeFantasia: string | null
  cpf: string | null
  cnpj: string | null
  inscricaoEstadual: string | null
  email: string | null
  telefone: string | null
  dataNascimento: string | null
  genero: Genero | null
  cidade: string | null
  uf: string | null
  pais: string | null
  ativo: boolean
  anonimizado: boolean
  anonimizadoEm: string | null
  criadoEm: string
  consentimentoAtivo: boolean
  consentimentos: Consentimento[]
}

export interface ClienteEntrada {
  tipoPessoa: TipoPessoa
  /** Nome da pessoa ou razão social da empresa */
  nome: string
  cpf: string
  cnpj: string
  inscricaoEstadual: string
  nomeFantasia: string
  email: string
  telefone: string
  /** AAAA-MM-DD */
  dataNascimento: string | null
  genero: Genero | null
  cidade: string
  uf: string
  pais: string
}

/** "52998224725" → "529.982.247-25" */
export function formatarCpf(cpf: string | null | undefined) {
  return cpf ? cpf.replace(/^(\d{3})(\d{3})(\d{3})(\d{2})$/, '$1.$2.$3-$4') : ''
}

/** "11222333000181" → "11.222.333/0001-81". Funciona também com o CNPJ alfanumérico (letras nos 12 primeiros). */
export function formatarCnpj(cnpj: string | null | undefined) {
  return cnpj ? cnpj.replace(/^(\w{2})(\w{3})(\w{3})(\w{4})(\d{2})$/, '$1.$2.$3/$4-$5') : ''
}

/** CPF ou CNPJ formatado, conforme o tipo do cliente. */
export function formatarDocumento(c: { tipoPessoa: TipoPessoa; cpf: string | null; cnpj: string | null }) {
  return c.tipoPessoa === 'JURIDICA' ? formatarCnpj(c.cnpj) : formatarCpf(c.cpf)
}

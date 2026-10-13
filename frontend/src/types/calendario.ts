// Espelho dos DTOs do pacote calendario (e do comparativo do pacote analise) do back-end

export type TipoRegra = 'FIXA' | 'N_ESIMO_DIA_SEMANA' | 'PASCOA' | 'CARNAVAL' | 'BLACK_FRIDAY'

export const TIPOS_REGRA: { valor: TipoRegra; rotulo: string }[] = [
  { valor: 'FIXA', rotulo: 'Data fixa (mesmo dia todo ano)' },
  { valor: 'N_ESIMO_DIA_SEMANA', rotulo: 'Dia da semana do mês (ex.: 2º domingo de maio)' },
  { valor: 'PASCOA', rotulo: 'Páscoa (calculada)' },
  { valor: 'CARNAVAL', rotulo: 'Carnaval (calculado)' },
  { valor: 'BLACK_FRIDAY', rotulo: 'Black Friday (calculada)' },
]

export const MESES = [
  'Janeiro', 'Fevereiro', 'Março', 'Abril', 'Maio', 'Junho',
  'Julho', 'Agosto', 'Setembro', 'Outubro', 'Novembro', 'Dezembro',
]

/** Posição = valor ISO − 1 (1 = segunda ... 7 = domingo, igual ao back). */
export const DIAS_SEMANA = ['Segunda-feira', 'Terça-feira', 'Quarta-feira', 'Quinta-feira', 'Sexta-feira', 'Sábado', 'Domingo']

export const ORDENS_SEMANA = [
  { valor: 1, rotulo: '1º (primeiro)' },
  { valor: 2, rotulo: '2º (segundo)' },
  { valor: 3, rotulo: '3º (terceiro)' },
  { valor: 4, rotulo: '4º (quarto)' },
  { valor: 5, rotulo: 'Último' },
]

export interface DataComemorativa {
  id: number
  nome: string
  tipoRegra: TipoRegra
  dia: number | null
  mes: number | null
  ordemSemana: number | null
  diaSemana: number | null
  antecedenciaDias: number
  /** Pré-carregada pelo sistema: só a antecedência pode mudar */
  padraoSistema: boolean
  ativo: boolean
  descricaoRegra: string
  proximaOcorrencia: string
}

export interface DataComemorativaEntrada {
  nome: string
  tipoRegra: TipoRegra
  dia?: number
  mes?: number
  ordemSemana?: number
  diaSemana?: number
  antecedenciaDias: number
}

/** Uma data comemorativa num ano (RF43). */
export interface Ocorrencia {
  dataComemorativaId: number
  nome: string
  tipoRegra: TipoRegra
  descricaoRegra: string
  data: string
  /** data − antecedência: a partir desse dia a data vira oportunidade */
  inicioCampanha: string
  antecedenciaDias: number
  /** dias da data de referência até a ocorrência (negativo se já passou) */
  diasAte: number
}

/** Uma categoria no comparativo do RF45. Variação nula = sem base de comparação. */
export interface ComparativoCategoria {
  categoriaId: number
  categoria: string
  quantidadeJanela: number
  receitaJanela: number
  quantidadeBase: number
  receitaBase: number
  quantidadeEsperada: number
  receitaEsperada: number
  variacaoQuantidade: number | null
  variacaoReceita: number | null
}

export interface ComparativoData {
  dataAnoAnterior: string
  janelaInicio: string
  janelaFim: string
  baseInicio: string
  baseFim: string
  primeiraVenda: string | null
  /** A empresa ainda não tinha vendas registradas no início da janela (RN23) */
  semHistorico: boolean
  categorias: ComparativoCategoria[]
}

export interface Oportunidade {
  ocorrencia: Ocorrencia
  comparativo: ComparativoData
}

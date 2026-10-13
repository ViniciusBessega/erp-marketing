// Espelho dos DTOs do pacote analise do back-end
import type { Dayjs } from 'dayjs'
import type { CanalVenda } from './venda'

/** Filtros das telas de análise, como ficam no estado do React (datas como objetos dayjs). */
export interface FiltroAnalise {
  dataInicio: Dayjs | null
  dataFim: Dayjs | null
  lojaId: number | ''
  canal: CanalVenda | ''
}

/** Filtro inicial: tudo vazio, e o back usa os últimos 12 meses. */
export const FILTRO_VAZIO: FiltroAnalise = { dataInicio: null, dataFim: null, lojaId: '', canal: '' }

/** Uma linha de agrupamento (mês, dia da semana, hora, forma de pagamento, gênero, faixa, cidade). */
export interface Indicador {
  chave: string
  rotulo: string
  vendas: number
  quantidade: number
  receita: number
}

export interface ResumoVendas {
  vendas: number
  quantidade: number
  receita: number
  ticketMedio: number
}

export interface RankingItem {
  id: number
  nome: string
  quantidade: number
  receita: number
}

export interface DesempenhoLojaCanal {
  lojaId: number
  lojaNome: string
  canal: CanalVenda
  vendas: number
  receita: number
  ticketMedio: number
}

/** RF39: lojaId e canal nulos = linha com a soma de todas as lojas. */
export interface PercentualIdentificadas {
  lojaId: number | null
  lojaNome: string
  canal: CanalVenda | null
  vendas: number
  identificadasDemografico: number
  identificadasCidade: number
  percentualDemografico: number
  percentualCidade: number
}

export interface CruzamentoPerfil {
  perfil: string
  perfilRotulo: string
  itemId: number
  itemNome: string
  quantidade: number
  receita: number
}

export interface AnaliseVendas {
  dataInicio: string
  dataFim: string
  resumo: ResumoVendas
  produtos: RankingItem[]
  categorias: RankingItem[]
  meses: Indicador[]
  diasSemana: Indicador[]
  horas: Indicador[]
  formasPagamento: Indicador[]
  lojasCanais: DesempenhoLojaCanal[]
}

export interface AnaliseClientes {
  dataInicio: string
  dataFim: string
  vendasDemografico: number
  vendasCidade: number
  generos: Indicador[]
  faixasEtarias: Indicador[]
  cidades: Indicador[]
  generoPorCategoria: CruzamentoPerfil[]
  generoPorProduto: CruzamentoPerfil[]
  faixaPorCategoria: CruzamentoPerfil[]
  faixaPorProduto: CruzamentoPerfil[]
  cidadePorCategoria: CruzamentoPerfil[]
  cidadePorProduto: CruzamentoPerfil[]
  identificacao: PercentualIdentificadas[]
  identificacaoGeral: PercentualIdentificadas
}

export interface Dashboard {
  dataInicio: string
  dataFim: string
  resumo: ResumoVendas
  identificacao: PercentualIdentificadas
  meses: Indicador[]
  topProdutos: RankingItem[]
  topCategorias: RankingItem[]
  lojasCanais: DesempenhoLojaCanal[]
  produtosAbaixoDoMinimo: number
  produtosParados: number
  minimoVendasAnalise: number
  baixaConfianca: boolean
}

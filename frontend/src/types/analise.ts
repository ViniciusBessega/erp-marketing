// Espelho dos DTOs do pacote analise do back-end
import type { Dayjs } from 'dayjs'
import type { CanalVenda, StatusVenda } from './venda'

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

/** Vendas de um produto no período (só concluídas): totais, uma linha por loja e um ponto por mês. */
export interface VendasProduto {
  produtoId: number
  produtoNome: string
  dataInicio: string
  dataFim: string
  resumo: {
    vendas: number
    quantidade: number
    receita: number
    /** Receita ÷ unidades: o preço médio praticado, já com os descontos */
    precoMedio: number
  }
  lojas: VendasProdutoLoja[]
  meses: Indicador[]
}

export interface VendasProdutoLoja {
  lojaId: number
  lojaNome: string
  vendas: number
  quantidade: number
  receita: number
  ultimaVenda: string
  /** Saldo atual na loja; null se a loja não tem estoque do produto */
  saldo: number | null
}

/** Uma linha do histórico: o item da venda, com data, loja, canal e situação da venda. */
export interface ItemVendido {
  itemId: number
  vendaId: number
  dataHora: string
  lojaId: number
  lojaNome: string
  canal: CanalVenda
  status: StatusVenda
  quantidade: number
  precoUnitario: number
  desconto: number
  total: number
}

/** Texto que identifica o filtro (para usar como "key" de um componente que deve recomeçar quando ele muda). */
export function chaveFiltro(filtro: FiltroAnalise) {
  return [filtro.dataInicio?.format('YYYY-MM-DD'), filtro.dataFim?.format('YYYY-MM-DD'), filtro.lojaId, filtro.canal].join('|')
}

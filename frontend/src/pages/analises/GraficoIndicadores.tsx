import { Box, Typography } from '@mui/material'
import { BarChart } from '@mui/x-charts/BarChart'
import type { Indicador } from '../../types/analise'
import { formatarMoeda, formatarNumero } from '../../utils/formato'

/** Qual número do indicador o gráfico mostra. */
export type Medida = 'vendas' | 'quantidade' | 'receita'

const ROTULO_MEDIDA: Record<Medida, string> = {
  vendas: 'Vendas',
  quantidade: 'Unidades',
  receita: 'Receita',
}

interface Props {
  titulo: string
  dados: Indicador[]
  medida: Medida
  /** Barras deitadas: melhor para rótulos longos, como nomes de cidades. */
  horizontal?: boolean
  altura?: number
}

/**
 * Gráfico de barras de uma lista de indicadores (meses, dias da semana, horas, faixas...).
 * O BarChart recebe os rótulos no eixo de categorias ("band") e os números em "series".
 */
export function GraficoIndicadores({ titulo, dados, medida, horizontal = false, altura = 280 }: Props) {
  const formatar = (v: number | null) => (medida === 'receita' ? formatarMoeda(v) : formatarNumero(v))
  // .map cria um array novo: aqui, só os rótulos e só os números, na mesma ordem
  const rotulos = dados.map((d) => d.rotulo)
  const valores = dados.map((d) => d[medida])
  const eixoCategorias = [{ scaleType: 'band' as const, data: rotulos }]

  return (
    <Box>
      <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
        {titulo}
      </Typography>
      <BarChart
        height={altura}
        layout={horizontal ? 'horizontal' : 'vertical'}
        // No gráfico deitado as categorias vão no eixo Y; no em pé, no eixo X
        xAxis={horizontal ? undefined : eixoCategorias}
        yAxis={horizontal ? [{ ...eixoCategorias[0], width: 140 }] : [{ width: 70, valueFormatter: formatar }]}
        series={[{ data: valores, label: ROTULO_MEDIDA[medida], valueFormatter: formatar }]}
        hideLegend
      />
    </Box>
  )
}

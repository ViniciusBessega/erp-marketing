import { Alert, Box, Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material'
import { BarChart } from '@mui/x-charts/BarChart'
import type { ComparativoData } from '../../types/calendario'
import { formatarData, formatarMoeda, formatarNumero, formatarPercentual } from '../../utils/formato'

/** Quantas categorias entram no gráfico (a tabela mostra todas). */
const LIMITE_GRAFICO = 8

interface Props {
  comparativo: ComparativoData
}

/**
 * RF45: vendas por categoria na mesma data do ano anterior, comparadas com o esperado pela média dos 12 meses
 * anteriores. Componente só de exibição: recebe os dados prontos pela prop "comparativo".
 */
export function ComparativoCategorias({ comparativo }: Props) {
  if (comparativo.semHistorico) {
    return (
      <Alert severity="info">
        Não há dados próprios da empresa para esta data no ano anterior
        {comparativo.primeiraVenda
          ? ` (a primeira venda registrada é de ${formatarData(comparativo.primeiraVenda)}).`
          : ' (ainda não há vendas registradas).'}{' '}
        A sugestão da campanha vai usar só o conhecimento de marketing da IA.
      </Alert>
    )
  }

  const periodo = (
    <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
      Vendas de {formatarData(comparativo.janelaInicio)} a {formatarData(comparativo.janelaFim)}, comparadas com o
      esperado pela média de {formatarData(comparativo.baseInicio)} a {formatarData(comparativo.baseFim)}.
    </Typography>
  )

  if (comparativo.categorias.length === 0) {
    return (
      <>
        {periodo}
        <Alert severity="info">Nenhuma venda nesse período.</Alert>
      </>
    )
  }

  const noGrafico = comparativo.categorias.slice(0, LIMITE_GRAFICO)

  return (
    <>
      {periodo}
      <BarChart
        height={60 + noGrafico.length * 40}
        layout="horizontal"
        yAxis={[{ scaleType: 'band', data: noGrafico.map((c) => c.categoria), width: 180 }]}
        series={[
          { data: noGrafico.map((c) => c.quantidadeJanela), label: 'Vendidas na data', valueFormatter: formatarNumero },
          { data: noGrafico.map((c) => c.quantidadeEsperada), label: 'Esperado', valueFormatter: formatarNumero },
        ]}
      />
      <Box sx={{ overflowX: 'auto' }}>
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Categoria</TableCell>
              <TableCell align="right">Unidades na data</TableCell>
              <TableCell align="right">Esperado</TableCell>
              <TableCell align="right">Variação</TableCell>
              <TableCell align="right">Receita na data</TableCell>
              <TableCell align="right">Receita esperada</TableCell>
              <TableCell align="right">Variação</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {comparativo.categorias.map((c) => (
              <TableRow key={c.categoriaId}>
                <TableCell>{c.categoria}</TableCell>
                <TableCell align="right">{formatarNumero(c.quantidadeJanela)}</TableCell>
                <TableCell align="right">{formatarNumero(c.quantidadeEsperada)}</TableCell>
                <TableCell align="right">
                  <Variacao valor={c.variacaoQuantidade} />
                </TableCell>
                <TableCell align="right">{formatarMoeda(c.receitaJanela)}</TableCell>
                <TableCell align="right">{formatarMoeda(c.receitaEsperada)}</TableCell>
                <TableCell align="right">
                  <Variacao valor={c.variacaoReceita} />
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </Box>
    </>
  )
}

/** Variação em verde (acima do esperado) ou vermelho (abaixo); nula quando a categoria não vendeu na base. */
function Variacao({ valor }: { valor: number | null }) {
  if (valor === null) {
    return (
      <Typography variant="body2" color="text.secondary" sx={{ fontStyle: 'italic' }}>
        sem base de comparação
      </Typography>
    )
  }
  const cor = valor > 0 ? 'success.main' : valor < 0 ? 'error.main' : 'text.primary'
  return (
    <Typography variant="body2" sx={{ color: cor, fontWeight: 600 }}>
      {valor > 0 ? '+' : ''}
      {formatarPercentual(valor)}
    </Typography>
  )
}

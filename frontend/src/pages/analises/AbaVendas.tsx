import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Alert, Box, Grid, LinearProgress, Stack, Typography } from '@mui/material'
import { PieChart } from '@mui/x-charts/PieChart'
import { buscarAnaliseVendas } from '../../api/analises'
import { mensagemDeErro } from '../../api/erros'
import type { FiltroAnalise } from '../../types/analise'
import { formatarMoeda, formatarNumero } from '../../utils/formato'
import { CartaoIndicador } from './CartaoIndicador'
import { GraficoIndicadores } from './GraficoIndicadores'
import { TabelaLojasCanais, TabelaRanking } from './TabelasAnalise'

/** RF37 — "o quê e quando": todas as vendas válidas do período, inclusive as sem cliente. */
export function AbaVendas({ filtro }: { filtro: FiltroAnalise }) {
  const { data, isFetching, error } = useQuery({
    queryKey: ['analises', 'vendas', filtro],
    queryFn: () => buscarAnaliseVendas(filtro),
    placeholderData: keepPreviousData,
  })

  // Pizza só com as formas de pagamento usadas (fatias de zero não aparecem)
  const fatias = (data?.formasPagamento ?? [])
    .filter((f) => f.vendas > 0)
    .map((f) => ({ id: f.chave, label: f.rotulo, value: f.vendas }))

  return (
    <Stack spacing={3}>
      <Box sx={{ height: 4 }}>{isFetching && <LinearProgress />}</Box>
      {error && <Alert severity="error">{mensagemDeErro(error)}</Alert>}

      {data && (
        <>
          <Grid container spacing={2}>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Vendas" valor={formatarNumero(data.resumo.vendas)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Unidades vendidas" valor={formatarNumero(data.resumo.quantidade)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Receita" valor={formatarMoeda(data.resumo.receita)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Ticket médio" valor={formatarMoeda(data.resumo.ticketMedio)} />
            </Grid>
          </Grid>

          <GraficoIndicadores titulo="Receita por mês (sazonalidade)" dados={data.meses} medida="receita" />

          <Grid container spacing={3}>
            <Grid size={{ xs: 12, md: 6 }}>
              <GraficoIndicadores titulo="Vendas por dia da semana" dados={data.diasSemana} medida="vendas" />
            </Grid>
            <Grid size={{ xs: 12, md: 6 }}>
              <GraficoIndicadores titulo="Vendas por horário" dados={data.horas} medida="vendas" />
            </Grid>
          </Grid>

          <Grid container spacing={3}>
            <Grid size={{ xs: 12, md: 6 }}>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Produtos mais vendidos
              </Typography>
              <TabelaRanking itens={data.produtos} rotuloItem="Produto" />
            </Grid>
            <Grid size={{ xs: 12, md: 6 }}>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Categorias mais vendidas
              </Typography>
              <TabelaRanking itens={data.categorias} rotuloItem="Categoria" />
            </Grid>
          </Grid>

          <Grid container spacing={3}>
            <Grid size={{ xs: 12, md: 5 }}>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Formas de pagamento (nº de vendas)
              </Typography>
              {fatias.length === 0 ? (
                <Typography color="text.secondary">Nenhuma venda no período.</Typography>
              ) : (
                <PieChart height={240} series={[{ data: fatias, innerRadius: 40, paddingAngle: 1 }]} />
              )}
            </Grid>
            <Grid size={{ xs: 12, md: 7 }}>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Desempenho por loja e canal
              </Typography>
              <TabelaLojasCanais linhas={data.lojasCanais} />
            </Grid>
          </Grid>
        </>
      )}
    </Stack>
  )
}

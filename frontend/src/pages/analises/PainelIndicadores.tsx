import { useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Alert, Box, Button, Grid, LinearProgress, Link, Paper, Stack, Typography } from '@mui/material'
import { LineChart } from '@mui/x-charts/LineChart'
import InsightsIcon from '@mui/icons-material/Insights'
import { buscarDashboard } from '../../api/analises'
import { mensagemDeErro } from '../../api/erros'
import { FILTRO_VAZIO, type FiltroAnalise } from '../../types/analise'
import { formatarData, formatarMoeda, formatarNumero, formatarPercentual } from '../../utils/formato'
import { CartaoIndicador } from './CartaoIndicador'
import { FiltrosAnalise } from './FiltrosAnalise'
import { TabelaLojasCanais, TabelaRanking } from './TabelasAnalise'

/** RF40: painel com os principais indicadores, mostrado na tela inicial do Administrador. */
export function PainelIndicadores() {
  // Estado local do filtro: quando muda, o React desenha o painel de novo e a queryKey abaixo muda junto
  const [filtro, setFiltro] = useState<FiltroAnalise>(FILTRO_VAZIO)

  // O filtro faz parte da queryKey: cada combinação de filtros tem seu próprio cache e, ao trocar o filtro,
  // o TanStack Query busca de novo sozinho. keepPreviousData mantém os números antigos na tela enquanto carrega.
  const { data, isFetching, error } = useQuery({
    queryKey: ['analises', 'dashboard', filtro],
    queryFn: () => buscarDashboard(filtro),
    placeholderData: keepPreviousData,
  })

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2, justifyContent: 'space-between' }}>
        <Box>
          <Typography variant="h6">Painel de vendas</Typography>
          {data && (
            <Typography variant="body2" color="text.secondary">
              De {formatarData(data.dataInicio)} até {formatarData(data.dataFim)}. Vendas canceladas não entram.
            </Typography>
          )}
        </Box>
        <Button variant="outlined" startIcon={<InsightsIcon />} component={RouterLink} to="/analises">
          Ver análises completas
        </Button>
      </Stack>

      <FiltrosAnalise valor={filtro} onChange={setFiltro} mostrarCanal={false} />
      {/* Barra fina de progresso no lugar de um "carregando" que apagaria os números da tela */}
      <Box sx={{ height: 4, my: 2 }}>{isFetching && <LinearProgress />}</Box>

      {error && <Alert severity="error">{mensagemDeErro(error)}</Alert>}

      {data && (
        <Stack spacing={3}>
          {data.baixaConfianca && (
            <Alert severity="warning">
              Poucas vendas no período ({formatarNumero(data.resumo.vendas)}; o mínimo para uma análise confiável é{' '}
              {formatarNumero(data.minimoVendasAnalise)}). Use os números com cuidado ou aumente o período.
            </Alert>
          )}

          {/* Grid do MUI: 12 colunas; size={{ xs: 12, sm: 6, md: 3 }} = 1 cartão por linha no celular, 4 no computador */}
          <Grid container spacing={2}>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador
                titulo="Vendas"
                valor={formatarNumero(data.resumo.vendas)}
                detalhe={`${formatarNumero(data.resumo.quantidade)} unidades`}
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Receita" valor={formatarMoeda(data.resumo.receita)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Ticket médio" valor={formatarMoeda(data.resumo.ticketMedio)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador
                titulo="Vendas com cliente identificado"
                valor={formatarPercentual(data.identificacao.percentualDemografico)}
                detalhe={`para gênero e idade · ${formatarPercentual(data.identificacao.percentualCidade)} para cidade`}
              />
            </Grid>
          </Grid>

          <Box>
            <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
              Receita por mês
            </Typography>
            <LineChart
              height={260}
              xAxis={[{ scaleType: 'point', data: data.meses.map((m) => m.rotulo) }]}
              yAxis={[{ width: 90, valueFormatter: (v: number | null) => formatarMoeda(v) }]}
              series={[
                { data: data.meses.map((m) => m.receita), label: 'Receita', area: true, valueFormatter: formatarMoeda },
              ]}
              hideLegend
            />
          </Box>

          <Grid container spacing={3}>
            <Grid size={{ xs: 12, md: 6 }}>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Produtos mais vendidos
              </Typography>
              <TabelaRanking itens={data.topProdutos} rotuloItem="Produto" />
            </Grid>
            <Grid size={{ xs: 12, md: 6 }}>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Categorias mais vendidas
              </Typography>
              <TabelaRanking itens={data.topCategorias} rotuloItem="Categoria" />
            </Grid>
          </Grid>

          <Box>
            <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
              Desempenho por loja e canal
            </Typography>
            <TabelaLojasCanais linhas={data.lojasCanais} />
          </Box>

          {/* Só aparece se houver produto parado (o "!!" transforma o número em true/false).
              O alerta de estoque mínimo já aparece no topo da tela inicial, por isso não se repete aqui. */}
          {!!data.produtosParados && (
            <Alert severity="info">
              {data.produtosParados === 1
                ? '1 produto está parado (com saldo e sem vender há muito tempo). '
                : `${data.produtosParados} produtos estão parados (com saldo e sem vender há muito tempo). `}
              <Link component={RouterLink} to="/produtos-parados">
                Ver produtos parados
              </Link>
            </Alert>
          )}
        </Stack>
      )}
    </Paper>
  )
}

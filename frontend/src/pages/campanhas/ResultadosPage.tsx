import { useState } from 'react'
import { Link as RouterLink, useNavigate } from 'react-router'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { Dayjs } from 'dayjs'
import { DataGrid, type GridColDef } from '@mui/x-data-grid'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'
import { BarChart } from '@mui/x-charts/BarChart'
import {
  Alert,
  Box,
  Button,
  Chip,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  ToggleButton,
  ToggleButtonGroup,
  Tooltip,
  Typography,
} from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import { buscarComparativoResultados } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { SeletorLoja } from '../../components/SeletorLoja'
import { Variacao } from '../../components/Variacao'
import {
  ROTULO_CANAL_ALVO,
  ROTULO_FORMATO,
  ROTULO_REDE,
  type CanalAlvo,
  type ComparativoResultados,
  type FormatoCampanha,
  type GrupoComparativo,
  type LinhaComparativo,
  type RedeSocialCampanha,
} from '../../types/campanha'
import { formatarDataHora, formatarMoeda, formatarNumero } from '../../utils/formato'
import { AvisosResultado } from './SecaoResultado'

type Agrupamento = 'produto' | 'categoria' | 'rede' | 'formato' | 'canal'

/** Cada agrupamento: o rótulo do botão, a lista do comparativo e como mostrar o nome do grupo. */
const AGRUPAMENTOS: Record<
  Agrupamento,
  { rotulo: string; grupos: (c: ComparativoResultados) => GrupoComparativo[]; nome: (n: string) => string }
> = {
  produto: { rotulo: 'Produto', grupos: (c) => c.porProduto, nome: (n) => n },
  categoria: { rotulo: 'Categoria', grupos: (c) => c.porCategoria, nome: (n) => n },
  rede: { rotulo: 'Rede social', grupos: (c) => c.porRede, nome: (n) => ROTULO_REDE[n as RedeSocialCampanha] },
  formato: { rotulo: 'Formato', grupos: (c) => c.porFormato, nome: (n) => ROTULO_FORMATO[n as FormatoCampanha] },
  canal: { rotulo: 'Canal-alvo', grupos: (c) => c.porCanal, nome: (n) => ROTULO_CANAL_ALVO[n as CanalAlvo] },
}

/** Quantos grupos entram no gráfico (a tabela mostra todos). */
const LIMITE_GRAFICO = 8

/**
 * RF61: comparativo do resultado de todas as campanhas publicadas, por produto, categoria, rede social, formato e
 * canal-alvo. Cada campanha compara as vendas do produto nos N dias antes e depois da publicação (RF60).
 */
export function ResultadosPage() {
  const navigate = useNavigate()
  // Filtros: cada um é um estado; quando muda, a queryKey muda e o TanStack Query busca de novo
  const [lojaId, setLojaId] = useState<number | ''>('')
  const [dataInicio, setDataInicio] = useState<Dayjs | null>(null)
  const [dataFim, setDataFim] = useState<Dayjs | null>(null)
  const [agrupamento, setAgrupamento] = useState<Agrupamento>('produto')

  const filtro = {
    lojaId: lojaId || undefined,
    dataInicio: dataInicio?.isValid() ? dataInicio.format('YYYY-MM-DD') : undefined,
    dataFim: dataFim?.isValid() ? dataFim.format('YYYY-MM-DD') : undefined,
  }
  const { data, isFetching, error } = useQuery({
    queryKey: ['resultados-campanhas', filtro],
    queryFn: () => buscarComparativoResultados(filtro),
    placeholderData: keepPreviousData,
  })

  const config = AGRUPAMENTOS[agrupamento]
  const grupos = data ? config.grupos(data) : []
  const noGrafico = grupos.slice(0, LIMITE_GRAFICO)

  const colunas: GridColDef<LinhaComparativo>[] = [
    { field: 'campanhaId', headerName: 'Nº', width: 70 },
    { field: 'publicadaEm', headerName: 'Publicada em', width: 150, valueFormatter: (v: string) => formatarDataHora(v) },
    { field: 'produtoNome', headerName: 'Produto', flex: 1, minWidth: 160 },
    { field: 'categoriaNome', headerName: 'Categoria', width: 140 },
    { field: 'lojaNome', headerName: 'Loja', width: 140 },
    {
      field: 'redeSocial',
      headerName: 'Rede e formato',
      width: 170,
      valueGetter: (_, row) => `${ROTULO_REDE[row.redeSocial]} · ${row.formato === 'FEED' ? 'Feed' : 'Stories'}`,
    },
    { field: 'canalAlvo', headerName: 'Canal-alvo', width: 140, valueGetter: (_, row) => ROTULO_CANAL_ALVO[row.canalAlvo] },
    {
      field: 'unidades',
      headerName: 'Unidades',
      width: 110,
      align: 'right',
      headerAlign: 'right',
      valueGetter: (_, row) => `${row.resultado.qtdAntes} → ${row.resultado.qtdDepois}`,
    },
    {
      field: 'variacaoQuantidade',
      headerName: 'Var. unidades',
      width: 120,
      align: 'right',
      headerAlign: 'right',
      valueGetter: (_, row) => row.resultado.variacaoQuantidade,
      renderCell: ({ row }) => <Variacao valor={row.resultado.variacaoQuantidade} textoSemBase="sem vendas antes" />,
    },
    {
      field: 'variacaoReceita',
      headerName: 'Var. receita',
      width: 120,
      align: 'right',
      headerAlign: 'right',
      valueGetter: (_, row) => row.resultado.variacaoReceita,
      renderCell: ({ row }) => <Variacao valor={row.resultado.variacaoReceita} textoSemBase="sem vendas antes" />,
    },
    {
      field: 'noCanalAlvo',
      headerName: 'Depois, no canal-alvo',
      width: 160,
      align: 'right',
      headerAlign: 'right',
      sortable: false,
      valueGetter: (_, row) => `${noCanalAlvo(row)} de ${row.resultado.qtdDepois}`,
    },
    {
      field: 'avisos',
      headerName: 'Avisos',
      width: 100,
      sortable: false,
      renderCell: ({ row }) =>
        row.resultado.avisos.length > 0 ? (
          // Tooltip mostra o texto dos avisos ao passar o mouse
          <Tooltip title={row.resultado.avisos.join(' • ')}>
            <Chip size="small" color="warning" variant="outlined" label={row.resultado.avisos.length} />
          </Tooltip>
        ) : null,
    },
  ]

  return (
    <Paper sx={{ p: 3 }}>
      <Button component={RouterLink} to="/campanhas" startIcon={<ArrowBackIcon />} sx={{ mb: 1 }}>
        Campanhas
      </Button>
      <Typography variant="h5">Resultados das campanhas</Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        Vendas do produto principal na loja nos dias antes e depois de cada publicação, somadas por grupo.
      </Typography>

      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
        <SeletorLoja label="Loja" size="small" sx={{ minWidth: 200 }} rotuloVazio="Todas" value={lojaId} onChange={setLojaId} />
        <DatePicker
          label="Publicadas desde"
          value={dataInicio}
          onChange={setDataInicio}
          slotProps={{ textField: { size: 'small' }, field: { clearable: true } }}
        />
        <DatePicker
          label="Publicadas até"
          value={dataFim}
          onChange={setDataFim}
          slotProps={{ textField: { size: 'small' }, field: { clearable: true } }}
        />
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{mensagemDeErro(error)}</Alert>}
      {data && data.aguardando > 0 && (
        <Alert severity="info" sx={{ mb: 2 }}>
          {data.aguardando === 1
            ? '1 campanha publicada ainda está dentro da janela de medição e não entra nesta comparação.'
            : `${data.aguardando} campanhas publicadas ainda estão dentro da janela de medição e não entram nesta comparação.`}
        </Alert>
      )}
      {data && data.campanhas.length === 0 && (
        <Alert severity="info" sx={{ mb: 2 }}>
          Nenhuma campanha publicada com resultado medido{lojaId || dataInicio || dataFim ? ' nesses filtros' : ''}.
        </Alert>
      )}

      {data && data.campanhas.length > 0 && (
        <>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { sm: 'center' }, mb: 1 }}>
            <Typography variant="subtitle1">Agrupar por</Typography>
            {/* exclusive: só um botão fica marcado; ao clicar no já marcado chega null, que ignoramos */}
            <ToggleButtonGroup
              size="small"
              exclusive
              value={agrupamento}
              onChange={(_, valor: Agrupamento | null) => valor && setAgrupamento(valor)}
            >
              {Object.entries(AGRUPAMENTOS).map(([valor, a]) => (
                <ToggleButton key={valor} value={valor}>
                  {a.rotulo}
                </ToggleButton>
              ))}
            </ToggleButtonGroup>
          </Stack>

          <BarChart
            height={60 + noGrafico.length * 50}
            layout="horizontal"
            yAxis={[{ scaleType: 'band', data: noGrafico.map((g) => config.nome(g.nome)), width: 180 }]}
            series={[
              { data: noGrafico.map((g) => g.qtdAntes), label: 'Unidades antes', valueFormatter: formatarNumero },
              { data: noGrafico.map((g) => g.qtdDepois), label: 'Unidades depois', valueFormatter: formatarNumero },
            ]}
          />
          <Box sx={{ overflowX: 'auto', mb: 3 }}>
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>{config.rotulo}</TableCell>
                  <TableCell align="right">Campanhas</TableCell>
                  <TableCell align="right">Unidades antes</TableCell>
                  <TableCell align="right">Unidades depois</TableCell>
                  <TableCell align="right">Variação</TableCell>
                  <TableCell align="right">Receita antes</TableCell>
                  <TableCell align="right">Receita depois</TableCell>
                  <TableCell align="right">Variação</TableCell>
                  <TableCell align="right">Com avisos</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {grupos.map((g) => (
                  <TableRow key={g.nome}>
                    <TableCell>{config.nome(g.nome)}</TableCell>
                    <TableCell align="right">{g.campanhas}</TableCell>
                    <TableCell align="right">{formatarNumero(g.qtdAntes)}</TableCell>
                    <TableCell align="right">{formatarNumero(g.qtdDepois)}</TableCell>
                    <TableCell align="right">
                      <Variacao valor={g.variacaoQuantidade} textoSemBase="sem vendas antes" />
                    </TableCell>
                    <TableCell align="right">{formatarMoeda(g.receitaAntes)}</TableCell>
                    <TableCell align="right">{formatarMoeda(g.receitaDepois)}</TableCell>
                    <TableCell align="right">
                      <Variacao valor={g.variacaoReceita} textoSemBase="sem vendas antes" />
                    </TableCell>
                    <TableCell align="right">{g.campanhasComAviso}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </Box>

          <Typography variant="subtitle1" gutterBottom>
            Campanhas
          </Typography>
          <Box sx={{ height: 420, mb: 2 }}>
            <DataGrid
              rows={data.campanhas}
              getRowId={(row) => row.campanhaId}
              columns={colunas}
              loading={isFetching}
              disableRowSelectionOnClick
              pageSizeOptions={[10, 25, 50]}
              initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
              onRowClick={({ row }) => navigate(`/campanhas/${row.campanhaId}`)}
              sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
            />
          </Box>
        </>
      )}

      <AvisosResultado avisos={[]} />
    </Paper>
  )
}

/** Unidades vendidas depois da publicação nos canais para onde a campanha chamou o cliente. */
function noCanalAlvo(l: LinhaComparativo) {
  return l.resultado.porCanal
    .filter((c) => l.canalAlvo === 'AMBOS' || c.canal === l.canalAlvo)
    .reduce((soma, c) => soma + c.qtdDepois, 0)
}

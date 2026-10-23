import { useState } from 'react'
import { Link as RouterLink, useNavigate } from 'react-router'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Alert, Box, Button, Chip, MenuItem, Paper, Stack, TextField, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import InsightsIcon from '@mui/icons-material/Insights'
import { listarCampanhas } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { SeletorLoja } from '../../components/SeletorLoja'
import {
  ROTULO_CANAL_ALVO,
  ROTULO_ORIGEM,
  ROTULO_REDE,
  ROTULO_STATUS_CAMPANHA,
  type CampanhaResumo,
  type OrigemCampanha,
  type StatusCampanha,
} from '../../types/campanha'
import { formatarDataHora } from '../../utils/formato'
import { ChipStatusCampanha } from './ChipStatusCampanha'

/** RF57: histórico de campanhas, do rascunho com o briefing da IA interna até a publicação. */
export function CampanhasPage() {
  const navigate = useNavigate()
  const [status, setStatus] = useState<StatusCampanha | ''>('')
  const [origem, setOrigem] = useState<OrigemCampanha | ''>('')
  const [lojaId, setLojaId] = useState<number | ''>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })

  const filtro = {
    status: status || undefined,
    origem: origem || undefined,
    lojaId: lojaId || undefined,
    page: paginacao.page,
    size: paginacao.pageSize,
  }
  const { data, isFetching, error } = useQuery({
    queryKey: ['campanhas', filtro],
    queryFn: () => listarCampanhas(filtro),
    placeholderData: keepPreviousData,
  })

  const colunas: GridColDef<CampanhaResumo>[] = [
    { field: 'id', headerName: 'Nº', width: 70, sortable: false },
    { field: 'criadaEm', headerName: 'Criada em', width: 150, sortable: false, valueFormatter: (v: string) => formatarDataHora(v) },
    {
      field: 'status',
      headerName: 'Situação',
      width: 130,
      sortable: false,
      renderCell: ({ row }) => <ChipStatusCampanha status={row.status} />,
    },
    {
      field: 'publicadaEm',
      headerName: 'Publicada em',
      width: 150,
      sortable: false,
      valueFormatter: (v: string | null) => formatarDataHora(v),
    },
    { field: 'produtoNome', headerName: 'Produto principal', flex: 1, sortable: false },
    { field: 'lojaNome', headerName: 'Loja', width: 160, sortable: false },
    {
      field: 'origem',
      headerName: 'Origem',
      width: 190,
      sortable: false,
      valueGetter: (_, row) => row.dataComemorativaNome ?? ROTULO_ORIGEM[row.origem],
    },
    {
      field: 'redeSocial',
      headerName: 'Rede e canal',
      width: 220,
      sortable: false,
      valueGetter: (_, row) => `${ROTULO_REDE[row.redeSocial]} · ${ROTULO_CANAL_ALVO[row.canalAlvo]}`,
    },
    {
      field: 'baixaConfianca',
      headerName: '',
      width: 130,
      sortable: false,
      renderCell: ({ row }) =>
        row.baixaConfianca ? <Chip size="small" color="warning" variant="outlined" label="Poucos dados" /> : null,
    },
  ]

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
        <Typography variant="h5">Campanhas</Typography>
        <Stack direction="row" spacing={1}>
          <Button variant="outlined" startIcon={<InsightsIcon />} component={RouterLink} to="/campanhas/resultados">
            Resultados
          </Button>
          <Button variant="contained" startIcon={<AddIcon />} component={RouterLink} to="/campanhas/nova">
            Nova campanha
          </Button>
        </Stack>
      </Stack>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        A IA interna analisa as vendas e prepara o briefing de cada campanha. As campanhas das datas comemorativas
        são preparadas sozinhas, todo dia, quando a data se aproxima.
      </Typography>

      <Stack direction="row" spacing={2} sx={{ mb: 2 }}>
        <TextField
          select
          size="small"
          label="Situação"
          sx={{ minWidth: 160 }}
          value={status}
          onChange={(e) => setStatus(e.target.value as StatusCampanha | '')}
        >
          <MenuItem value="">Todas</MenuItem>
          {Object.entries(ROTULO_STATUS_CAMPANHA).map(([valor, rotulo]) => (
            <MenuItem key={valor} value={valor}>
              {rotulo}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          select
          size="small"
          label="Origem"
          sx={{ minWidth: 190 }}
          value={origem}
          onChange={(e) => setOrigem(e.target.value as OrigemCampanha | '')}
        >
          <MenuItem value="">Todas</MenuItem>
          {Object.entries(ROTULO_ORIGEM).map(([valor, rotulo]) => (
            <MenuItem key={valor} value={valor}>
              {rotulo}
            </MenuItem>
          ))}
        </TextField>
        <SeletorLoja label="Loja" size="small" sx={{ minWidth: 200 }} rotuloVazio="Todas" value={lojaId} onChange={setLojaId} />
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{mensagemDeErro(error)}</Alert>}
      <Box sx={{ height: 560 }}>
        {/* Paginação no servidor: o DataGrid só pede a página que vai mostrar */}
        <DataGrid
          rows={data?.content ?? []}
          columns={colunas}
          rowCount={data?.page.totalElements ?? 0}
          paginationMode="server"
          paginationModel={paginacao}
          onPaginationModelChange={setPaginacao}
          pageSizeOptions={[10, 20, 50]}
          loading={isFetching}
          disableRowSelectionOnClick
          onRowClick={({ row }) => navigate(`/campanhas/${row.id}`)}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>
    </Paper>
  )
}

import { useState } from 'react'
import { Link as RouterLink, useNavigate } from 'react-router'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Alert, Box, Button, MenuItem, Paper, Stack, TextField, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import { mensagemDeErro } from '../../api/erros'
import { listarImportacoes } from '../../api/importacoes'
import {
  ROTULO_STATUS_IMPORTACAO,
  ROTULO_TIPO_IMPORTACAO,
  type ImportacaoResumo,
  type StatusImportacao,
  type TipoImportacao,
} from '../../types/importacao'
import { formatarDataHora } from '../../utils/formato'
import { ChipStatusImportacao } from './ChipStatusImportacao'
import { ORDEM_IMPORTACAO } from './layouts'

const colunas: GridColDef<ImportacaoResumo>[] = [
  { field: 'id', headerName: 'Nº', width: 70, sortable: false },
  { field: 'criadaEm', headerName: 'Data', width: 150, sortable: false, valueFormatter: (v: string) => formatarDataHora(v) },
  { field: 'tipo', headerName: 'Tipo', width: 150, sortable: false, valueFormatter: (v: TipoImportacao) => ROTULO_TIPO_IMPORTACAO[v] },
  { field: 'arquivoNome', headerName: 'Arquivo', flex: 1, minWidth: 180, sortable: false },
  { field: 'usuarioNome', headerName: 'Usuário', width: 160, sortable: false },
  {
    field: 'totalLinhas',
    headerName: 'Linhas',
    width: 150,
    sortable: false,
    valueGetter: (_, row) => `${row.totalLinhas}` + (row.linhasComErro > 0 ? ` (${row.linhasComErro} com erro)` : ''),
  },
  {
    field: 'status',
    headerName: 'Situação',
    width: 200,
    sortable: false,
    renderCell: ({ row }) => <ChipStatusImportacao status={row.status} desfeitaEm={row.desfeitaEm} />,
  },
]

/** RF35, RF36: histórico das importações de CSV. */
export function ImportacoesPage() {
  const navigate = useNavigate()
  const [tipo, setTipo] = useState<TipoImportacao | ''>('')
  const [status, setStatus] = useState<StatusImportacao | ''>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })

  const filtro = { tipo: tipo || undefined, status: status || undefined, page: paginacao.page, size: paginacao.pageSize }
  // useQuery busca os dados e os guarda em cache pela queryKey. Quando o filtro muda, a chave muda e ele busca de novo.
  const { data, isFetching, error } = useQuery({
    queryKey: ['importacoes', filtro],
    queryFn: () => listarImportacoes(filtro),
    placeholderData: keepPreviousData, // mantém a página anterior na tela enquanto a nova carrega
  })

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Importações</Typography>
        <Button variant="contained" startIcon={<AddIcon />} component={RouterLink} to="/importacoes/nova">
          Nova importação
        </Button>
      </Stack>

      <Stack direction="row" spacing={2} sx={{ mb: 2 }}>
        <TextField
          select
          label="Tipo"
          size="small"
          sx={{ minWidth: 180 }}
          value={tipo}
          onChange={(e) => {
            setTipo(e.target.value as TipoImportacao | '')
            setPaginacao((p) => ({ ...p, page: 0 }))
          }}
        >
          <MenuItem value="">Todos</MenuItem>
          {ORDEM_IMPORTACAO.map((t) => (
            <MenuItem key={t} value={t}>
              {ROTULO_TIPO_IMPORTACAO[t]}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          select
          label="Situação"
          size="small"
          sx={{ minWidth: 220 }}
          value={status}
          onChange={(e) => {
            setStatus(e.target.value as StatusImportacao | '')
            setPaginacao((p) => ({ ...p, page: 0 }))
          }}
        >
          <MenuItem value="">Todas</MenuItem>
          {(Object.keys(ROTULO_STATUS_IMPORTACAO) as StatusImportacao[]).map((s) => (
            <MenuItem key={s} value={s}>
              {ROTULO_STATUS_IMPORTACAO[s]}
            </MenuItem>
          ))}
        </TextField>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{mensagemDeErro(error)}</Alert>}

      <Box sx={{ height: 560 }}>
        <DataGrid
          rows={data?.content ?? []}
          columns={colunas}
          rowCount={data?.page.totalElements ?? 0}
          loading={isFetching}
          paginationMode="server"
          paginationModel={paginacao}
          onPaginationModelChange={setPaginacao}
          pageSizeOptions={[10, 20, 50]}
          disableColumnFilter
          disableRowSelectionOnClick
          onRowClick={({ row }) => navigate(`/importacoes/${row.id}`)}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>
    </Paper>
  )
}

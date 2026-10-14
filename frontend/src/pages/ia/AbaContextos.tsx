import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import {
  DataGrid,
  GRID_CHECKBOX_SELECTION_COL_DEF,
  type GridColDef,
  type GridPaginationModel,
  type GridRowSelectionModel,
} from '@mui/x-data-grid'
import { Alert, Box, Button, Chip, MenuItem, Stack, TextField, Typography } from '@mui/material'
import PrintIcon from '@mui/icons-material/Print'
import { mensagemDeErro } from '../../api/erros'
import { listarContextos } from '../../api/slm'
import { ROTULO_FINALIDADE, type ContextoSlmResumo, type FinalidadeContexto } from '../../types/slm'
import { formatarDataHora, formatarNumero } from '../../utils/formato'
import { EnvioDialog } from './EnvioDialog'

/** Cada envio à IA interna (contexto_slm): rastreabilidade do que foi enviado e do que voltou. */
export function AbaContextos() {
  const [finalidade, setFinalidade] = useState<FinalidadeContexto | ''>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })
  const [aberto, setAberto] = useState<number | null>(null)
  // Linhas marcadas para imprimir. keepNonExistentRowsSelected (abaixo) mantém as marcas ao trocar de página.
  const [marcados, setMarcados] = useState<GridRowSelectionModel>({ type: 'include', ids: new Set() })

  const filtro = { finalidade: finalidade || undefined, page: paginacao.page, size: paginacao.pageSize }
  const { data, isFetching, error } = useQuery({
    queryKey: ['slm', 'contextos', filtro],
    queryFn: () => listarContextos(filtro),
    placeholderData: keepPreviousData,
  })

  // "include": os ids marcados; "exclude" (marcar todos pelo cabeçalho): as linhas da página menos as desmarcadas
  const idsMarcados = (
    marcados.type === 'include'
      ? [...marcados.ids].map(Number)
      : (data?.content ?? []).map((c) => c.id).filter((id) => !marcados.ids.has(id))
  ).sort((a, b) => a - b)

  function imprimirMarcados() {
    // Abre a página de impressão numa aba nova, em ordem cronológica (ids crescentes)
    window.open(`/ia/envios/imprimir?ids=${idsMarcados.join(',')}`, '_blank')
  }

  const colunas: GridColDef<ContextoSlmResumo>[] = [
    { field: 'id', headerName: 'Nº', width: 70, sortable: false },
    { field: 'geradoEm', headerName: 'Data e hora', width: 150, sortable: false, valueFormatter: (v: string) => formatarDataHora(v) },
    {
      field: 'finalidade',
      headerName: 'Finalidade',
      width: 150,
      sortable: false,
      valueGetter: (_, row) => ROTULO_FINALIDADE[row.finalidade] + (row.tentativa > 1 ? ` (${row.tentativa}ª tentativa)` : ''),
    },
    { field: 'modeloSlm', headerName: 'Modelo', width: 120, sortable: false },
    {
      field: 'duracaoMs',
      headerName: 'Tempo',
      width: 90,
      sortable: false,
      valueFormatter: (v: number | null) => (v == null ? '—' : `${formatarNumero(Math.round(v / 100) / 10)} s`),
    },
    {
      field: 'tokensEntrada',
      headerName: 'Tokens de entrada',
      width: 160,
      sortable: false,
      renderCell: ({ row }) => (
        <>
          {row.tokensEntrada == null ? '—' : formatarNumero(row.tokensEntrada)}
          {row.alertaContexto && <Chip size="small" color="warning" label="> 90%" sx={{ ml: 1 }} />}
        </>
      ),
    },
    {
      field: 'aceito',
      headerName: 'Resultado',
      width: 120,
      sortable: false,
      renderCell: ({ row }) =>
        row.aceito ? <Chip size="small" color="success" label="Aceita" /> : <Chip size="small" color="error" label="Recusada" />,
    },
    { field: 'erro', headerName: 'Motivo', flex: 1, sortable: false },
    { field: 'usuarioNome', headerName: 'Pedido por', width: 140, sortable: false, valueFormatter: (v: string | null) => v ?? 'Automático' },
  ]

  return (
    <Stack spacing={2} sx={{ mt: 2 }}>
      <Typography variant="body2" color="text.secondary">
        Cada pedido à IA fica registrado com exatamente o que foi enviado e o que ela respondeu. Clique numa linha
        para ver os detalhes, ou marque as caixinhas e use "Imprimir / PDF" para levar os envios ao papel.
      </Typography>
      <TextField
        select
        size="small"
        label="Finalidade"
        sx={{ width: 200 }}
        value={finalidade}
        onChange={(e) => {
          setFinalidade(e.target.value as FinalidadeContexto | '')
          setPaginacao((p) => ({ ...p, page: 0 }))
        }}
      >
        <MenuItem value="">Todas</MenuItem>
        {Object.entries(ROTULO_FINALIDADE).map(([valor, rotulo]) => (
          <MenuItem key={valor} value={valor}>
            {rotulo}
          </MenuItem>
        ))}
      </TextField>
      {error && <Alert severity="error">{mensagemDeErro(error)}</Alert>}
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center' }}>
        <Button variant="outlined" startIcon={<PrintIcon />} disabled={idsMarcados.length === 0} onClick={imprimirMarcados}>
          Imprimir / PDF{idsMarcados.length > 0 && ` (${idsMarcados.length})`}
        </Button>
        {idsMarcados.length > 0 && (
          <Button size="small" onClick={() => setMarcados({ type: 'include', ids: new Set() })}>
            Desmarcar todos
          </Button>
        )}
      </Stack>
      <Box sx={{ height: 520 }}>
        <DataGrid
          rows={data?.content ?? []}
          columns={colunas}
          rowCount={data?.page.totalElements ?? 0}
          paginationMode="server"
          paginationModel={paginacao}
          onPaginationModelChange={setPaginacao}
          pageSizeOptions={[10, 20, 50]}
          loading={isFetching}
          checkboxSelection
          keepNonExistentRowsSelected
          rowSelectionModel={marcados}
          onRowSelectionModelChange={setMarcados}
          disableRowSelectionOnClick
          // Clicar na caixinha só marca; clicar no resto da linha abre os detalhes
          onCellClick={({ field, row }) => {
            if (field !== GRID_CHECKBOX_SELECTION_COL_DEF.field) setAberto(row.id)
          }}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>
      <EnvioDialog envioId={aberto} aoFechar={() => setAberto(null)} />
    </Stack>
  )
}

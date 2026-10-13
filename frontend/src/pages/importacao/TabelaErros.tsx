import { DataGrid, type GridColDef } from '@mui/x-data-grid'
import { Box } from '@mui/material'
import type { ErroLinha } from '../../types/importacao'

const colunas: GridColDef<ErroLinha>[] = [
  { field: 'linha', headerName: 'Linha', width: 90, type: 'number' },
  { field: 'campo', headerName: 'Coluna', width: 180, valueGetter: (_, row) => row.campo ?? '(linha inteira)' },
  { field: 'mensagem', headerName: 'Problema', flex: 1, minWidth: 300 },
]

/** RF36: relatório de erros por linha do arquivo. A paginação é feita no próprio navegador. */
export function TabelaErros({ erros }: { erros: ErroLinha[] }) {
  // O DataGrid exige um "id" por linha; como um erro não tem id, usamos a posição na lista
  const linhas = erros.map((erro, posicao) => ({ ...erro, id: posicao }))
  return (
    <Box sx={{ height: 420 }}>
      <DataGrid
        rows={linhas}
        columns={colunas}
        initialState={{ pagination: { paginationModel: { pageSize: 10 } } }}
        pageSizeOptions={[10, 25, 50]}
        disableRowSelectionOnClick
        getRowHeight={() => 'auto'}
        sx={{ '& .MuiDataGrid-cell': { py: 1 } }}
      />
    </Box>
  )
}

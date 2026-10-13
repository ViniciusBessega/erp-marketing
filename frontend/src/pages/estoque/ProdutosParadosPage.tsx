import { useState } from 'react'
import { useNavigate } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { DataGrid, type GridColDef } from '@mui/x-data-grid'
import { Alert, Box, Paper, Stack, Typography } from '@mui/material'
import { listarProdutosParados } from '../../api/estoque'
import { mensagemDeErro } from '../../api/erros'
import { SeletorLoja } from '../../components/SeletorLoja'
import type { ProdutoParado } from '../../types/estoque'
import { formatarDataHora } from '../../utils/formato'

/** RF26: produtos com saldo e sem venda há N dias (configurável em Configurações). */
export function ProdutosParadosPage() {
  const navigate = useNavigate()
  const [lojaId, setLojaId] = useState<number | ''>('')
  const { data = [], isFetching, error } = useQuery({
    queryKey: ['produtos-parados', lojaId],
    queryFn: () => listarProdutosParados(lojaId || undefined),
  })

  const colunas: GridColDef<ProdutoParado>[] = [
    { field: 'produtoNome', headerName: 'Produto', flex: 1 },
    { field: 'lojaNome', headerName: 'Loja', width: 200 },
    { field: 'saldo', headerName: 'Saldo', width: 100, type: 'number' },
    {
      field: 'ultimaVenda',
      headerName: 'Última venda',
      width: 170,
      valueFormatter: (v: string | null) => (v ? formatarDataHora(v) : 'Nunca vendeu'),
    },
    { field: 'diasParado', headerName: 'Dias parado', width: 130, type: 'number' },
  ]

  return (
    <Paper sx={{ p: 3 }}>
      <Typography variant="h5" gutterBottom>
        Produtos parados
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        Produtos com saldo e sem venda há mais dias do que o definido em Configurações. Se o produto nunca vendeu
        na loja, os dias contam a partir da primeira entrada dele ali. Eles serão priorizados nas sugestões de
        campanha.
      </Typography>
      <Stack direction="row" sx={{ mb: 2 }}>
        <SeletorLoja label="Loja" size="small" sx={{ minWidth: 220 }} rotuloVazio="Todas" value={lojaId} onChange={setLojaId} />
      </Stack>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{mensagemDeErro(error)}</Alert>}
      <Box sx={{ height: 520 }}>
        {/* Lista sem paginação no servidor: o DataGrid pagina e ordena sozinho no navegador */}
        <DataGrid
          rows={data}
          columns={colunas}
          getRowId={(p) => `${p.produtoId}-${p.lojaId}`}
          loading={isFetching}
          initialState={{ pagination: { paginationModel: { pageSize: 20 } } }}
          pageSizeOptions={[20, 50, 100]}
          disableRowSelectionOnClick
          onRowClick={({ row }) => navigate(`/produtos/${row.produtoId}`)}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>
    </Paper>
  )
}

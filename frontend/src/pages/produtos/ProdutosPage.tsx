import { useState } from 'react'
import { Link as RouterLink, useNavigate } from 'react-router'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Alert, Box, Button, Chip, MenuItem, Paper, Stack, TextField, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import { mensagemDeErro } from '../../api/erros'
import { listarProdutos } from '../../api/produtos'
import { useAuth } from '../../auth/useAuth'
import { SeletorCategoria } from '../../components/SeletorCategoria'
import { SeletorLoja } from '../../components/SeletorLoja'
import type { FiltroPromocao, ProdutoResumo } from '../../types/catalogo'
import { SITUACOES_ESTOQUE, type SituacaoEstoque } from '../../types/estoque'
import { formatarMoeda } from '../../utils/formato'

/** RF18, RF20: produtos com filtros por categoria, situação, promoção e situação de estoque. */
export function ProdutosPage() {
  const { ehAdministrador } = useAuth()
  const navigate = useNavigate()

  const [nome, setNome] = useState('')
  const [categoriaId, setCategoriaId] = useState<number | ''>('')
  const [situacao, setSituacao] = useState<'' | 'true' | 'false'>('true')
  const [promocao, setPromocao] = useState<FiltroPromocao | ''>('')
  const [lojaId, setLojaId] = useState<number | ''>('')
  const [estoque, setEstoque] = useState<SituacaoEstoque | ''>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })

  const filtro = {
    nome: nome || undefined,
    categoriaId: categoriaId || undefined,
    ativo: situacao === '' ? undefined : situacao === 'true',
    promocao: promocao || undefined,
    lojaId: lojaId || undefined,
    // A situação de estoque só faz sentido numa loja (o saldo é por loja)
    estoque: lojaId ? estoque || undefined : undefined,
    page: paginacao.page,
    size: paginacao.pageSize,
  }
  const { data, isFetching, error } = useQuery({
    queryKey: ['produtos', filtro],
    queryFn: () => listarProdutos(filtro),
    placeholderData: keepPreviousData,
  })

  // Função auxiliar: aplica a mudança de um filtro e volta para a primeira página
  function filtrar<T>(definir: (valor: T) => void) {
    return (valor: T) => {
      definir(valor)
      setPaginacao((p) => ({ ...p, page: 0 }))
    }
  }

  const colunas: GridColDef<ProdutoResumo>[] = [
    { field: 'nome', headerName: 'Produto', flex: 1, sortable: false },
    { field: 'categoriaCaminho', headerName: 'Categoria', flex: 1, sortable: false },
    {
      field: 'preco',
      headerName: 'Preço',
      width: 190,
      sortable: false,
      renderCell: ({ row }) =>
        row.emPromocao ? (
          <span>
            <s>{formatarMoeda(row.preco)}</s> <strong>{formatarMoeda(row.precoPromocional)}</strong>
          </span>
        ) : (
          formatarMoeda(row.preco)
        ),
    },
    {
      field: 'saldo',
      headerName: lojaId ? 'Saldo na loja' : 'Saldo total',
      width: 120,
      sortable: false,
      type: 'number',
    },
    {
      field: 'situacao',
      headerName: 'Situação',
      width: 200,
      sortable: false,
      renderCell: ({ row }) => (
        <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center', height: '100%' }}>
          <Chip size="small" label={row.ativo ? 'Ativo' : 'Inativo'} color={row.ativo ? 'success' : 'default'} />
          {row.emPromocao && <Chip size="small" label="Em promoção" color="secondary" />}
        </Stack>
      ),
    },
  ]

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Produtos</Typography>
        {ehAdministrador && (
          <Button variant="contained" startIcon={<AddIcon />} component={RouterLink} to="/produtos/novo">
            Novo produto
          </Button>
        )}
      </Stack>

      <Stack direction="row" spacing={2} sx={{ mb: 2, flexWrap: 'wrap', rowGap: 2 }}>
        <TextField label="Buscar por nome" size="small" value={nome} onChange={(e) => filtrar(setNome)(e.target.value)} />
        <SeletorCategoria
          label="Categoria"
          size="small"
          sx={{ minWidth: 240 }}
          rotuloVazio="Todas"
          value={categoriaId}
          onChange={filtrar(setCategoriaId)}
        />
        <TextField
          select
          label="Situação"
          size="small"
          sx={{ minWidth: 130 }}
          value={situacao}
          onChange={(e) => filtrar(setSituacao)(e.target.value as '' | 'true' | 'false')}
        >
          <MenuItem value="">Todos</MenuItem>
          <MenuItem value="true">Ativos</MenuItem>
          <MenuItem value="false">Inativos</MenuItem>
        </TextField>
        <TextField
          select
          label="Promoção hoje"
          size="small"
          sx={{ minWidth: 160 }}
          value={promocao}
          onChange={(e) => filtrar(setPromocao)(e.target.value as FiltroPromocao | '')}
        >
          <MenuItem value="">Todos</MenuItem>
          <MenuItem value="EM_PROMOCAO">Em promoção</MenuItem>
          <MenuItem value="SEM_PROMOCAO">Sem promoção</MenuItem>
        </TextField>
        <SeletorLoja
          label="Loja"
          size="small"
          sx={{ minWidth: 180 }}
          rotuloVazio="Todas"
          value={lojaId}
          onChange={filtrar(setLojaId)}
        />
        <TextField
          select
          label="Estoque"
          size="small"
          sx={{ minWidth: 170 }}
          value={lojaId ? estoque : ''}
          disabled={!lojaId}
          helperText={lojaId ? undefined : 'Escolha uma loja'}
          onChange={(e) => filtrar(setEstoque)(e.target.value as SituacaoEstoque | '')}
        >
          <MenuItem value="">Todos</MenuItem>
          {SITUACOES_ESTOQUE.map((s) => (
            <MenuItem key={s.valor} value={s.valor}>
              {s.rotulo}
            </MenuItem>
          ))}
        </TextField>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{mensagemDeErro(error)}</Alert>}

      <Box sx={{ height: 560 }}>
        {/* Clicar numa linha abre o produto (onRowClick recebe a linha clicada) */}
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
          onRowClick={({ row }) => navigate(`/produtos/${row.id}`)}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>
    </Paper>
  )
}

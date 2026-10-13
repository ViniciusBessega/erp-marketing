import { useState } from 'react'
import { Link as RouterLink, useNavigate } from 'react-router'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { Dayjs } from 'dayjs'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Alert, Box, Button, Chip, MenuItem, Paper, Stack, TextField, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import { mensagemDeErro } from '../../api/erros'
import { listarVendas } from '../../api/vendas'
import { SeletorCliente } from '../../components/SeletorCliente'
import { SeletorLoja } from '../../components/SeletorLoja'
import { SeletorProduto } from '../../components/SeletorProduto'
import type { ProdutoResumo } from '../../types/catalogo'
import type { ClienteOpcao } from '../../types/cliente'
import {
  FORMAS_PAGAMENTO,
  ROTULO_CANAL,
  ROTULO_FORMA_PAGAMENTO,
  type CanalVenda,
  type FormaPagamento,
  type StatusVenda,
  type VendaResumo,
} from '../../types/venda'
import { formatarDataHora, formatarMoeda } from '../../utils/formato'

/** RF34: vendas com filtros por período, loja, canal, forma de pagamento, cliente, produto e situação. */
export function VendasPage() {
  const navigate = useNavigate()
  const [dataInicio, setDataInicio] = useState<Dayjs | null>(null)
  const [dataFim, setDataFim] = useState<Dayjs | null>(null)
  const [lojaId, setLojaId] = useState<number | ''>('')
  const [canal, setCanal] = useState<CanalVenda | ''>('')
  const [formaPagamento, setFormaPagamento] = useState<FormaPagamento | ''>('')
  const [cliente, setCliente] = useState<ClienteOpcao | null>(null)
  const [produto, setProduto] = useState<ProdutoResumo | null>(null)
  const [status, setStatus] = useState<StatusVenda | ''>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })

  // Data só entra no filtro se estiver completa e válida (enquanto o usuário digita, ela é inválida)
  const dataValida = (d: Dayjs | null) => (d?.isValid() ? d.format('YYYY-MM-DD') : undefined)
  const filtro = {
    dataInicio: dataValida(dataInicio),
    dataFim: dataValida(dataFim),
    lojaId: lojaId || undefined,
    canal: canal || undefined,
    formaPagamento: formaPagamento || undefined,
    clienteId: cliente?.id,
    produtoId: produto?.id,
    status: status || undefined,
    page: paginacao.page,
    size: paginacao.pageSize,
  }
  const { data, isFetching, error } = useQuery({
    queryKey: ['vendas', filtro],
    queryFn: () => listarVendas(filtro),
    placeholderData: keepPreviousData,
  })

  // Aplica a mudança de um filtro e volta para a primeira página
  function filtrar<T>(definir: (valor: T) => void) {
    return (valor: T) => {
      definir(valor)
      setPaginacao((p) => ({ ...p, page: 0 }))
    }
  }

  const colunas: GridColDef<VendaResumo>[] = [
    { field: 'id', headerName: 'Nº', width: 80, sortable: false },
    { field: 'dataHora', headerName: 'Data e hora', width: 150, sortable: false, valueFormatter: (v: string) => formatarDataHora(v) },
    { field: 'lojaNome', headerName: 'Loja', flex: 1, sortable: false },
    {
      field: 'canal',
      headerName: 'Canal',
      width: 170,
      sortable: false,
      valueGetter: (_, row) => ROTULO_CANAL[row.canal] + (row.plataformaNome ? ` (${row.plataformaNome})` : ''),
    },
    {
      field: 'clienteNome',
      headerName: 'Cliente',
      flex: 1,
      sortable: false,
      valueGetter: (_, row) => row.clienteNome ?? 'Anônima',
    },
    {
      field: 'formaPagamento',
      headerName: 'Pagamento',
      width: 110,
      sortable: false,
      valueFormatter: (v: FormaPagamento) => ROTULO_FORMA_PAGAMENTO[v],
    },
    { field: 'total', headerName: 'Total', width: 120, sortable: false, type: 'number', valueFormatter: (v: number) => formatarMoeda(v) },
    {
      field: 'status',
      headerName: 'Situação',
      width: 120,
      sortable: false,
      renderCell: ({ row }) =>
        row.status === 'CANCELADA' ? <Chip size="small" color="error" label="Cancelada" /> : <Chip size="small" label="Concluída" />,
    },
  ]

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Vendas</Typography>
        <Button variant="contained" startIcon={<AddIcon />} component={RouterLink} to="/vendas/nova">
          Nova venda
        </Button>
      </Stack>

      <Stack direction="row" spacing={2} sx={{ mb: 2, flexWrap: 'wrap', rowGap: 2 }}>
        <DatePicker
          label="De"
          value={dataInicio}
          onChange={filtrar(setDataInicio)}
          slotProps={{ textField: { size: 'small', sx: { width: 160 } }, field: { clearable: true } }}
        />
        <DatePicker
          label="Até"
          value={dataFim}
          onChange={filtrar(setDataFim)}
          slotProps={{ textField: { size: 'small', sx: { width: 160 } }, field: { clearable: true } }}
        />
        <SeletorLoja label="Loja" size="small" sx={{ minWidth: 180 }} rotuloVazio="Todas" value={lojaId} onChange={filtrar(setLojaId)} />
        <TextField
          select
          label="Canal"
          size="small"
          sx={{ minWidth: 120 }}
          value={canal}
          onChange={(e) => filtrar(setCanal)(e.target.value as CanalVenda | '')}
        >
          <MenuItem value="">Todos</MenuItem>
          <MenuItem value="BALCAO">Balcão</MenuItem>
          <MenuItem value="ONLINE">Online</MenuItem>
        </TextField>
        <TextField
          select
          label="Pagamento"
          size="small"
          sx={{ minWidth: 140 }}
          value={formaPagamento}
          onChange={(e) => filtrar(setFormaPagamento)(e.target.value as FormaPagamento | '')}
        >
          <MenuItem value="">Todos</MenuItem>
          {FORMAS_PAGAMENTO.map((f) => (
            <MenuItem key={f.valor} value={f.valor}>
              {f.rotulo}
            </MenuItem>
          ))}
        </TextField>
        <SeletorCliente size="small" value={cliente} onChange={filtrar(setCliente)} sx={{ width: 240 }} />
        <SeletorProduto size="small" value={produto} onChange={filtrar(setProduto)} sx={{ width: 240 }} />
        <TextField
          select
          label="Situação"
          size="small"
          sx={{ minWidth: 140 }}
          value={status}
          onChange={(e) => filtrar(setStatus)(e.target.value as StatusVenda | '')}
        >
          <MenuItem value="">Todas</MenuItem>
          <MenuItem value="CONCLUIDA">Concluídas</MenuItem>
          <MenuItem value="CANCELADA">Canceladas</MenuItem>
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
          onRowClick={({ row }) => navigate(`/vendas/${row.id}`)}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>
    </Paper>
  )
}

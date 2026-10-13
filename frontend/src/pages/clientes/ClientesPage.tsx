import { useState } from 'react'
import { useNavigate } from 'react-router'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Alert, Box, Button, Chip, MenuItem, Paper, Stack, TextField, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import { criarCliente, listarClientes } from '../../api/clientes'
import { mensagemDeErro } from '../../api/erros'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import {
  formatarDocumento,
  TIPOS_PESSOA,
  type ClienteEntrada,
  type ClienteResumo,
  type TipoPessoa,
} from '../../types/cliente'
import { ClienteFormDialog } from './ClienteFormDialog'

/** RF27: lista de clientes com busca por nome e CPF e filtro de situação. */
export function ClientesPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [nome, setNome] = useState('')
  const [documento, setDocumento] = useState('')
  const [tipoPessoa, setTipoPessoa] = useState<TipoPessoa | ''>('')
  const [situacao, setSituacao] = useState<'' | 'true' | 'false'>('true')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })
  const [dialogoAberto, setDialogoAberto] = useState(false)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  const filtro = {
    nome: nome || undefined,
    documento: documento || undefined,
    tipoPessoa: tipoPessoa || undefined,
    ativo: situacao === '' ? undefined : situacao === 'true',
    page: paginacao.page,
    size: paginacao.pageSize,
  }
  const { data, isFetching, error } = useQuery({
    queryKey: ['clientes', filtro],
    queryFn: () => listarClientes(filtro),
    placeholderData: keepPreviousData,
  })

  const criar = useMutation({
    mutationFn: (dados: ClienteEntrada) => criarCliente(dados),
    onSuccess: (salvo) => {
      queryClient.invalidateQueries({ queryKey: ['clientes'] })
      setDialogoAberto(false)
      // Abre a ficha do cliente, onde dá para registrar o consentimento LGPD
      navigate(`/clientes/${salvo.id}`)
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  // Aplica a mudança de um filtro e volta para a primeira página
  function filtrar<T>(definir: (valor: T) => void) {
    return (valor: T) => {
      definir(valor)
      setPaginacao((p) => ({ ...p, page: 0 }))
    }
  }

  const colunas: GridColDef<ClienteResumo>[] = [
    {
      field: 'nome',
      headerName: 'Nome / Razão social',
      flex: 1,
      sortable: false,
      // Empresa com nome fantasia: "Razão social – Fantasia"
      valueGetter: (_, row) => (row.nomeFantasia ? `${row.nome} – ${row.nomeFantasia}` : row.nome),
    },
    {
      field: 'tipoPessoa',
      headerName: 'Tipo',
      width: 120,
      sortable: false,
      valueFormatter: (v: TipoPessoa) => TIPOS_PESSOA.find((t) => t.valor === v)?.rotulo,
    },
    {
      field: 'documento',
      headerName: 'CPF / CNPJ',
      width: 170,
      sortable: false,
      valueGetter: (_, row) => formatarDocumento(row),
    },
    { field: 'telefone', headerName: 'Telefone', width: 150, sortable: false },
    {
      field: 'cidade',
      headerName: 'Cidade',
      width: 180,
      sortable: false,
      valueGetter: (_, row) => (row.cidade ? `${row.cidade}${row.uf ? ' / ' + row.uf : ''}` : ''),
    },
    {
      field: 'situacao',
      headerName: 'Situação',
      width: 300,
      sortable: false,
      renderCell: ({ row }) => (
        <Stack direction="row" spacing={0.5} sx={{ alignItems: 'center', height: '100%' }}>
          {row.anonimizado ? (
            <Chip size="small" label="Anonimizado" />
          ) : (
            <Chip size="small" label={row.ativo ? 'Ativo' : 'Inativo'} color={row.ativo ? 'success' : 'default'} />
          )}
          {row.consentimentoAtivo && <Chip size="small" color="info" label="Consentimento LGPD" />}
        </Stack>
      ),
    },
  ]

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Clientes</Typography>
        <Button variant="contained" startIcon={<AddIcon />} onClick={() => setDialogoAberto(true)}>
          Novo cliente
        </Button>
      </Stack>

      <Stack direction="row" spacing={2} sx={{ mb: 2 }}>
        <TextField
          label="Nome, razão social ou fantasia"
          size="small"
          sx={{ minWidth: 260 }}
          value={nome}
          onChange={(e) => filtrar(setNome)(e.target.value)}
        />
        <TextField label="CPF ou CNPJ" size="small" value={documento} onChange={(e) => filtrar(setDocumento)(e.target.value)} />
        <TextField
          select
          label="Tipo"
          size="small"
          sx={{ minWidth: 150 }}
          value={tipoPessoa}
          onChange={(e) => filtrar(setTipoPessoa)(e.target.value as TipoPessoa | '')}
        >
          <MenuItem value="">Todos</MenuItem>
          {TIPOS_PESSOA.map((t) => (
            <MenuItem key={t.valor} value={t.valor}>
              {t.rotulo}
            </MenuItem>
          ))}
        </TextField>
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
          onRowClick={({ row }) => navigate(`/clientes/${row.id}`)}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>

      <ClienteFormDialog
        aberto={dialogoAberto}
        cliente={null}
        salvando={criar.isPending}
        aoFechar={() => setDialogoAberto(false)}
        aoSalvar={(dados) => criar.mutate(dados)}
      />
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

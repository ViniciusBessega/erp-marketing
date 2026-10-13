import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Box, Button, Chip, IconButton, MenuItem, Paper, Stack, TextField, Tooltip, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import EditIcon from '@mui/icons-material/Edit'
import BlockIcon from '@mui/icons-material/Block'
import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import { mensagemDeErro } from '../../api/erros'
import { alterarSituacaoLoja, criarLoja, editarLoja, listarLojas } from '../../api/lojas'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { TIPOS_LOJA, type Loja, type LojaEntrada, type TipoLoja } from '../../types/loja'
import { LojaFormDialog } from './LojaFormDialog'

/** RF12–RF15: lojas físicas, online e mistas. */
export function LojasPage() {
  const queryClient = useQueryClient()
  const [nome, setNome] = useState('')
  const [tipo, setTipo] = useState<TipoLoja | ''>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })
  const [formAberto, setFormAberto] = useState(false)
  const [emEdicao, setEmEdicao] = useState<Loja | null>(null)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  const filtro = { nome: nome || undefined, tipo: tipo || undefined, page: paginacao.page, size: paginacao.pageSize }
  const { data, isFetching } = useQuery({
    queryKey: ['lojas', filtro],
    queryFn: () => listarLojas(filtro),
    placeholderData: keepPreviousData,
  })

  // invalidateQueries(['lojas']) também atualiza as listas de lojas dos seletores (['lojas', 'opcoes'])
  function aposAlterar(texto: string) {
    queryClient.invalidateQueries({ queryKey: ['lojas'] })
    setMensagem({ tipo: 'success', texto })
  }
  const mostrarErro = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })

  const salvar = useMutation({
    mutationFn: (dados: LojaEntrada) => (emEdicao ? editarLoja(emEdicao.id, dados) : criarLoja(dados)),
    onSuccess: () => {
      setFormAberto(false)
      aposAlterar(emEdicao ? 'Loja atualizada.' : 'Loja criada.')
    },
    onError: mostrarErro,
  })

  const alterarSituacao = useMutation({
    mutationFn: (l: Loja) => alterarSituacaoLoja(l.id, !l.ativo),
    onSuccess: (l) => aposAlterar(l.ativo ? 'Loja ativada.' : 'Loja desativada.'),
    onError: mostrarErro,
  })

  const colunas: GridColDef<Loja>[] = [
    { field: 'nome', headerName: 'Nome', flex: 1, sortable: false },
    {
      field: 'tipo',
      headerName: 'Tipo',
      width: 200,
      sortable: false,
      valueGetter: (valor: TipoLoja) => TIPOS_LOJA.find((t) => t.valor === valor)?.rotulo,
    },
    {
      field: 'cidade',
      headerName: 'Cidade',
      width: 180,
      sortable: false,
      valueGetter: (_v, row) => (row.cidade ? `${row.cidade}/${row.uf}` : '—'),
    },
    {
      field: 'plataformas',
      headerName: 'Plataformas online',
      flex: 1,
      sortable: false,
      valueGetter: (_v, row) =>
        row.plataformas
          .filter((p) => p.ativo)
          .map((p) => p.nome)
          .join(', ') || '—',
    },
    {
      field: 'ativo',
      headerName: 'Situação',
      width: 110,
      sortable: false,
      renderCell: ({ row }) => (
        <Chip size="small" label={row.ativo ? 'Ativa' : 'Inativa'} color={row.ativo ? 'success' : 'default'} />
      ),
    },
    {
      field: 'acoes',
      headerName: 'Ações',
      width: 110,
      sortable: false,
      renderCell: ({ row }) => (
        <>
          <Tooltip title="Editar">
            <IconButton
              onClick={() => {
                setEmEdicao(row)
                setFormAberto(true)
              }}
            >
              <EditIcon />
            </IconButton>
          </Tooltip>
          <Tooltip title={row.ativo ? 'Desativar' : 'Ativar'}>
            <IconButton onClick={() => alterarSituacao.mutate(row)}>
              {row.ativo ? <BlockIcon color="error" /> : <CheckCircleIcon color="success" />}
            </IconButton>
          </Tooltip>
        </>
      ),
    },
  ]

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Lojas</Typography>
        <Button
          variant="contained"
          startIcon={<AddIcon />}
          onClick={() => {
            setEmEdicao(null)
            setFormAberto(true)
          }}
        >
          Nova loja
        </Button>
      </Stack>

      <Stack direction="row" spacing={2} sx={{ mb: 2 }}>
        <TextField
          label="Buscar por nome"
          size="small"
          value={nome}
          onChange={(e) => {
            setNome(e.target.value)
            setPaginacao((p) => ({ ...p, page: 0 }))
          }}
        />
        <TextField
          select
          label="Tipo"
          size="small"
          sx={{ minWidth: 220 }}
          value={tipo}
          onChange={(e) => {
            setTipo(e.target.value as TipoLoja | '')
            setPaginacao((p) => ({ ...p, page: 0 }))
          }}
        >
          <MenuItem value="">Todos</MenuItem>
          {TIPOS_LOJA.map((t) => (
            <MenuItem key={t.valor} value={t.valor}>
              {t.rotulo}
            </MenuItem>
          ))}
        </TextField>
      </Stack>

      <Box sx={{ height: 520 }}>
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
        />
      </Box>

      <LojaFormDialog
        aberto={formAberto}
        loja={emEdicao}
        salvando={salvar.isPending}
        aoFechar={() => setFormAberto(false)}
        aoSalvar={(dados) => salvar.mutate(dados)}
      />
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

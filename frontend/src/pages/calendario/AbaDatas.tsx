import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Box, Button, Chip, IconButton, MenuItem, Stack, TextField, Tooltip } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import EditIcon from '@mui/icons-material/Edit'
import BlockIcon from '@mui/icons-material/Block'
import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import {
  alterarSituacaoDataComemorativa,
  criarDataComemorativa,
  editarDataComemorativa,
  listarDatasComemorativas,
} from '../../api/calendario'
import { mensagemDeErro } from '../../api/erros'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import type { DataComemorativa, DataComemorativaEntrada } from '../../types/calendario'
import { formatarData } from '../../utils/formato'
import { DataComemorativaFormDialog } from './DataComemorativaFormDialog'

/** RF41/RF42: cadastro das datas comemorativas (as do calendário padrão e as próprias da empresa). */
export function AbaDatas() {
  const queryClient = useQueryClient()
  const [nome, setNome] = useState('')
  const [situacao, setSituacao] = useState<'' | 'true' | 'false'>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 20 })
  const [formAberto, setFormAberto] = useState(false)
  const [emEdicao, setEmEdicao] = useState<DataComemorativa | null>(null)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  const filtro = {
    nome: nome || undefined,
    ativo: situacao === '' ? undefined : situacao === 'true',
    page: paginacao.page,
    size: paginacao.pageSize,
  }
  const { data, isFetching } = useQuery({
    queryKey: ['datas-comemorativas', filtro],
    queryFn: () => listarDatasComemorativas(filtro),
    placeholderData: keepPreviousData,
  })

  // Toda alteração invalida as três abas (lista, calendário do ano e oportunidades), que começam com a mesma chave
  function aposAlterar(texto: string) {
    queryClient.invalidateQueries({ queryKey: ['datas-comemorativas'] })
    setMensagem({ tipo: 'success', texto })
  }
  const mostrarErro = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })

  const salvar = useMutation({
    mutationFn: (dados: DataComemorativaEntrada) =>
      emEdicao ? editarDataComemorativa(emEdicao.id, dados) : criarDataComemorativa(dados),
    onSuccess: () => {
      setFormAberto(false)
      aposAlterar(emEdicao ? 'Data comemorativa atualizada.' : 'Data comemorativa criada.')
    },
    onError: mostrarErro,
  })

  const alterarSituacao = useMutation({
    mutationFn: (d: DataComemorativa) => alterarSituacaoDataComemorativa(d.id, !d.ativo),
    onSuccess: (d) => aposAlterar(d.ativo ? 'Data ativada.' : 'Data desativada.'),
    onError: mostrarErro,
  })

  const colunas: GridColDef<DataComemorativa>[] = [
    { field: 'nome', headerName: 'Nome', flex: 1, minWidth: 160, sortable: false },
    { field: 'descricaoRegra', headerName: 'Regra', flex: 1.4, minWidth: 220, sortable: false },
    {
      field: 'proximaOcorrencia',
      headerName: 'Próxima data',
      width: 130,
      sortable: false,
      valueFormatter: (valor: string) => formatarData(valor),
    },
    {
      field: 'antecedenciaDias',
      headerName: 'Antecedência',
      width: 120,
      sortable: false,
      valueFormatter: (valor: number) => `${valor} dias`,
    },
    {
      field: 'padraoSistema',
      headerName: 'Origem',
      width: 110,
      sortable: false,
      renderCell: ({ row }) => (
        <Chip size="small" variant="outlined" label={row.padraoSistema ? 'Padrão' : 'Própria'} />
      ),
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
    <>
      <Stack direction="row" spacing={2} sx={{ my: 2, alignItems: 'center' }}>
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
          label="Situação"
          size="small"
          sx={{ minWidth: 140 }}
          value={situacao}
          onChange={(e) => {
            setSituacao(e.target.value as '' | 'true' | 'false')
            setPaginacao((p) => ({ ...p, page: 0 }))
          }}
        >
          <MenuItem value="">Todas</MenuItem>
          <MenuItem value="true">Ativas</MenuItem>
          <MenuItem value="false">Inativas</MenuItem>
        </TextField>
        <Box sx={{ flexGrow: 1 }} />
        <Button
          variant="contained"
          startIcon={<AddIcon />}
          onClick={() => {
            setEmEdicao(null)
            setFormAberto(true)
          }}
        >
          Nova data
        </Button>
      </Stack>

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
        />
      </Box>

      <DataComemorativaFormDialog
        aberto={formAberto}
        data={emEdicao}
        salvando={salvar.isPending}
        aoFechar={() => setFormAberto(false)}
        aoSalvar={(dados) => salvar.mutate(dados)}
      />
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </>
  )
}

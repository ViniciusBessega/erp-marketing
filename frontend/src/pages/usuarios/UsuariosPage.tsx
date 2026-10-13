import { useState } from 'react'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Box, Button, Chip, IconButton, MenuItem, Paper, Stack, TextField, Tooltip, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import EditIcon from '@mui/icons-material/Edit'
import KeyIcon from '@mui/icons-material/Key'
import BlockIcon from '@mui/icons-material/Block'
import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import { mensagemDeErro } from '../../api/erros'
import {
  alterarSituacaoUsuario,
  criarUsuario,
  editarUsuario,
  listarUsuarios,
  redefinirSenha,
} from '../../api/usuarios'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { PERFIS, type Perfil, type Usuario } from '../../types/usuario'
import { RedefinirSenhaDialog } from './RedefinirSenhaDialog'
import { UsuarioFormDialog, type DadosUsuario } from './UsuarioFormDialog'

/** RF02, RF05: listagem paginada de usuários com filtros, criação, edição, ativação e senha. */
export function UsuariosPage() {
  const queryClient = useQueryClient()

  // Estado da tela: filtros, página atual, diálogos abertos e mensagem
  const [nome, setNome] = useState('')
  const [perfil, setPerfil] = useState<Perfil | ''>('')
  const [situacao, setSituacao] = useState<'' | 'true' | 'false'>('')
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })
  const [formAberto, setFormAberto] = useState(false)
  const [emEdicao, setEmEdicao] = useState<Usuario | null>(null)
  const [senhaDe, setSenhaDe] = useState<Usuario | null>(null)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  // Cada combinação de filtros + página é uma queryKey diferente: ao mudar qualquer uma,
  // o TanStack Query busca de novo. keepPreviousData mantém a página anterior na tela enquanto carrega.
  const filtro = {
    nome: nome || undefined,
    perfil: perfil || undefined,
    ativo: situacao === '' ? undefined : situacao === 'true',
    page: paginacao.page,
    size: paginacao.pageSize,
  }
  const { data, isFetching } = useQuery({
    queryKey: ['usuarios', filtro],
    queryFn: () => listarUsuarios(filtro),
    placeholderData: keepPreviousData,
  })

  // Depois de qualquer alteração, marca a lista como desatualizada para ela ser buscada de novo
  function aposAlterar(texto: string) {
    queryClient.invalidateQueries({ queryKey: ['usuarios'] })
    setMensagem({ tipo: 'success', texto })
  }
  const mostrarErro = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })

  const salvar = useMutation({
    mutationFn: (dados: DadosUsuario) =>
      emEdicao
        ? editarUsuario(emEdicao.id, {
            nome: dados.nome,
            login: dados.login,
            perfil: dados.perfil,
            lojaIds: dados.lojaIds,
          })
        : criarUsuario(dados),
    onSuccess: () => {
      setFormAberto(false)
      aposAlterar(emEdicao ? 'Usuário atualizado.' : 'Usuário criado.')
    },
    onError: mostrarErro,
  })

  const alterarSituacao = useMutation({
    mutationFn: (u: Usuario) => alterarSituacaoUsuario(u.id, !u.ativo),
    onSuccess: (u) => aposAlterar(u.ativo ? 'Usuário ativado.' : 'Usuário desativado.'),
    onError: mostrarErro,
  })

  const salvarSenha = useMutation({
    mutationFn: (novaSenha: string) => redefinirSenha(senhaDe!.id, novaSenha),
    onSuccess: () => {
      setSenhaDe(null)
      setMensagem({ tipo: 'success', texto: 'Senha redefinida.' })
    },
    onError: mostrarErro,
  })

  function abrirNovo() {
    setEmEdicao(null)
    setFormAberto(true)
  }

  function abrirEdicao(u: Usuario) {
    setEmEdicao(u)
    setFormAberto(true)
  }

  // Colunas da tabela. "renderCell" permite desenhar qualquer componente dentro da célula.
  const colunas: GridColDef<Usuario>[] = [
    { field: 'nome', headerName: 'Nome', flex: 1, sortable: false },
    { field: 'login', headerName: 'Login', flex: 1, sortable: false },
    {
      field: 'perfil',
      headerName: 'Perfil',
      width: 150,
      sortable: false,
      valueGetter: (valor: Perfil) => PERFIS.find((p) => p.valor === valor)?.rotulo,
    },
    {
      field: 'lojas',
      headerName: 'Lojas',
      flex: 1,
      sortable: false,
      // O Administrador acessa todas as lojas; o Operador, só as vinculadas (RF04)
      valueGetter: (_valor, row) =>
        row.perfil === 'ADMINISTRADOR' ? 'Todas' : row.lojas.map((l) => l.nome).join(', '),
    },
    {
      field: 'ativo',
      headerName: 'Situação',
      width: 120,
      sortable: false,
      renderCell: ({ row }) => (
        <Chip size="small" label={row.ativo ? 'Ativo' : 'Inativo'} color={row.ativo ? 'success' : 'default'} />
      ),
    },
    {
      field: 'acoes',
      headerName: 'Ações',
      width: 160,
      sortable: false,
      renderCell: ({ row }) => (
        <>
          <Tooltip title="Editar">
            <IconButton onClick={() => abrirEdicao(row)}>
              <EditIcon />
            </IconButton>
          </Tooltip>
          <Tooltip title="Redefinir senha">
            <IconButton onClick={() => setSenhaDe(row)}>
              <KeyIcon />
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

  // Ao mudar um filtro, volta para a primeira página
  function mudarFiltro(aplicar: () => void) {
    aplicar()
    setPaginacao((atual) => ({ ...atual, page: 0 }))
  }

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Usuários</Typography>
        <Button variant="contained" startIcon={<AddIcon />} onClick={abrirNovo}>
          Novo usuário
        </Button>
      </Stack>

      <Stack direction="row" spacing={2} sx={{ mb: 2 }}>
        <TextField
          label="Buscar por nome"
          size="small"
          value={nome}
          onChange={(e) => mudarFiltro(() => setNome(e.target.value))}
        />
        <TextField
          select
          label="Perfil"
          size="small"
          sx={{ minWidth: 180 }}
          value={perfil}
          onChange={(e) => mudarFiltro(() => setPerfil(e.target.value as Perfil | ''))}
        >
          <MenuItem value="">Todos</MenuItem>
          {PERFIS.map((p) => (
            <MenuItem key={p.valor} value={p.valor}>
              {p.rotulo}
            </MenuItem>
          ))}
        </TextField>
        <TextField
          select
          label="Situação"
          size="small"
          sx={{ minWidth: 150 }}
          value={situacao}
          onChange={(e) => mudarFiltro(() => setSituacao(e.target.value as '' | 'true' | 'false'))}
        >
          <MenuItem value="">Todas</MenuItem>
          <MenuItem value="true">Ativos</MenuItem>
          <MenuItem value="false">Inativos</MenuItem>
        </TextField>
      </Stack>

      <Box sx={{ height: 520 }}>
        {/* paginationMode="server": o DataGrid não pagina sozinho; pede a página ao back */}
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

      <UsuarioFormDialog
        aberto={formAberto}
        usuario={emEdicao}
        salvando={salvar.isPending}
        aoFechar={() => setFormAberto(false)}
        aoSalvar={(dados) => salvar.mutate(dados)}
      />
      <RedefinirSenhaDialog
        usuario={senhaDe}
        salvando={salvarSenha.isPending}
        aoFechar={() => setSenhaDe(null)}
        aoSalvar={(novaSenha) => salvarSenha.mutate(novaSenha)}
      />
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

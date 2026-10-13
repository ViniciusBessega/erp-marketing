import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { Alert, Box, Button, Chip, IconButton, MenuItem, Paper, Stack, TextField, Tooltip, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import AddBoxIcon from '@mui/icons-material/AddBox'
import TuneIcon from '@mui/icons-material/Tune'
import WarningIcon from '@mui/icons-material/WarningAmber'
import HistoryIcon from '@mui/icons-material/History'
import { mensagemDeErro } from '../../api/erros'
import { definirEstoqueMinimo, listarSaldos, registrarAjuste, registrarEntrada } from '../../api/estoque'
import { useAuth } from '../../auth/useAuth'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { SeletorCategoria } from '../../components/SeletorCategoria'
import { SeletorLoja } from '../../components/SeletorLoja'
import { useLojasOpcoes } from '../../hooks/useLojasOpcoes'
import { SITUACOES_ESTOQUE, type Saldo, type SituacaoEstoque } from '../../types/estoque'
import { AjusteDialog, EntradaDialog, HistoricoDialog, MinimoDialog } from './EstoqueDialogs'

/** RF21–RF25: saldo por loja, entradas, ajustes, estoque mínimo e histórico. */
export function EstoquePage() {
  const { ehAdministrador } = useAuth()
  const queryClient = useQueryClient()
  const { data: lojas = [] } = useLojasOpcoes()

  // useSearchParams lê a "query string" da URL: o alerta da tela inicial abre /estoque?situacao=ABAIXO_MINIMO
  const [parametros] = useSearchParams()
  const [lojaEscolhida, setLojaEscolhida] = useState<number | ''>('')
  const [nome, setNome] = useState('')
  const [categoriaId, setCategoriaId] = useState<number | ''>('')
  const [situacao, setSituacao] = useState<SituacaoEstoque | ''>(
    (parametros.get('situacao') as SituacaoEstoque | null) ?? '',
  )
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 20 })

  // Diálogos: guardam a linha escolhida (null = fechado)
  const [entradaAberta, setEntradaAberta] = useState(false)
  const [entradaDe, setEntradaDe] = useState<Saldo | null>(null)
  const [ajusteDe, setAjusteDe] = useState<Saldo | null>(null)
  const [minimoDe, setMinimoDe] = useState<Saldo | null>(null)
  const [historicoDe, setHistoricoDe] = useState<Saldo | null>(null)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  // Valor derivado: se o usuário ainda não escolheu, usa a primeira loja da lista
  const lojaId = lojaEscolhida || lojas[0]?.id

  const filtro = {
    lojaId: lojaId ?? 0,
    nome: nome || undefined,
    categoriaId: categoriaId || undefined,
    situacao: situacao || undefined,
    page: paginacao.page,
    size: paginacao.pageSize,
  }
  const { data, isFetching, error } = useQuery({
    queryKey: ['estoque', filtro],
    queryFn: () => listarSaldos(filtro),
    enabled: lojaId !== undefined, // espera a lista de lojas chegar
    placeholderData: keepPreviousData,
  })

  function aposAlterar(texto: string) {
    // Saldo mudou: atualiza estoque, produtos (coluna de saldo), alertas e histórico
    for (const chave of ['estoque', 'produtos', 'produto', 'alertas-estoque', 'movimentacoes']) {
      queryClient.invalidateQueries({ queryKey: [chave] })
    }
    setEntradaAberta(false)
    setAjusteDe(null)
    setMinimoDe(null)
    setMensagem({ tipo: 'success', texto })
  }
  const mostrarErro = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })

  const entrada = useMutation({
    mutationFn: (d: { produtoId: number; quantidade: number; observacao: string }) =>
      registrarEntrada(d.produtoId, lojaId!, d.quantidade, d.observacao),
    onSuccess: (s) => aposAlterar(`Entrada registrada. Saldo de ${s.produtoNome}: ${s.quantidade}.`),
    onError: mostrarErro,
  })
  const ajuste = useMutation({
    mutationFn: (d: { saldoContado: number; motivo: string }) =>
      registrarAjuste(ajusteDe!.produtoId, lojaId!, d.saldoContado, d.motivo),
    onSuccess: (s) => aposAlterar(`Saldo de ${s.produtoNome} ajustado para ${s.quantidade}.`),
    onError: mostrarErro,
  })
  const minimo = useMutation({
    mutationFn: (d: { estoqueMinimo: number }) => definirEstoqueMinimo(minimoDe!.produtoId, lojaId!, d.estoqueMinimo),
    onSuccess: () => aposAlterar('Estoque mínimo salvo.'),
    onError: mostrarErro,
  })

  function filtrar<T>(definir: (valor: T) => void) {
    return (valor: T) => {
      definir(valor)
      setPaginacao((p) => ({ ...p, page: 0 }))
    }
  }

  const colunas: GridColDef<Saldo>[] = [
    {
      field: 'produtoNome',
      headerName: 'Produto',
      flex: 1,
      sortable: false,
      valueGetter: (v: string, row) => (row.produtoAtivo ? v : `${v} (inativo)`),
    },
    { field: 'categoriaCaminho', headerName: 'Categoria', flex: 1, sortable: false },
    { field: 'quantidade', headerName: 'Saldo', width: 100, type: 'number', sortable: false },
    {
      field: 'estoqueMinimo',
      headerName: 'Mínimo',
      width: 100,
      type: 'number',
      sortable: false,
      valueFormatter: (v: number) => (v ? String(v) : '—'),
    },
    {
      field: 'abaixoMinimo',
      headerName: 'Alerta',
      width: 170,
      sortable: false,
      renderCell: ({ row }) =>
        row.abaixoMinimo ? (
          <Chip size="small" color="warning" icon={<WarningIcon />} label="Abaixo do mínimo" />
        ) : row.quantidade === 0 ? (
          <Chip size="small" label="Sem saldo" />
        ) : null,
    },
    {
      field: 'acoes',
      headerName: 'Ações',
      width: ehAdministrador ? 190 : 80,
      sortable: false,
      renderCell: ({ row }) => (
        <>
          {/* Operador só consulta: os botões de alteração só aparecem para o Administrador */}
          {ehAdministrador && (
            <>
              <Tooltip title="Entrada">
                <IconButton
                  onClick={() => {
                    setEntradaDe(row)
                    setEntradaAberta(true)
                  }}
                >
                  <AddBoxIcon color="success" />
                </IconButton>
              </Tooltip>
              <Tooltip title="Ajustar saldo (contagem)">
                <IconButton onClick={() => setAjusteDe(row)}>
                  <TuneIcon />
                </IconButton>
              </Tooltip>
              <Tooltip title="Estoque mínimo">
                <IconButton onClick={() => setMinimoDe(row)}>
                  <WarningIcon />
                </IconButton>
              </Tooltip>
            </>
          )}
          <Tooltip title="Histórico de movimentações">
            <IconButton onClick={() => setHistoricoDe(row)}>
              <HistoryIcon />
            </IconButton>
          </Tooltip>
        </>
      ),
    },
  ]

  if (lojas.length === 0) {
    return (
      <Alert severity="info">
        {ehAdministrador
          ? 'Cadastre uma loja ativa antes de controlar o estoque.'
          : 'Você ainda não está vinculado a nenhuma loja ativa. Fale com o Administrador.'}
      </Alert>
    )
  }

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Estoque</Typography>
        {ehAdministrador && (
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => {
              setEntradaDe(null)
              setEntradaAberta(true)
            }}
          >
            Entrada de mercadoria
          </Button>
        )}
      </Stack>

      <Stack direction="row" spacing={2} sx={{ mb: 2, flexWrap: 'wrap', rowGap: 2 }}>
        <SeletorLoja label="Loja" size="small" sx={{ minWidth: 200 }} value={lojaId ?? ''} onChange={filtrar(setLojaEscolhida)} />
        <TextField label="Buscar produto" size="small" value={nome} onChange={(e) => filtrar(setNome)(e.target.value)} />
        <SeletorCategoria
          label="Categoria"
          size="small"
          sx={{ minWidth: 220 }}
          rotuloVazio="Todas"
          value={categoriaId}
          onChange={filtrar(setCategoriaId)}
        />
        <TextField
          select
          label="Situação"
          size="small"
          sx={{ minWidth: 180 }}
          value={situacao}
          onChange={(e) => filtrar(setSituacao)(e.target.value as SituacaoEstoque | '')}
        >
          <MenuItem value="">Todas</MenuItem>
          {SITUACOES_ESTOQUE.map((s) => (
            <MenuItem key={s.valor} value={s.valor}>
              {s.rotulo}
            </MenuItem>
          ))}
        </TextField>
      </Stack>

      {error && <Alert severity="error" sx={{ mb: 2 }}>{mensagemDeErro(error)}</Alert>}

      <Box sx={{ height: 560 }}>
        <DataGrid
          rows={data?.content ?? []}
          columns={colunas}
          // Cada linha precisa de um id único; aqui a chave é o par produto + loja
          getRowId={(s) => `${s.produtoId}-${s.lojaId}`}
          rowCount={data?.page.totalElements ?? 0}
          loading={isFetching}
          paginationMode="server"
          paginationModel={paginacao}
          onPaginationModelChange={setPaginacao}
          pageSizeOptions={[20, 50, 100]}
          disableColumnFilter
          disableRowSelectionOnClick
        />
      </Box>

      <EntradaDialog
        aberto={entradaAberta}
        saldo={entradaDe}
        salvando={entrada.isPending}
        aoFechar={() => setEntradaAberta(false)}
        aoSalvar={(produtoId, quantidade, observacao) => entrada.mutate({ produtoId, quantidade, observacao })}
      />
      <AjusteDialog saldo={ajusteDe} salvando={ajuste.isPending} aoFechar={() => setAjusteDe(null)} aoSalvar={(d) => ajuste.mutate(d)} />
      <MinimoDialog saldo={minimoDe} salvando={minimo.isPending} aoFechar={() => setMinimoDe(null)} aoSalvar={(d) => minimo.mutate(d)} />
      <HistoricoDialog saldo={historicoDe} aoFechar={() => setHistoricoDe(null)} />
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

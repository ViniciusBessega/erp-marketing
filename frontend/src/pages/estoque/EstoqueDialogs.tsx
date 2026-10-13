import { useEffect, useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Controller, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import {
  Autocomplete,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import { listarMovimentacoes } from '../../api/estoque'
import { listarProdutos } from '../../api/produtos'
import { CampoTexto } from '../../components/CampoTexto'
import { MiniaturaProduto } from '../../components/MiniaturaProduto'
import { SeletorCategoria } from '../../components/SeletorCategoria'
import type { ProdutoResumo } from '../../types/catalogo'
import { ROTULO_MOVIMENTACAO, type Movimentacao, type Saldo } from '../../types/estoque'
import { formatarDataHora } from '../../utils/formato'

// ---------------------------------------------------------------- Entrada (RF23)

const esquemaEntrada = z.object({
  produtoId: z.number({ error: 'Escolha o produto.' }),
  quantidade: z.number({ error: 'Informe a quantidade.' }).int('Use um número inteiro.').positive('Deve ser maior que zero.'),
  observacao: z.string().max(255, 'Máximo de 255 caracteres.'),
})
type DadosEntrada = z.infer<typeof esquemaEntrada>

interface PropsEntrada {
  aberto: boolean
  /** Produto já escolhido (entrada a partir de uma linha) ou null (escolher o produto no diálogo) */
  saldo: Saldo | null
  salvando: boolean
  aoFechar: () => void
  aoSalvar: (produtoId: number, quantidade: number, observacao: string) => void
}

/**
 * O conteúdo só é montado enquanto o diálogo está aberto (e com "key" diferente a cada abertura).
 * Assim, cada entrada começa do zero: sem o texto da busca anterior, sem o produto anterior escolhido.
 * Antes, o Dialog só ficava escondido e o Autocomplete guardava a busca antiga.
 */
export function EntradaDialog(props: PropsEntrada) {
  return (
    <Dialog open={props.aberto} onClose={props.aoFechar} fullWidth maxWidth="sm">
      {props.aberto && <ConteudoEntrada key={props.saldo?.produtoId ?? 'nova'} {...props} />}
    </Dialog>
  )
}

function ConteudoEntrada({ saldo, salvando, aoFechar, aoSalvar }: PropsEntrada) {
  const { control, handleSubmit } = useForm<DadosEntrada>({
    resolver: zodResolver(esquemaEntrada),
    defaultValues: { produtoId: saldo?.produtoId, observacao: '' },
  })
  const [busca, setBusca] = useState('')
  const [categoriaId, setCategoriaId] = useState<number | ''>('')

  // Busca de produtos ativos pela categoria e pelo nome digitado (inclui subcategorias da categoria escolhida)
  const { data: encontrados, isFetching } = useQuery({
    queryKey: ['produtos', 'busca', categoriaId, busca],
    queryFn: () =>
      listarProdutos({ nome: busca || undefined, categoriaId: categoriaId || undefined, ativo: true, page: 0, size: 50 }),
    enabled: !saldo,
    placeholderData: keepPreviousData,
  })

  return (
    <form onSubmit={handleSubmit((d) => aoSalvar(d.produtoId, d.quantidade, d.observacao))} noValidate>
      <DialogTitle>Entrada de mercadoria</DialogTitle>
      <DialogContent>
        <Stack spacing={2} sx={{ mt: 1 }}>
          {saldo ? (
            <Typography>
              Produto: <strong>{saldo.produtoNome}</strong> (saldo atual: {saldo.quantidade})
            </Typography>
          ) : (
            <>
              <SeletorCategoria
                label="Categoria"
                rotuloVazio="Todas as categorias"
                value={categoriaId}
                onChange={setCategoriaId}
                helperText="Escolha uma categoria para ver só os produtos dela."
                fullWidth
              />
              <Controller
                control={control}
                name="produtoId"
                render={({ field, fieldState }) => (
                  <Autocomplete<ProdutoResumo>
                    // "key": ao trocar a categoria, o campo de produto é recriado vazio
                    key={categoriaId}
                    options={encontrados?.content ?? []}
                    loading={isFetching}
                    loadingText="Buscando..."
                    noOptionsText="Nenhum produto encontrado"
                    getOptionLabel={(p) => p.nome}
                    // Cada opção mostra a miniatura da foto principal, o nome e o caminho da categoria,
                    // para reconhecer o produto e diferenciar produtos parecidos
                    renderOption={({ key, ...props }, p) => (
                      <li key={key} {...props}>
                        <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
                          <MiniaturaProduto produtoId={p.id} imagemId={p.imagemPrincipalId} />
                          <Stack>
                            <span>{p.nome}</span>
                            <Typography variant="caption" color="text.secondary">
                              {p.categoriaCaminho}
                            </Typography>
                          </Stack>
                        </Stack>
                      </li>
                    )}
                    // O filtro é feito no servidor (pela busca), então o Autocomplete não filtra de novo
                    filterOptions={(opcoes) => opcoes}
                    // Só atualiza a busca quando o usuário digita ou limpa. Ao escolher um produto, o campo
                    // recebe o nome dele ("reset"); se isso virasse busca, a lista ficaria só com ele.
                    onInputChange={(_, texto, motivo) => {
                      if (motivo === 'input' || motivo === 'clear') setBusca(texto)
                    }}
                    onChange={(_, produto) => {
                      field.onChange(produto?.id)
                      if (!produto) setBusca('')
                    }}
                    renderInput={(params) => (
                      <TextField
                        {...params}
                        label="Produto"
                        placeholder="Clique para ver a lista ou digite parte do nome"
                        error={!!fieldState.error}
                        helperText={fieldState.error?.message}
                      />
                    )}
                  />
                )}
              />
            </>
          )}
          <CampoTexto control={control} name="quantidade" label="Quantidade recebida" type="number" autoFocus={!!saldo} />
          <CampoTexto control={control} name="observacao" label="Observação (opcional)" placeholder="Ex.: nota fiscal 1234" />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={aoFechar}>Cancelar</Button>
        <Button type="submit" variant="contained" disabled={salvando}>
          Registrar entrada
        </Button>
      </DialogActions>
    </form>
  )
}

// ---------------------------------------------------------------- Ajuste por contagem (RF23)

const esquemaAjuste = z.object({
  saldoContado: z.number({ error: 'Informe o saldo contado.' }).int('Use um número inteiro.').min(0, 'Não pode ser negativo.'),
  motivo: z.string().trim().min(1, 'Informe o motivo do ajuste.').max(255, 'Máximo de 255 caracteres.'),
})
type DadosAjuste = z.infer<typeof esquemaAjuste>

interface PropsSaldo<T> {
  /** Linha de estoque escolhida; o diálogo fica aberto enquanto não for null */
  saldo: Saldo | null
  salvando: boolean
  aoFechar: () => void
  aoSalvar: (dados: T) => void
}

export function AjusteDialog({ saldo, salvando, aoFechar, aoSalvar }: PropsSaldo<DadosAjuste>) {
  const { control, handleSubmit, reset } = useForm<DadosAjuste>({ resolver: zodResolver(esquemaAjuste) })
  useEffect(() => {
    if (saldo) reset({ saldoContado: saldo.quantidade, motivo: '' })
  }, [saldo, reset])

  return (
    <Dialog open={saldo !== null} onClose={aoFechar} fullWidth maxWidth="xs">
      <form onSubmit={handleSubmit(aoSalvar)} noValidate>
        <DialogTitle>Ajustar saldo</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Typography>
              {saldo?.produtoNome} — saldo no sistema: <strong>{saldo?.quantidade}</strong>
            </Typography>
            <CampoTexto
              control={control}
              name="saldoContado"
              label="Saldo contado na loja"
              type="number"
              helperText="O sistema registra a diferença entre o contado e o saldo atual."
              autoFocus
            />
            <CampoTexto control={control} name="motivo" label="Motivo" placeholder="Ex.: contagem de fim de mês" />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={aoFechar}>Cancelar</Button>
          <Button type="submit" variant="contained" disabled={salvando}>
            Ajustar
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

// ---------------------------------------------------------------- Estoque mínimo (RF22)

const esquemaMinimo = z.object({
  estoqueMinimo: z.number({ error: 'Informe o estoque mínimo.' }).int('Use um número inteiro.').min(0, 'Não pode ser negativo.'),
})
type DadosMinimo = z.infer<typeof esquemaMinimo>

export function MinimoDialog({ saldo, salvando, aoFechar, aoSalvar }: PropsSaldo<DadosMinimo>) {
  const { control, handleSubmit, reset } = useForm<DadosMinimo>({ resolver: zodResolver(esquemaMinimo) })
  useEffect(() => {
    if (saldo) reset({ estoqueMinimo: saldo.estoqueMinimo })
  }, [saldo, reset])

  return (
    <Dialog open={saldo !== null} onClose={aoFechar} fullWidth maxWidth="xs">
      <form onSubmit={handleSubmit(aoSalvar)} noValidate>
        <DialogTitle>Estoque mínimo</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Typography>{saldo?.produtoNome}</Typography>
            <CampoTexto
              control={control}
              name="estoqueMinimo"
              label="Estoque mínimo"
              type="number"
              helperText="Abaixo deste saldo, o sistema mostra um alerta. Zero desliga o alerta."
              autoFocus
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={aoFechar}>Cancelar</Button>
          <Button type="submit" variant="contained" disabled={salvando}>
            Salvar
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

// ---------------------------------------------------------------- Histórico (RF25)

export function HistoricoDialog({ saldo, aoFechar }: { saldo: Saldo | null; aoFechar: () => void }) {
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })
  const { data, isFetching } = useQuery({
    queryKey: ['movimentacoes', saldo?.lojaId, saldo?.produtoId, paginacao],
    queryFn: () => listarMovimentacoes(saldo!.lojaId, saldo!.produtoId, paginacao.page, paginacao.pageSize),
    enabled: saldo !== null,
    placeholderData: keepPreviousData,
  })

  const colunas: GridColDef<Movimentacao>[] = [
    { field: 'dataHora', headerName: 'Data', width: 150, sortable: false, valueFormatter: (v: string) => formatarDataHora(v) },
    { field: 'tipo', headerName: 'Tipo', width: 190, sortable: false, valueGetter: (v: Movimentacao['tipo']) => ROTULO_MOVIMENTACAO[v] },
    {
      field: 'quantidade',
      headerName: 'Quantidade',
      width: 110,
      sortable: false,
      type: 'number',
      // Mostra o sinal: +5 entrou, -3 saiu
      valueFormatter: (v: number) => (v > 0 ? `+${v}` : String(v)),
    },
    { field: 'usuarioNome', headerName: 'Usuário', width: 150, sortable: false },
    {
      field: 'observacao',
      headerName: 'Observação',
      flex: 1,
      sortable: false,
      valueGetter: (v: string | null, row) => v ?? (row.vendaId ? `Venda nº ${row.vendaId}` : ''),
    },
  ]

  return (
    <Dialog open={saldo !== null} onClose={aoFechar} fullWidth maxWidth="lg">
      <DialogTitle>
        Movimentações — {saldo?.produtoNome} ({saldo?.lojaNome})
      </DialogTitle>
      <DialogContent>
        <Box sx={{ height: 460 }}>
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
      </DialogContent>
      <DialogActions>
        <Button onClick={aoFechar}>Fechar</Button>
      </DialogActions>
    </Dialog>
  )
}

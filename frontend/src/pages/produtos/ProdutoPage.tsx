import { useEffect, useState } from 'react'
import { Link as RouterLink, useNavigate, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import dayjs, { type Dayjs } from 'dayjs'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Divider,
  FormControlLabel,
  Paper,
  Stack,
  Switch,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import { mensagemDeErro } from '../../api/erros'
import { alterarSituacaoProduto, buscarProduto, criarProduto, editarProduto } from '../../api/produtos'
import { useAuth } from '../../auth/useAuth'
import { CampoTexto } from '../../components/CampoTexto'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { SeletorCategoria } from '../../components/SeletorCategoria'
import { chaveFiltro, FILTRO_VAZIO, type FiltroAnalise } from '../../types/analise'
import type { ProdutoEntrada } from '../../types/catalogo'
import { FiltrosAnalise } from '../analises/FiltrosAnalise'
import { HistoricoVendasProduto } from './HistoricoVendasProduto'
import { ProdutoImagens } from './ProdutoImagens'

const esquema = z
  .object({
    categoriaId: z.number({ error: 'Escolha a categoria.' }),
    nome: z.string().trim().min(1, 'Informe o nome do produto.').max(150, 'Máximo de 150 caracteres.'),
    descricao: z.string(),
    preco: z.number({ error: 'Informe o preço.' }).positive('O preço deve ser maior que zero.'),
    temPromocao: z.boolean(),
    precoPromocional: z.number().optional(),
    // z.custom: o Zod aceita aqui um objeto Dayjs (data do DatePicker) ou null
    promocaoInicio: z.custom<Dayjs | null>(),
    promocaoFim: z.custom<Dayjs | null>(),
  })
  // RN12 / CHECK ck_produto_promocao: os três campos juntos e coerentes. O back confere de novo.
  .superRefine((d, ctx) => {
    if (!d.temPromocao) return
    if (d.precoPromocional === undefined || d.precoPromocional <= 0) {
      ctx.addIssue({ code: 'custom', path: ['precoPromocional'], message: 'Informe o preço promocional.' })
    } else if (d.precoPromocional >= d.preco) {
      ctx.addIssue({ code: 'custom', path: ['precoPromocional'], message: 'Deve ser menor que o preço normal.' })
    }
    if (!d.promocaoInicio?.isValid()) {
      ctx.addIssue({ code: 'custom', path: ['promocaoInicio'], message: 'Informe o início.' })
    }
    if (!d.promocaoFim?.isValid()) {
      ctx.addIssue({ code: 'custom', path: ['promocaoFim'], message: 'Informe o fim.' })
    } else if (d.promocaoInicio?.isValid() && d.promocaoFim.isBefore(d.promocaoInicio, 'day')) {
      ctx.addIssue({ code: 'custom', path: ['promocaoFim'], message: 'O fim deve ser igual ou depois do início.' })
    }
  })
type DadosProduto = z.infer<typeof esquema>

/** Converte os dados do formulário no formato que o back espera (datas como AAAA-MM-DD). */
function paraEntrada(d: DadosProduto): ProdutoEntrada {
  return {
    categoriaId: d.categoriaId,
    nome: d.nome,
    descricao: d.descricao,
    preco: d.preco,
    precoPromocional: d.temPromocao ? (d.precoPromocional ?? null) : null,
    promocaoInicio: d.temPromocao ? (d.promocaoInicio?.format('YYYY-MM-DD') ?? null) : null,
    promocaoFim: d.temPromocao ? (d.promocaoFim?.format('YYYY-MM-DD') ?? null) : null,
  }
}

/** RF18, RF19, RF21: cadastro do produto, imagens e saldo por loja. Rotas /produtos/novo e /produtos/:id. */
export function ProdutoPage() {
  // useParams lê os pedaços variáveis da URL: em /produtos/15, id = "15"; em /produtos/novo, id é undefined
  const { id } = useParams()
  const produtoId = id ? Number(id) : null
  const { ehAdministrador } = useAuth()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)
  // Filtro do histórico de vendas (período, loja, canal): estado desta tela, passado ao histórico por props
  const [filtroVendas, setFiltroVendas] = useState<FiltroAnalise>(FILTRO_VAZIO)

  const { data: produto, isLoading, error } = useQuery({
    queryKey: ['produto', produtoId],
    queryFn: () => buscarProduto(produtoId!),
    enabled: produtoId !== null, // em /produtos/novo não há o que buscar
  })

  const { control, handleSubmit, reset } = useForm<DadosProduto>({
    resolver: zodResolver(esquema),
    defaultValues: { nome: '', descricao: '', temPromocao: false, promocaoInicio: null, promocaoFim: null },
  })
  const temPromocao = useWatch({ control, name: 'temPromocao' })

  useEffect(() => {
    if (produto) {
      reset({
        categoriaId: produto.categoriaId,
        nome: produto.nome,
        descricao: produto.descricao ?? '',
        preco: produto.preco,
        temPromocao: produto.precoPromocional !== null,
        precoPromocional: produto.precoPromocional ?? undefined,
        promocaoInicio: produto.promocaoInicio ? dayjs(produto.promocaoInicio) : null,
        promocaoFim: produto.promocaoFim ? dayjs(produto.promocaoFim) : null,
      })
    }
  }, [produto, reset])

  const salvar = useMutation({
    mutationFn: (d: DadosProduto) =>
      produtoId ? editarProduto(produtoId, paraEntrada(d)) : criarProduto(paraEntrada(d)),
    onSuccess: (salvo) => {
      queryClient.setQueryData(['produto', salvo.id], salvo)
      queryClient.invalidateQueries({ queryKey: ['produtos'] })
      queryClient.invalidateQueries({ queryKey: ['categorias'] }) // contagem de produtos por categoria
      if (produtoId) {
        setMensagem({ tipo: 'success', texto: 'Produto salvo.' })
      } else {
        // Depois de criar, vai para a página do produto, onde dá para enviar as imagens
        navigate(`/produtos/${salvo.id}`, { replace: true })
      }
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  const alterarSituacao = useMutation({
    mutationFn: () => alterarSituacaoProduto(produtoId!, !produto!.ativo),
    onSuccess: (salvo) => {
      queryClient.setQueryData(['produto', salvo.id], salvo)
      queryClient.invalidateQueries({ queryKey: ['produtos'] })
      setMensagem({ tipo: 'success', texto: salvo.ativo ? 'Produto ativado.' : 'Produto desativado.' })
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  if (produtoId && isLoading) return <CircularProgress />
  if (error) return <Alert severity="error">{mensagemDeErro(error)}</Alert>

  const somenteLeitura = !ehAdministrador

  return (
    <Paper sx={{ p: 3, maxWidth: 960 }}>
      <Stack direction="row" spacing={2} sx={{ mb: 2, alignItems: 'center' }}>
        <Button component={RouterLink} to="/produtos" startIcon={<ArrowBackIcon />}>
          Produtos
        </Button>
        <Typography variant="h5" sx={{ flexGrow: 1 }}>
          {produto ? produto.nome : 'Novo produto'}
        </Typography>
        {produto && (
          <>
            {produto.emPromocao && <Chip label="Em promoção hoje" color="secondary" />}
            <Chip label={produto.ativo ? 'Ativo' : 'Inativo'} color={produto.ativo ? 'success' : 'default'} />
            {ehAdministrador && (
              <Button color={produto.ativo ? 'warning' : 'success'} onClick={() => alterarSituacao.mutate()}>
                {produto.ativo ? 'Desativar' : 'Ativar'}
              </Button>
            )}
          </>
        )}
      </Stack>

      <form onSubmit={handleSubmit((d) => salvar.mutate(d))} noValidate>
        <Stack spacing={2}>
          <Controller
            control={control}
            name="categoriaId"
            render={({ field, fieldState }) => (
              <SeletorCategoria
                label="Categoria"
                somenteFolhas
                value={field.value ?? ''}
                onChange={(valor) => field.onChange(valor === '' ? undefined : valor)}
                error={!!fieldState.error}
                helperText={
                  fieldState.error?.message ??
                  'Só aparecem as categorias do nível mais específico (sem subcategorias).'
                }
                disabled={somenteLeitura}
                fullWidth
              />
            )}
          />
          <CampoTexto control={control} name="nome" label="Nome" disabled={somenteLeitura} />
          <CampoTexto
            control={control}
            name="descricao"
            label="Descrição"
            multiline
            minRows={3}
            disabled={somenteLeitura}
          />
          <CampoTexto
            control={control}
            name="preco"
            label="Preço (R$)"
            type="number"
            slotProps={{ htmlInput: { step: '0.01', min: 0 } }}
            helperText="Preço único em todos os canais"
            disabled={somenteLeitura}
            sx={{ maxWidth: 240 }}
          />

          <Controller
            control={control}
            name="temPromocao"
            render={({ field }) => (
              <FormControlLabel
                control={<Switch checked={field.value} onChange={(e) => field.onChange(e.target.checked)} />}
                label="Este produto tem promoção"
                disabled={somenteLeitura}
              />
            )}
          />
          {temPromocao && (
            <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
              <CampoTexto
                control={control}
                name="precoPromocional"
                label="Preço promocional (R$)"
                type="number"
                slotProps={{ htmlInput: { step: '0.01', min: 0 } }}
                disabled={somenteLeitura}
              />
              {/* DatePicker: calendário do MUI. Trabalha com objetos Dayjs, não com texto. */}
              {(['promocaoInicio', 'promocaoFim'] as const).map((nome) => (
                <Controller
                  key={nome}
                  control={control}
                  name={nome}
                  render={({ field, fieldState }) => (
                    <DatePicker
                      label={nome === 'promocaoInicio' ? 'Início da promoção' : 'Fim da promoção'}
                      value={field.value}
                      onChange={field.onChange}
                      disabled={somenteLeitura}
                      slotProps={{
                        textField: { fullWidth: true, error: !!fieldState.error, helperText: fieldState.error?.message },
                      }}
                    />
                  )}
                />
              ))}
            </Stack>
          )}
          {temPromocao && (
            <Typography variant="body2" color="text.secondary">
              Fora deste período, o preço promocional não vale e as campanhas não podem citar a promoção.
            </Typography>
          )}

          {!somenteLeitura && (
            <Button type="submit" variant="contained" disabled={salvar.isPending} sx={{ alignSelf: 'flex-start' }}>
              {produtoId ? 'Salvar' : 'Criar produto'}
            </Button>
          )}
        </Stack>
      </form>

      {produto && (
        <>
          <Divider sx={{ my: 3 }} />
          <ProdutoImagens produtoId={produto.id} imagens={produto.imagens} podeEditar={ehAdministrador} />

          <Divider sx={{ my: 3 }} />
          <Typography variant="h6" gutterBottom>
            Estoque por loja
          </Typography>
          {produto.saldos.length === 0 ? (
            <Typography color="text.secondary">Sem estoque registrado. Dê entrada na tela Estoque.</Typography>
          ) : (
            <Table size="small" sx={{ maxWidth: 600 }}>
              <TableHead>
                <TableRow>
                  <TableCell>Loja</TableCell>
                  <TableCell align="right">Saldo</TableCell>
                  <TableCell align="right">Mínimo</TableCell>
                  <TableCell />
                </TableRow>
              </TableHead>
              <TableBody>
                {produto.saldos.map((s) => (
                  <TableRow key={s.lojaId}>
                    <TableCell>{s.lojaNome}</TableCell>
                    <TableCell align="right">{s.quantidade}</TableCell>
                    <TableCell align="right">{s.estoqueMinimo || '—'}</TableCell>
                    <TableCell>{s.abaixoMinimo && <Chip size="small" color="warning" label="Abaixo do mínimo" />}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}

          <Divider sx={{ my: 3 }} />
          <Typography variant="h6" gutterBottom>
            Vendas por loja e histórico
          </Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            Sem período escolhido, mostra os últimos 12 meses.
          </Typography>
          <FiltrosAnalise valor={filtroVendas} onChange={setFiltroVendas} />
          {/* key: ao trocar o filtro, o histórico é recriado e a tabela volta para a primeira página */}
          <Box sx={{ mt: 2 }}>
            <HistoricoVendasProduto key={chaveFiltro(filtroVendas)} produtoId={produto.id} filtro={filtroVendas} />
          </Box>
        </>
      )}

      {!produto && (
        <Alert severity="info" sx={{ mt: 3 }}>
          Depois de criar o produto você poderá enviar as imagens.
        </Alert>
      )}
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

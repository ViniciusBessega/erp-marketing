import { useState } from 'react'
import { Link as RouterLink, useNavigate } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Controller, useFieldArray, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import dayjs, { type Dayjs } from 'dayjs'
import { DateTimePicker } from '@mui/x-date-pickers/DateTimePicker'
import {
  Alert,
  Button,
  Divider,
  IconButton,
  MenuItem,
  Paper,
  Stack,
  ToggleButton,
  ToggleButtonGroup,
  Typography,
} from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import DeleteIcon from '@mui/icons-material/Delete'
import { mensagemDeErro } from '../../api/erros'
import { buscarLoja } from '../../api/lojas'
import { registrarVenda } from '../../api/vendas'
import { CampoTexto } from '../../components/CampoTexto'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { SeletorCliente } from '../../components/SeletorCliente'
import { SeletorLoja } from '../../components/SeletorLoja'
import { SeletorProduto } from '../../components/SeletorProduto'
import { useLojasOpcoes } from '../../hooks/useLojasOpcoes'
import type { ProdutoResumo } from '../../types/catalogo'
import { TIPOS_PESSOA, type ClienteOpcao, type TipoPessoa } from '../../types/cliente'
import type { TipoLoja } from '../../types/loja'
import { FORMAS_PAGAMENTO, ROTULO_CANAL, type CanalVenda, type VendaEntrada } from '../../types/venda'
import { invalidarVendasEEstoque } from '../../utils/cache'
import { formatarMoeda } from '../../utils/formato'

/** RN16: canais que cada tipo de loja aceita. */
const CANAIS_POR_TIPO: Record<TipoLoja, CanalVenda[]> = {
  FISICA: ['BALCAO'],
  ONLINE: ['ONLINE'],
  MISTA: ['BALCAO', 'ONLINE'],
}

const esquemaItem = z
  .object({
    // z.custom com uma função de validação: aceita o objeto do produto escolhido, mas não null
    produto: z.custom<ProdutoResumo | null>((p) => p != null, 'Escolha o produto.'),
    quantidade: z.number({ error: 'Informe a quantidade.' }).int('Use um número inteiro.').positive('Mínimo 1.'),
    precoUnitario: z.number({ error: 'Informe o preço.' }).min(0, 'Não pode ser negativo.'),
    desconto: z.number().min(0, 'Não pode ser negativo.').optional(),
  })
  // Mesma regra do back: o desconto não passa do valor da linha
  .refine((i) => (i.desconto ?? 0) <= i.quantidade * i.precoUnitario, {
    path: ['desconto'],
    message: 'Maior que o valor da linha.',
  })

const esquema = z
  .object({
    lojaId: z.number({ error: 'Escolha a loja.' }),
    canal: z.enum(['BALCAO', 'ONLINE'], { error: 'Escolha o canal.' }),
    plataformaOnlineId: z.number().optional(),
    formaPagamento: z.enum(['DINHEIRO', 'PIX', 'DEBITO', 'CREDITO', 'BOLETO', 'OUTRO'], {
      error: 'Escolha a forma de pagamento.',
    }),
    cliente: z.custom<ClienteOpcao | null>(),
    dataHora: z
      .custom<Dayjs | null>()
      .refine((d) => d !== null && d.isValid(), 'Informe a data e a hora.')
      .refine((d) => d === null || !d.isAfter(dayjs().add(5, 'minute')), 'A data não pode ser futura.'),
    itens: z.array(esquemaItem).min(1, 'Inclua ao menos um item.'),
  })
  .superRefine((d, ctx) => {
    if (d.canal === 'ONLINE' && d.plataformaOnlineId === undefined) {
      ctx.addIssue({ code: 'custom', path: ['plataformaOnlineId'], message: 'Escolha a plataforma.' })
    }
  })
type DadosVenda = z.infer<typeof esquema>

const ITEM_VAZIO = { produto: null, quantidade: 1, precoUnitario: undefined as unknown as number, desconto: undefined }

/** Subtotal de uma linha: quantidade × preço − desconto (o total oficial é calculado no back). */
function subtotal(item: { quantidade?: number; precoUnitario?: number; desconto?: number }) {
  return (item.quantidade ?? 0) * (item.precoUnitario ?? 0) - (item.desconto ?? 0)
}

/** RN12: o preço promocional só vale dentro do período da promoção. Sugere o preço válido na data da venda. */
function precoSugerido(produto: ProdutoResumo, data: Dayjs | null) {
  const dia = (data ?? dayjs()).format('YYYY-MM-DD')
  const emPromocao =
    produto.precoPromocional !== null &&
    produto.promocaoInicio !== null &&
    produto.promocaoFim !== null &&
    dia >= produto.promocaoInicio &&
    dia <= produto.promocaoFim
  return emPromocao ? produto.precoPromocional! : produto.preco
}

/** RF31, RF32: registro de venda com itens. O back baixa o estoque na mesma operação. */
export function NovaVendaPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)
  const { data: lojas = [] } = useLojasOpcoes()
  // Filtro da busca de cliente: pessoa física ou empresa. Não faz parte da venda, por isso é um useState simples
  const [tipoCliente, setTipoCliente] = useState<TipoPessoa>('FISICA')

  const { control, handleSubmit, setValue, getValues, formState } = useForm<DadosVenda>({
    resolver: zodResolver(esquema),
    defaultValues: { cliente: null, dataHora: dayjs(), itens: [ITEM_VAZIO] },
  })
  // useFieldArray controla a lista de itens: "fields" são as linhas; append/remove acrescentam e tiram linhas
  const { fields, append, remove, replace } = useFieldArray({ control, name: 'itens' })

  // useWatch "observa" campos: o componente redesenha quando eles mudam
  const lojaId = useWatch({ control, name: 'lojaId' })
  const canal = useWatch({ control, name: 'canal' })
  const itens = useWatch({ control, name: 'itens' })

  const tipoLoja = lojas.find((l) => l.id === lojaId)?.tipo
  const canaisPermitidos = tipoLoja ? CANAIS_POR_TIPO[tipoLoja] : []

  // As plataformas só vêm na loja completa; busca quando a loja escolhida vende online
  const { data: loja } = useQuery({
    queryKey: ['loja', lojaId],
    queryFn: () => buscarLoja(lojaId),
    enabled: lojaId !== undefined && tipoLoja !== 'FISICA',
  })
  const plataformas = loja?.plataformas.filter((p) => p.ativo) ?? []

  const total = (itens ?? []).reduce((soma, item) => soma + subtotal(item), 0)

  /** Trocou a loja: o canal passa a ser o primeiro permitido e os itens são limpos (o saldo é por loja). */
  function trocarLoja(novaLojaId: number | '') {
    if (novaLojaId === '') return
    setValue('lojaId', novaLojaId, { shouldValidate: true })
    const tipo = lojas.find((l) => l.id === novaLojaId)?.tipo
    if (tipo) setValue('canal', CANAIS_POR_TIPO[tipo][0])
    setValue('plataformaOnlineId', undefined)
    replace([ITEM_VAZIO])
  }

  /** Escolheu o produto de uma linha: preenche o preço sugerido (o usuário pode alterar). */
  function escolherProduto(indice: number, produto: ProdutoResumo | null) {
    setValue(`itens.${indice}.produto`, produto, { shouldValidate: true })
    if (produto) {
      setValue(`itens.${indice}.precoUnitario`, precoSugerido(produto, getValues('dataHora')), { shouldValidate: true })
    }
  }

  const salvar = useMutation({
    mutationFn: (d: DadosVenda) => {
      const venda: VendaEntrada = {
        lojaId: d.lojaId,
        canal: d.canal,
        plataformaOnlineId: d.canal === 'ONLINE' ? (d.plataformaOnlineId ?? null) : null,
        formaPagamento: d.formaPagamento,
        clienteId: d.cliente?.id ?? null,
        dataHora: d.dataHora!.format('YYYY-MM-DDTHH:mm:ss'),
        itens: d.itens.map((i) => ({
          produtoId: i.produto!.id,
          quantidade: i.quantidade,
          precoUnitario: i.precoUnitario,
          desconto: i.desconto ?? 0,
        })),
      }
      return registrarVenda(venda)
    },
    onSuccess: (venda) => {
      invalidarVendasEEstoque(queryClient)
      navigate(`/vendas/${venda.id}`, { state: { mensagem: 'Venda registrada e estoque baixado.' } })
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  const produtosEscolhidos = new Set((itens ?? []).map((i) => i.produto?.id).filter(Boolean))

  return (
    <Paper sx={{ p: 3, maxWidth: 1100 }}>
      <Stack direction="row" spacing={2} sx={{ mb: 2, alignItems: 'center' }}>
        <Button component={RouterLink} to="/vendas" startIcon={<ArrowBackIcon />}>
          Vendas
        </Button>
        <Typography variant="h5">Nova venda</Typography>
      </Stack>

      <form onSubmit={handleSubmit((d) => salvar.mutate(d))} noValidate>
        <Stack spacing={2}>
          <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
            <Controller
              control={control}
              name="lojaId"
              render={({ field, fieldState }) => (
                <SeletorLoja
                  label="Loja"
                  value={field.value ?? ''}
                  onChange={trocarLoja}
                  error={!!fieldState.error}
                  helperText={fieldState.error?.message}
                  fullWidth
                />
              )}
            />
            <CampoTexto control={control} name="canal" label="Canal" select disabled={!tipoLoja}>
              {canaisPermitidos.map((c) => (
                <MenuItem key={c} value={c}>
                  {ROTULO_CANAL[c]}
                </MenuItem>
              ))}
            </CampoTexto>
            {canal === 'ONLINE' && (
              <CampoTexto control={control} name="plataformaOnlineId" label="Plataforma" select>
                {plataformas.map((p) => (
                  <MenuItem key={p.id} value={p.id}>
                    {p.nome}
                  </MenuItem>
                ))}
              </CampoTexto>
            )}
          </Stack>

          <Stack direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
            <CampoTexto control={control} name="formaPagamento" label="Forma de pagamento" select>
              {FORMAS_PAGAMENTO.map((f) => (
                <MenuItem key={f.valor} value={f.valor}>
                  {f.rotulo}
                </MenuItem>
              ))}
            </CampoTexto>
            <Controller
              control={control}
              name="dataHora"
              render={({ field, fieldState }) => (
                <DateTimePicker
                  label="Data e hora"
                  value={field.value}
                  onChange={field.onChange}
                  disableFuture
                  slotProps={{
                    textField: {
                      fullWidth: true,
                      error: !!fieldState.error,
                      helperText: fieldState.error?.message ?? 'Altere só se a venda aconteceu antes.',
                    },
                  }}
                />
              )}
            />
            <Stack spacing={1} sx={{ width: '100%' }}>
              {/* ToggleButtonGroup "exclusive": só um botão fica marcado. Trocar o tipo limpa o cliente escolhido */}
              <ToggleButtonGroup
                exclusive
                size="small"
                color="primary"
                value={tipoCliente}
                onChange={(_, novo: TipoPessoa | null) => {
                  if (novo === null) return // clicar no botão já marcado não desmarca
                  setTipoCliente(novo)
                  setValue('cliente', null)
                }}
              >
                {TIPOS_PESSOA.map((t) => (
                  <ToggleButton key={t.valor} value={t.valor}>
                    {t.rotulo}
                  </ToggleButton>
                ))}
              </ToggleButtonGroup>
              <Controller
                control={control}
                name="cliente"
                render={({ field }) => (
                  <SeletorCliente
                    label={tipoCliente === 'JURIDICA' ? 'Empresa (opcional)' : 'Cliente (opcional)'}
                    tipoPessoa={tipoCliente}
                    value={field.value}
                    onChange={field.onChange}
                    helperText={
                      tipoCliente === 'JURIDICA'
                        ? 'Busque pela razão social, nome fantasia ou CNPJ.'
                        : 'Busque pelo nome ou CPF. Sem cliente, a venda fica anônima.'
                    }
                  />
                )}
              />
            </Stack>
          </Stack>

          <Divider />
          <Typography variant="h6">Itens</Typography>
          {!lojaId && <Alert severity="info">Escolha a loja para buscar os produtos com saldo nela.</Alert>}

          {/* Cada "field" tem um id estável gerado pelo useFieldArray, usado como key da linha */}
          {fields.map((linha, indice) => (
            <Stack key={linha.id} direction="row" spacing={1} sx={{ alignItems: 'flex-start' }}>
              <Controller
                control={control}
                name={`itens.${indice}.produto`}
                render={({ field, fieldState }) => (
                  <SeletorProduto
                    value={field.value}
                    onChange={(p) => {
                      if (p && produtosEscolhidos.has(p.id) && p.id !== field.value?.id) {
                        setMensagem({ tipo: 'error', texto: 'Este produto já está na venda. Altere a quantidade dele.' })
                        return
                      }
                      escolherProduto(indice, p)
                    }}
                    lojaId={lojaId}
                    soComSaldo
                    disabled={!lojaId}
                    error={!!fieldState.error}
                    helperText={fieldState.error?.message}
                    sx={{ flex: 3 }}
                  />
                )}
              />
              <CampoTexto
                control={control}
                name={`itens.${indice}.quantidade`}
                label="Qtd."
                type="number"
                slotProps={{ htmlInput: { min: 1, step: 1 } }}
                sx={{ flex: 1 }}
              />
              <CampoTexto
                control={control}
                name={`itens.${indice}.precoUnitario`}
                label="Preço unit. (R$)"
                type="number"
                slotProps={{ htmlInput: { min: 0, step: '0.01' } }}
                sx={{ flex: 1.3 }}
              />
              <CampoTexto
                control={control}
                name={`itens.${indice}.desconto`}
                label="Desconto (R$)"
                type="number"
                slotProps={{ htmlInput: { min: 0, step: '0.01' } }}
                sx={{ flex: 1.3 }}
              />
              <Typography sx={{ flex: 1.2, pt: 2, textAlign: 'right' }}>
                {formatarMoeda(subtotal(itens?.[indice] ?? {}))}
              </Typography>
              <IconButton
                aria-label="Remover item"
                onClick={() => remove(indice)}
                disabled={fields.length === 1}
                sx={{ mt: 1 }}
              >
                <DeleteIcon />
              </IconButton>
            </Stack>
          ))}
          {formState.errors.itens?.root && <Alert severity="error">{formState.errors.itens.root.message}</Alert>}

          <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center' }}>
            <Button startIcon={<AddIcon />} onClick={() => append(ITEM_VAZIO)} disabled={!lojaId}>
              Adicionar item
            </Button>
            <Typography variant="h6">Total: {formatarMoeda(total)}</Typography>
          </Stack>

          <Button type="submit" variant="contained" size="large" disabled={salvar.isPending} sx={{ alignSelf: 'flex-end' }}>
            Registrar venda
          </Button>
        </Stack>
      </form>
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

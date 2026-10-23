import { useState } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import dayjs, { type Dayjs } from 'dayjs'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'
import { Alert, Box, Button, Chip, Paper, Stack, TextField, Typography } from '@mui/material'
import LocalOfferIcon from '@mui/icons-material/LocalOffer'
import { aplicarPromocao } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import type { CampanhaDetalhe } from '../../types/campanha'
import type { PropostaPromocao as Proposta } from '../../types/slm'
import { formatarData, formatarDataHora, formatarMoeda } from '../../utils/formato'

/**
 * Regras do formulário: as mesmas do back (preço abaixo do normal, não começa no passado, fim depois do início).
 * É uma função porque o limite do preço depende do produto.
 */
function esquemaPromocao(precoNormal: number) {
  return z
    .object({
      precoPromocional: z
        .number({ error: 'Informe o preço promocional.' })
        .positive('O preço deve ser maior que zero.')
        .lt(precoNormal, `O preço promocional precisa ser menor que o preço normal (${formatarMoeda(precoNormal)}).`),
      inicio: z.custom<Dayjs | null>(),
      fim: z.custom<Dayjs | null>(),
    })
    .superRefine((d, ctx) => {
      if (!d.inicio || !d.inicio.isValid()) {
        ctx.addIssue({ code: 'custom', path: ['inicio'], message: 'Informe o primeiro dia.' })
      } else if (d.inicio.isBefore(dayjs(), 'day')) {
        ctx.addIssue({ code: 'custom', path: ['inicio'], message: 'A promoção não pode começar antes de hoje.' })
      }
      if (!d.fim || !d.fim.isValid()) {
        ctx.addIssue({ code: 'custom', path: ['fim'], message: 'Informe o último dia.' })
      } else if (d.inicio?.isValid() && d.fim.isBefore(d.inicio, 'day')) {
        ctx.addIssue({ code: 'custom', path: ['fim'], message: 'O último dia não pode ser antes do primeiro.' })
      }
    })
}
type DadosPromocao = z.infer<ReturnType<typeof esquemaPromocao>>

/** Valores iniciais do formulário: o que já foi aplicado ou, se nada foi, o que o ERP calculou da proposta. */
function valoresIniciais(p: Proposta): DadosPromocao {
  const base = p.aplicada
    ? { preco: p.aplicada.precoPromocional, inicio: p.aplicada.inicio, fim: p.aplicada.fim }
    : { preco: p.precoSugerido, inicio: p.inicioSugerido, fim: p.fimSugerido }
  return {
    precoPromocional: base.preco ?? (undefined as unknown as number),
    inicio: base.inicio ? dayjs(base.inicio) : null,
    fim: base.fim ? dayjs(base.fim) : null,
  }
}

interface Props {
  campanha: CampanhaDetalhe
  proposta: Proposta
  /** Rascunho ou gerada: ainda dá para aplicar ou trocar a promoção */
  editavel: boolean
  aoAtualizar: (nova: CampanhaDetalhe) => void
}

/**
 * A análise de promoção da IA interna (por que, como, desconto e datas) e o formulário em que o Administrador
 * revisa preço e datas e aplica a promoção no produto. Aplicada, ela vale nas vendas do período e vai para a IA
 * externa, que a anuncia na imagem e na legenda.
 */
export function PropostaPromocao({ campanha, proposta, editavel, aoAtualizar }: Props) {
  const queryClient = useQueryClient()
  const precoNormal = campanha.produtoPreco
  const [confirmando, setConfirmando] = useState<DadosPromocao | null>(null)

  // Os valores iniciais valem só na montagem. Quando a proposta muda (novo briefing ou promoção aplicada), quem
  // usa o componente troca a "key" e o React monta o formulário de novo, já com os valores novos
  const { control, handleSubmit } = useForm<DadosPromocao>({
    resolver: zodResolver(esquemaPromocao(precoNormal)),
    defaultValues: valoresIniciais(proposta),
  })

  // useWatch acompanha o preço digitado para mostrar o percentual de desconto na hora
  const precoDigitado = useWatch({ control, name: 'precoPromocional' })
  const percentual =
    typeof precoDigitado === 'number' && precoDigitado > 0 && precoDigitado < precoNormal
      ? Math.round((1 - precoDigitado / precoNormal) * 100)
      : null

  const aplicar = useMutation({
    mutationFn: (d: DadosPromocao) =>
      aplicarPromocao(campanha.id, {
        precoPromocional: d.precoPromocional,
        inicio: d.inicio!.format('YYYY-MM-DD'),
        fim: d.fim!.format('YYYY-MM-DD'),
      }),
    onSuccess: (nova) => {
      aoAtualizar(nova)
      // O preço do produto mudou: a lista de produtos e a tela de vendas precisam buscar de novo
      queryClient.invalidateQueries({ queryKey: ['produtos'] })
      setConfirmando(null)
    },
  })

  // Promoção que o produto já tem (de outra campanha ou do cadastro) e que ainda não acabou: será substituída
  const outraPromocao =
    campanha.produtoPrecoPromocional != null &&
    campanha.produtoPromocaoFim != null &&
    !dayjs(campanha.produtoPromocaoFim).isBefore(dayjs(), 'day') &&
    !(
      proposta.aplicada &&
      proposta.aplicada.precoPromocional === campanha.produtoPrecoPromocional &&
      proposta.aplicada.inicio === campanha.produtoPromocaoInicio &&
      proposta.aplicada.fim === campanha.produtoPromocaoFim
    )

  return (
    <Paper variant="outlined" sx={{ p: 2, mt: 2 }}>
      <Stack direction="row" spacing={1} sx={{ alignItems: 'center', mb: 1 }}>
        <LocalOfferIcon color="primary" />
        <Typography variant="h6">Proposta de promoção</Typography>
        {proposta.recomendada !== null && (
          <Chip
            size="small"
            color={proposta.recomendada ? 'success' : 'default'}
            label={proposta.recomendada ? 'A IA recomenda' : 'A IA não recomenda'}
          />
        )}
      </Stack>

      {proposta.motivo && (
        <Box sx={{ mb: 1 }}>
          <Typography variant="subtitle2">Por quê</Typography>
          <Typography variant="body2">{proposta.motivo}</Typography>
        </Box>
      )}
      {proposta.comoFazer && (
        <Box sx={{ mb: 1 }}>
          <Typography variant="subtitle2">Como fazer</Typography>
          <Typography variant="body2">{proposta.comoFazer}</Typography>
        </Box>
      )}
      {proposta.precoSugerido != null && (
        <Typography variant="body2" sx={{ mb: 1 }}>
          <strong>Proposta da IA:</strong> {proposta.percentualDesconto}% de desconto, de {formatarMoeda(precoNormal)} por{' '}
          {formatarMoeda(proposta.precoSugerido)}, de {formatarData(proposta.inicioSugerido)} a{' '}
          {formatarData(proposta.fimSugerido)} ({proposta.duracaoDias} {proposta.duracaoDias === 1 ? 'dia' : 'dias'}).
        </Typography>
      )}

      {proposta.aplicada && (
        <Alert severity="success" sx={{ my: 1 }}>
          Promoção aplicada ao produto em {formatarDataHora(proposta.aplicada.aplicadaEm)}:{' '}
          {formatarMoeda(proposta.aplicada.precoPromocional)} de {formatarData(proposta.aplicada.inicio)} a{' '}
          {formatarData(proposta.aplicada.fim)}. A imagem e a legenda geradas a partir de agora anunciam a promoção
          {dayjs(proposta.aplicada.inicio).isAfter(dayjs(), 'day') && ' com as datas, porque ela ainda não começou'}.
          {campanha.status === 'GERADA' && ' A versão já gerada é de antes: gere a imagem e a legenda de novo.'}
        </Alert>
      )}

      {editavel && (
        <>
          <Alert severity="info" sx={{ my: 1 }}>
            O sistema não sabe o custo dos produtos: confira se o desconto cabe na sua margem. Ao aplicar, o preço
            promocional passa a valer nas vendas do período, para todas as lojas.
          </Alert>
          {/* handleSubmit valida com o Zod; se estiver tudo certo, abre a confirmação com os valores */}
          <form onSubmit={handleSubmit((d) => setConfirmando(d))}>
            <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ alignItems: 'flex-start', mt: 1 }}>
              <Controller
                control={control}
                name="precoPromocional"
                render={({ field, fieldState }) => (
                  <TextField
                    label="Preço promocional (R$)"
                    type="number"
                    size="small"
                    // O input devolve texto; o formulário guarda número (ou undefined se apagou)
                    value={field.value ?? ''}
                    onChange={(e) => field.onChange(e.target.value === '' ? undefined : Number(e.target.value))}
                    slotProps={{ htmlInput: { step: '0.01', min: 0 } }}
                    error={!!fieldState.error}
                    helperText={
                      fieldState.error?.message ??
                      (percentual != null ? `${percentual}% de desconto sobre ${formatarMoeda(precoNormal)}` : ' ')
                    }
                    sx={{ width: 220 }}
                  />
                )}
              />
              <Controller
                control={control}
                name="inicio"
                render={({ field, fieldState }) => (
                  <DatePicker
                    label="Primeiro dia"
                    value={field.value}
                    onChange={field.onChange}
                    disablePast
                    slotProps={{
                      textField: {
                        size: 'small',
                        error: !!fieldState.error,
                        helperText: fieldState.error?.message ?? ' ',
                        sx: { width: 180 },
                      },
                    }}
                  />
                )}
              />
              <Controller
                control={control}
                name="fim"
                render={({ field, fieldState }) => (
                  <DatePicker
                    label="Último dia"
                    value={field.value}
                    onChange={field.onChange}
                    disablePast
                    slotProps={{
                      textField: {
                        size: 'small',
                        error: !!fieldState.error,
                        helperText: fieldState.error?.message ?? ' ',
                        sx: { width: 180 },
                      },
                    }}
                  />
                )}
              />
              <Button type="submit" variant="contained" startIcon={<LocalOfferIcon />} sx={{ mt: { md: 0.25 } }}>
                {proposta.aplicada ? 'Alterar a promoção' : 'Aplicar promoção ao produto'}
              </Button>
            </Stack>
          </form>
        </>
      )}

      <ConfirmacaoDialog
        aberto={confirmando !== null}
        titulo="Aplicar promoção ao produto"
        rotuloConfirmar="Aplicar"
        corConfirmar="primary"
        processando={aplicar.isPending}
        aoConfirmar={() => confirmando && aplicar.mutate(confirmando)}
        aoFechar={() => {
          setConfirmando(null)
          aplicar.reset()
        }}
      >
        {confirmando && (
          <>
            <strong>{campanha.produtoNome}</strong> por {formatarMoeda(confirmando.precoPromocional)} (em vez de{' '}
            {formatarMoeda(precoNormal)}), de {confirmando.inicio?.format('DD/MM/YYYY')} a{' '}
            {confirmando.fim?.format('DD/MM/YYYY')}. Nesse período, as vendas do produto usam o preço promocional.
          </>
        )}
        {outraPromocao && (
          <Alert severity="warning" sx={{ mt: 2 }}>
            O produto já tem uma promoção de {formatarMoeda(campanha.produtoPrecoPromocional)}, de{' '}
            {formatarData(campanha.produtoPromocaoInicio)} a {formatarData(campanha.produtoPromocaoFim)}. Ela será
            substituída por esta.
          </Alert>
        )}
        {aplicar.error && (
          <Alert severity="error" sx={{ mt: 2 }}>
            {mensagemDeErro(aplicar.error)}
          </Alert>
        )}
      </ConfirmacaoDialog>
    </Paper>
  )
}

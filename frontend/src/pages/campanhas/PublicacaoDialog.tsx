import { Controller, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import dayjs, { type Dayjs } from 'dayjs'
import { useMutation } from '@tanstack/react-query'
import { DateTimePicker } from '@mui/x-date-pickers/DateTimePicker'
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, Typography } from '@mui/material'
import { publicarCampanha } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import type { CampanhaDetalhe } from '../../types/campanha'
import { formatarDataHora } from '../../utils/formato'

/**
 * As mesmas regras do back: data obrigatória, nunca no futuro e nunca antes da aprovação (comparando no minuto,
 * que é o que o campo deixa escolher). É uma função porque o limite depende da data de aprovação.
 */
function esquemaPublicacao(aprovadaEm: Dayjs) {
  return z
    .object({ publicadaEm: z.custom<Dayjs | null>() })
    .superRefine((d, ctx) => {
      if (!d.publicadaEm || !d.publicadaEm.isValid()) {
        ctx.addIssue({ code: 'custom', path: ['publicadaEm'], message: 'Informe a data e a hora da publicação.' })
      } else if (d.publicadaEm.isAfter(dayjs())) {
        ctx.addIssue({ code: 'custom', path: ['publicadaEm'], message: 'A publicação não pode ser no futuro.' })
      } else if (d.publicadaEm.isBefore(aprovadaEm, 'minute')) {
        ctx.addIssue({
          code: 'custom',
          path: ['publicadaEm'],
          message: `A publicação não pode ser antes da aprovação (${aprovadaEm.format('DD/MM/YYYY HH:mm')}).`,
        })
      }
    })
}
type DadosPublicacao = z.infer<ReturnType<typeof esquemaPublicacao>>

interface Props {
  campanha: CampanhaDetalhe
  aoFechar: () => void
  aoAtualizar: (nova: CampanhaDetalhe) => void
}

/**
 * RF59: o Administrador publicou a imagem e a legenda na rede social (manualmente) e registra quando. Pode ser uma
 * data passada, se ele esqueceu de registrar na hora. Quem usa o componente só o monta enquanto ele está aberto:
 * assim o campo começa sempre com "agora".
 */
export function PublicacaoDialog({ campanha, aoFechar, aoAtualizar }: Props) {
  const aprovadaEm = dayjs(campanha.aprovadaEm)

  // useForm guarda os valores e os erros do formulário; o zodResolver roda o esquema acima ao enviar
  const { control, handleSubmit } = useForm<DadosPublicacao>({
    resolver: zodResolver(esquemaPublicacao(aprovadaEm)),
    defaultValues: { publicadaEm: dayjs().second(0).millisecond(0) },
  })

  const publicar = useMutation({
    mutationFn: (d: DadosPublicacao) => publicarCampanha(campanha.id, d.publicadaEm!.format('YYYY-MM-DDTHH:mm:00')),
    onSuccess: (nova) => {
      aoAtualizar(nova)
      aoFechar()
    },
  })

  return (
    <Dialog open onClose={aoFechar} maxWidth="sm" fullWidth>
      {/* handleSubmit só chama o publicar.mutate se o esquema aprovar os valores */}
      <form onSubmit={handleSubmit((d) => publicar.mutate(d))} noValidate>
        <DialogTitle>Registrar publicação</DialogTitle>
        <DialogContent>
          <Typography variant="body2" sx={{ mb: 2 }}>
            Informe quando a campanha foi publicada no {campanha.redeSocial === 'INSTAGRAM' ? 'Instagram' : 'Facebook'}.
            O sistema vai comparar as vendas do produto na loja nos dias antes e depois desse momento.
          </Typography>
          {/* Controller liga um campo "controlado" do MUI (que não é um <input> comum) ao React Hook Form */}
          <Controller
            name="publicadaEm"
            control={control}
            render={({ field, fieldState }) => (
              <DateTimePicker
                label="Publicada em"
                value={field.value}
                onChange={field.onChange}
                ampm={false}
                disableFuture
                minDateTime={aprovadaEm}
                slotProps={{
                  textField: {
                    fullWidth: true,
                    error: !!fieldState.error,
                    helperText: fieldState.error?.message ?? `Aprovada em ${formatarDataHora(campanha.aprovadaEm)}.`,
                  },
                }}
              />
            )}
          />
          {publicar.error && (
            <Alert severity="error" sx={{ mt: 2 }}>
              {mensagemDeErro(publicar.error)}
            </Alert>
          )}
        </DialogContent>
        <DialogActions>
          <Button onClick={aoFechar}>Voltar</Button>
          <Button type="submit" variant="contained" disabled={publicar.isPending}>
            Registrar
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

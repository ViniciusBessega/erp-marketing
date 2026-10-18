import { Alert, LinearProgress, Typography } from '@mui/material'
import { useCronometro } from '../../hooks/useCronometro'

interface Props {
  ativo: boolean
  texto: string
  /** Quando o pedido foi feito (data do servidor): o cronômetro conta a partir daí, mesmo se a tela foi reaberta */
  desde?: string
  /** Explicação abaixo da barra; sem ela, vale a da IA interna */
  dica?: string
}

const DICA_IA_INTERNA =
  'A IA roda no processador do servidor e pode levar alguns minutos. Pode sair desta tela e continuar usando o ' +
  'sistema: o ícone da IA na barra de cima mostra o andamento e avisa quando terminar.'

/** Aviso com barra animada e cronômetro enquanto um pedido à IA está na fila ou rodando. */
export function AguardandoIa({ ativo, texto, desde, dica = DICA_IA_INTERNA }: Props) {
  const segundos = useCronometro(ativo, desde)
  if (!ativo) return null
  return (
    <Alert severity="info" icon={false} sx={{ '& .MuiAlert-message': { width: '100%' } }}>
      {texto}… {segundos} s
      <LinearProgress sx={{ mt: 1 }} />
      <Typography variant="caption" color="text.secondary">
        {dica}
      </Typography>
    </Alert>
  )
}

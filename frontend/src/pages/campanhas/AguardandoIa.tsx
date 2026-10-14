import { Alert, LinearProgress } from '@mui/material'
import { useCronometro } from '../../hooks/useCronometro'

/** Aviso com barra animada e cronômetro enquanto a IA interna trabalha (pode levar até um minuto em CPU). */
export function AguardandoIa({ ativo, texto }: { ativo: boolean; texto: string }) {
  const segundos = useCronometro(ativo)
  if (!ativo) return null
  return (
    <Alert severity="info" icon={false} sx={{ '& .MuiAlert-message': { width: '100%' } }}>
      {texto}… {segundos} s
      <LinearProgress sx={{ mt: 1 }} />
    </Alert>
  )
}

import { Typography } from '@mui/material'
import { formatarPercentual } from '../utils/formato'

interface Props {
  /** Variação em % (já de 0 a 100); nula quando não há base para comparar */
  valor: number | null
  /** O que escrever quando não há base (padrão: "sem base de comparação") */
  textoSemBase?: string
}

/** Variação em verde (subiu) ou vermelho (caiu), com o sinal na frente. */
export function Variacao({ valor, textoSemBase = 'sem base de comparação' }: Props) {
  if (valor === null) {
    return (
      <Typography variant="body2" color="text.secondary" component="span" sx={{ fontStyle: 'italic' }}>
        {textoSemBase}
      </Typography>
    )
  }
  const cor = valor > 0 ? 'success.main' : valor < 0 ? 'error.main' : 'text.primary'
  return (
    <Typography variant="body2" component="span" sx={{ color: cor, fontWeight: 600 }}>
      {valor > 0 ? '+' : ''}
      {formatarPercentual(valor)}
    </Typography>
  )
}

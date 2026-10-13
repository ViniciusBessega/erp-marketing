import type { ReactNode } from 'react'
import { Paper, Typography } from '@mui/material'

interface Props {
  titulo: string
  valor: ReactNode
  detalhe?: ReactNode
}

/** Cartão com um número em destaque, ex.: "Receita: R$ 12.345,00". */
export function CartaoIndicador({ titulo, valor, detalhe }: Props) {
  return (
    <Paper variant="outlined" sx={{ p: 2, height: '100%' }}>
      <Typography variant="overline" color="text.secondary">
        {titulo}
      </Typography>
      <Typography variant="h5" sx={{ fontWeight: 600 }}>
        {valor}
      </Typography>
      {detalhe && (
        <Typography variant="body2" color="text.secondary">
          {detalhe}
        </Typography>
      )}
    </Paper>
  )
}

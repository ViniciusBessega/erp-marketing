import { Chip, type ChipProps } from '@mui/material'
import { ROTULO_STATUS_CAMPANHA, type StatusCampanha } from '../../types/campanha'

const CORES: Record<StatusCampanha, ChipProps['color']> = {
  RASCUNHO: 'default',
  GERADA: 'info',
  APROVADA: 'success',
  PUBLICADA: 'primary',
  DESCARTADA: 'error',
}

/** Situação da campanha com uma cor para cada uma. */
export function ChipStatusCampanha({ status }: { status: StatusCampanha }) {
  return <Chip size="small" color={CORES[status]} label={ROTULO_STATUS_CAMPANHA[status]} />
}

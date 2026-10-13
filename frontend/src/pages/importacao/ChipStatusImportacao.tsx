import { Chip } from '@mui/material'
import { ROTULO_STATUS_IMPORTACAO, type StatusImportacao } from '../../types/importacao'

const CORES = { VALIDADA: 'warning', CONFIRMADA: 'success', DESCARTADA: 'default' } as const

export function ChipStatusImportacao({ status }: { status: StatusImportacao }) {
  return <Chip size="small" color={CORES[status]} label={ROTULO_STATUS_IMPORTACAO[status]} />
}

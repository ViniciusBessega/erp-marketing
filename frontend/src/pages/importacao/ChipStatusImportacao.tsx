import { Chip } from '@mui/material'
import { ROTULO_STATUS_IMPORTACAO, type StatusImportacao } from '../../types/importacao'

const CORES = { VALIDADA: 'warning', CONFIRMADA: 'success', DESCARTADA: 'default' } as const

/** desfeitaEm preenchida = foi confirmada e depois desfeita: aparece "Desfeita" em vez de "Descartada". */
export function ChipStatusImportacao({ status, desfeitaEm }: { status: StatusImportacao; desfeitaEm?: string | null }) {
  return <Chip size="small" color={CORES[status]} label={desfeitaEm ? 'Desfeita' : ROTULO_STATUS_IMPORTACAO[status]} />
}

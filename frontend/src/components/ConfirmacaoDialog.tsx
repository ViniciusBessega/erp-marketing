import type { ReactNode } from 'react'
import { Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material'

interface Props {
  aberto: boolean
  titulo: string
  /** "children" é o conteúdo escrito entre <ConfirmacaoDialog> e </ConfirmacaoDialog> */
  children: ReactNode
  rotuloConfirmar: string
  processando?: boolean
  aoConfirmar: () => void
  aoFechar: () => void
}

/** Pergunta "tem certeza?" antes de uma ação importante ou irreversível. */
export function ConfirmacaoDialog({ aberto, titulo, children, rotuloConfirmar, processando, aoConfirmar, aoFechar }: Props) {
  return (
    <Dialog open={aberto} onClose={aoFechar} maxWidth="sm" fullWidth>
      <DialogTitle>{titulo}</DialogTitle>
      <DialogContent>{children}</DialogContent>
      <DialogActions>
        <Button onClick={aoFechar}>Voltar</Button>
        <Button color="error" variant="contained" onClick={aoConfirmar} disabled={processando}>
          {rotuloConfirmar}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

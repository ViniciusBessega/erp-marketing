import { Alert, Snackbar } from '@mui/material'

export interface TextoMensagem {
  tipo: 'success' | 'error'
  texto: string
}

interface Props {
  mensagem: TextoMensagem | null
  aoFechar: () => void
}

/** Aviso flutuante no rodapé (sucesso em verde, erro em vermelho). Some sozinho após alguns segundos. */
export function Mensagem({ mensagem, aoFechar }: Props) {
  return (
    <Snackbar
      open={mensagem !== null}
      autoHideDuration={mensagem?.tipo === 'error' ? 8000 : 4000}
      onClose={aoFechar}
      anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}
    >
      <Alert severity={mensagem?.tipo ?? 'success'} onClose={aoFechar} variant="filled">
        {mensagem?.texto}
      </Alert>
    </Snackbar>
  )
}

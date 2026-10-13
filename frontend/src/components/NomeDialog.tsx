import { useState } from 'react'
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, TextField } from '@mui/material'

interface Props {
  aberto: boolean
  titulo: string
  rotulo: string
  valorInicial?: string
  salvando: boolean
  aoFechar: () => void
  aoConfirmar: (nome: string) => void
}

/** Diálogo simples com um único campo de texto (criar ou renomear categoria). */
export function NomeDialog(props: Props) {
  // "key" faz o React recriar o conteúdo a cada abertura, zerando o estado interno do campo
  return (
    <Dialog open={props.aberto} onClose={props.aoFechar} fullWidth maxWidth="xs">
      {props.aberto && <Conteudo key={props.titulo + props.valorInicial} {...props} />}
    </Dialog>
  )
}

function Conteudo({ titulo, rotulo, valorInicial = '', salvando, aoFechar, aoConfirmar }: Props) {
  const [nome, setNome] = useState(valorInicial)
  const vazio = nome.trim() === ''
  return (
    <form
      onSubmit={(e) => {
        e.preventDefault()
        if (!vazio) aoConfirmar(nome.trim())
      }}
    >
      <DialogTitle>{titulo}</DialogTitle>
      <DialogContent>
        <TextField
          autoFocus
          fullWidth
          label={rotulo}
          value={nome}
          onChange={(e) => setNome(e.target.value)}
          slotProps={{ htmlInput: { maxLength: 100 } }}
          sx={{ mt: 1 }}
        />
      </DialogContent>
      <DialogActions>
        <Button onClick={aoFechar}>Cancelar</Button>
        <Button type="submit" variant="contained" disabled={vazio || salvando}>
          Salvar
        </Button>
      </DialogActions>
    </form>
  )
}

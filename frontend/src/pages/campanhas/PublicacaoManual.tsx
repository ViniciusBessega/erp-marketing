import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { Alert, Button, Snackbar, Stack } from '@mui/material'
import ContentCopyIcon from '@mui/icons-material/ContentCopy'
import DownloadIcon from '@mui/icons-material/Download'
import { baixarImagemCampanha } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'

interface Props {
  campanhaId: number
  legenda: string
  temImagem: boolean
}

/** RF56: com a campanha aprovada, baixar a imagem e copiar a legenda para publicar na rede social. */
export function PublicacaoManual({ campanhaId, legenda, temImagem }: Props) {
  const [copiada, setCopiada] = useState(false)
  const [erroCopia, setErroCopia] = useState(false)

  const baixar = useMutation({ mutationFn: () => baixarImagemCampanha(campanhaId) })

  async function copiar() {
    // navigator.clipboard é a área de transferência do navegador; writeText devolve uma Promise
    try {
      await navigator.clipboard.writeText(legenda)
      setCopiada(true)
    } catch {
      setErroCopia(true)
    }
  }

  return (
    <Stack spacing={2}>
      <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
        {temImagem && (
          <Button variant="contained" startIcon={<DownloadIcon />} onClick={() => baixar.mutate()} disabled={baixar.isPending}>
            Baixar imagem
          </Button>
        )}
        <Button variant="outlined" startIcon={<ContentCopyIcon />} onClick={copiar}>
          Copiar legenda
        </Button>
      </Stack>
      {baixar.error && <Alert severity="error">{mensagemDeErro(baixar.error)}</Alert>}
      {erroCopia && (
        <Alert severity="warning">
          O navegador não deixou copiar automaticamente. Selecione o texto da legenda e copie com Ctrl+C.
        </Alert>
      )}
      <Snackbar open={copiada} autoHideDuration={3000} onClose={() => setCopiada(false)} message="Legenda copiada!" />
    </Stack>
  )
}

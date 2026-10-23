import { useState, type ChangeEvent } from 'react'
import { Box, Button, FormControlLabel, Stack, Switch, Typography } from '@mui/material'
import DeleteIcon from '@mui/icons-material/Delete'
import UploadIcon from '@mui/icons-material/Upload'

const TAMANHO_MAXIMO = 5 * 1024 * 1024 // 5 MB (RNF08)

interface Props {
  titulo: string
  descricao: string
  /** URL local do logo (blob:...), ou null sem logo */
  url: string | null
  enviando: boolean
  aoEnviar: (arquivo: File) => void
  aoRemover: () => void
  /** Arquivo grande demais: a página mostra a mensagem */
  aoRecusar: (mensagem: string) => void
}

/**
 * Quadro de um logo (principal ou alternativo): prévia, enviar e remover. Quem salva é a página, pelas funções
 * recebidas em props: este componente só desenha e avisa.
 */
export function CampoLogo({ titulo, descricao, url, enviando, aoEnviar, aoRemover, aoRecusar }: Props) {
  // Fundo escuro na prévia: ajuda a conferir um logo branco, que some no fundo claro
  const [fundoEscuro, setFundoEscuro] = useState(false)

  function escolherArquivo(evento: ChangeEvent<HTMLInputElement>) {
    const arquivo = evento.target.files?.[0]
    evento.target.value = '' // permite escolher o mesmo arquivo de novo
    if (!arquivo) return
    if (arquivo.size > TAMANHO_MAXIMO) {
      aoRecusar('A imagem deve ter no máximo 5 MB.')
      return
    }
    aoEnviar(arquivo) // o formato real (JPEG, PNG, WebP) é conferido pelo back-end
  }

  return (
    <Box>
      <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
        {titulo}
      </Typography>
      <Stack direction="row" spacing={3} sx={{ alignItems: 'center', my: 1 }}>
        <Box
          sx={{
            width: 160,
            height: 160,
            flexShrink: 0,
            border: '1px dashed',
            borderColor: 'divider',
            display: 'grid',
            placeItems: 'center',
            bgcolor: fundoEscuro ? 'grey.900' : 'grey.50',
          }}
        >
          {url ? (
            <img src={url} alt={titulo} style={{ maxWidth: '100%', maxHeight: '100%' }} />
          ) : (
            <Typography color={fundoEscuro ? 'grey.400' : 'text.secondary'}>Sem logo</Typography>
          )}
        </Box>
        <Stack spacing={1}>
          {/* Button com component="label": clicar no botão abre o seletor de arquivo escondido */}
          <Button variant="outlined" component="label" startIcon={<UploadIcon />} disabled={enviando}>
            {url ? 'Trocar' : 'Enviar'}
            <input hidden type="file" accept="image/png,image/jpeg,image/webp" onChange={escolherArquivo} />
          </Button>
          {url && (
            <Button color="error" startIcon={<DeleteIcon />} onClick={aoRemover}>
              Remover
            </Button>
          )}
          <FormControlLabel
            control={<Switch size="small" checked={fundoEscuro} onChange={(e) => setFundoEscuro(e.target.checked)} />}
            label="Ver em fundo escuro"
          />
          <Typography variant="caption" color="text.secondary">
            {descricao}
          </Typography>
        </Stack>
      </Stack>
    </Box>
  )
}

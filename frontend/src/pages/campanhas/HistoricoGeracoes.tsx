import { useState } from 'react'
import {
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Paper,
  Stack,
  Typography,
} from '@mui/material'
import { versaoLogo, type GeracaoResumo } from '../../types/campanha'
import { formatarDataHora } from '../../utils/formato'
import { ImagemGeracao } from './ImagemGeracao'

interface Props {
  campanhaId: number
  geracoes: GeracaoResumo[]
  stories: boolean
  /** Só numa campanha gerada dá para trocar de versão */
  podeTrocar: boolean
  trocando: boolean
  aoUsar: (geracaoId: number) => void
}

/** Todas as versões geradas (RF54), lado a lado, com "usar esta versão" e o texto que foi enviado à IA. */
export function HistoricoGeracoes({ campanhaId, geracoes, stories, podeTrocar, trocando, aoUsar }: Props) {
  // A versão cujo prompt está aberto na janela; null = janela fechada
  const [vendo, setVendo] = useState<GeracaoResumo | null>(null)

  return (
    <>
      <Stack direction="row" spacing={2} sx={{ overflowX: 'auto', pb: 1 }}>
        {/* geracoes vem da mais nova para a mais antiga: a versão nº 1 é a última da lista */}
        {geracoes.map((g, indice) => (
          <Paper key={g.id} variant="outlined" sx={{ p: 1, width: 180, flexShrink: 0 }}>
            <Typography variant="caption" color="text.secondary" component="div">
              Versão {geracoes.length - indice} · {formatarDataHora(g.criadaEm)}
            </Typography>
            <Box sx={{ my: 1 }}>
              {g.imagemMime ? (
                <ImagemGeracao
                  campanhaId={campanhaId}
                  geracaoId={g.id}
                  larguraMaxima={160}
                  stories={stories}
                  versao={versaoLogo(g)}
                />
              ) : (
                <Typography variant="body2" color="text.secondary">
                  Só legenda
                </Typography>
              )}
            </Box>
            <Stack spacing={0.5}>
              {g.selecionada ? (
                <Chip size="small" color="primary" label="Em uso" />
              ) : (
                podeTrocar && (
                  <Button size="small" variant="outlined" disabled={trocando} onClick={() => aoUsar(g.id)}>
                    Usar esta versão
                  </Button>
                )
              )}
              <Button size="small" onClick={() => setVendo(g)}>
                Ver o que foi enviado
              </Button>
            </Stack>
          </Paper>
        ))}
      </Stack>

      <Dialog open={vendo !== null} onClose={() => setVendo(null)} maxWidth="md" fullWidth>
        <DialogTitle>O que foi enviado à IA externa</DialogTitle>
        <DialogContent>
          <Typography variant="body2" color="text.secondary" gutterBottom>
            Além deste texto, foi enviada a foto principal do produto (quando existe). Nenhum dado de cliente sai do
            sistema.
          </Typography>
          <Typography variant="body2" component="pre" sx={{ whiteSpace: 'pre-wrap', fontFamily: 'inherit' }}>
            {vendo?.promptEnviado}
          </Typography>
          <Typography variant="subtitle2" sx={{ mt: 2 }}>
            Legenda devolvida pela IA (original)
          </Typography>
          <Typography variant="body2" sx={{ whiteSpace: 'pre-line' }}>
            {vendo?.legendaGerada}
          </Typography>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setVendo(null)}>Fechar</Button>
        </DialogActions>
      </Dialog>
    </>
  )
}

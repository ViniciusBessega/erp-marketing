import { useQuery } from '@tanstack/react-query'
import {
  Accordion,
  AccordionDetails,
  AccordionSummary,
  Alert,
  Box,
  Button,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Typography,
} from '@mui/material'
import ExpandMoreIcon from '@mui/icons-material/ExpandMore'
import PrintIcon from '@mui/icons-material/Print'
import { mensagemDeErro } from '../../api/erros'
import { buscarContexto } from '../../api/slm'
import { ROTULO_FINALIDADE } from '../../types/slm'
import { formatarDataHora, formatarNumero } from '../../utils/formato'

interface Props {
  /** Id do envio a mostrar; null = diálogo fechado */
  envioId: number | null
  aoFechar: () => void
}

/** Texto com recuo e rolagem, para JSON e prompts. */
function Bloco({ conteudo }: { conteudo: string }) {
  return (
    <Box
      component="pre"
      sx={{ m: 0, p: 1.5, bgcolor: 'grey.100', borderRadius: 1, maxHeight: 400, overflow: 'auto', fontSize: 12, whiteSpace: 'pre-wrap' }}
    >
      {conteudo}
    </Box>
  )
}

/** Mostra exatamente o que foi enviado à IA interna e o que ela respondeu (rastreabilidade). */
export function EnvioDialog({ envioId, aoFechar }: Props) {
  // enabled: só busca quando há um envio escolhido
  const { data, isLoading, error } = useQuery({
    queryKey: ['slm', 'contexto', envioId],
    queryFn: () => buscarContexto(envioId!),
    enabled: envioId !== null,
  })
  const r = data?.resumo

  return (
    <Dialog open={envioId !== null} onClose={aoFechar} maxWidth="md" fullWidth>
      <DialogTitle>O que foi enviado à IA interna</DialogTitle>
      <DialogContent dividers>
        {isLoading && <CircularProgress />}
        {error && <Alert severity="error">{mensagemDeErro(error)}</Alert>}
        {data && r && (
          <>
            <Typography variant="body2" sx={{ mb: 2 }}>
              {ROTULO_FINALIDADE[r.finalidade]} · tentativa {r.tentativa} · {formatarDataHora(r.geradoEm)} · modelo{' '}
              <strong>{r.modeloSlm}</strong> · temperatura {formatarNumero(r.temperatura)} · num_ctx{' '}
              {formatarNumero(r.numCtx)} · {r.duracaoMs != null ? `${formatarNumero(r.duracaoMs / 1000)} s` : 'sem resposta'}{' '}
              · {r.tokensEntrada != null ? `${formatarNumero(r.tokensEntrada)} tokens de entrada` : ''}
            </Typography>
            {r.alertaContexto && (
              <Alert severity="warning" sx={{ mb: 2 }}>
                Os tokens de entrada passaram de 90% do num_ctx: o Ollama pode ter cortado o início do contexto.
              </Alert>
            )}
            {r.erro && (
              <Alert severity={r.aceito ? 'info' : 'error'} sx={{ mb: 2 }}>
                {r.erro}
              </Alert>
            )}
            {/* Accordion: seções que abrem e fecham ao clicar */}
            <Accordion defaultExpanded>
              <AccordionSummary expandIcon={<ExpandMoreIcon />}>Pedido (texto enviado)</AccordionSummary>
              <AccordionDetails>
                <Bloco conteudo={data.pedido} />
              </AccordionDetails>
            </Accordion>
            <Accordion>
              <AccordionSummary expandIcon={<ExpandMoreIcon />}>Dados enviados (agregados, sem dados pessoais)</AccordionSummary>
              <AccordionDetails>
                <Bloco conteudo={JSON.stringify(data.dadosEnviados, null, 2)} />
              </AccordionDetails>
            </Accordion>
            <Accordion>
              <AccordionSummary expandIcon={<ExpandMoreIcon />}>Resposta da IA</AccordionSummary>
              <AccordionDetails>
                <Bloco conteudo={data.resposta ?? '(sem resposta)'} />
              </AccordionDetails>
            </Accordion>
            <Accordion>
              <AccordionSummary expandIcon={<ExpandMoreIcon />}>Instruções do sistema</AccordionSummary>
              <AccordionDetails>
                <Bloco conteudo={data.instrucoes} />
              </AccordionDetails>
            </Accordion>
            <Accordion>
              <AccordionSummary expandIcon={<ExpandMoreIcon />}>Corpo completo enviado ao Ollama (JSON)</AccordionSummary>
              <AccordionDetails>
                <Bloco conteudo={JSON.stringify(data.conteudo, null, 2)} />
              </AccordionDetails>
            </Accordion>
          </>
        )}
      </DialogContent>
      <DialogActions>
        {/* Abre a página de impressão numa aba nova; lá o navegador imprime ou salva em PDF */}
        <Button startIcon={<PrintIcon />} disabled={!data} onClick={() => window.open(`/ia/envios/imprimir?ids=${envioId}`, '_blank')}>
          Imprimir / PDF
        </Button>
        <Button onClick={aoFechar}>Fechar</Button>
      </DialogActions>
    </Dialog>
  )
}

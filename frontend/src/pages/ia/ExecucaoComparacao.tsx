import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import {
  Accordion,
  AccordionDetails,
  AccordionSummary,
  Alert,
  Box,
  Button,
  Chip,
  Rating,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import ExpandMoreIcon from '@mui/icons-material/ExpandMore'
import { mensagemDeErro } from '../../api/erros'
import { avaliarResultado } from '../../api/slm'
import type { ResultadoModelo } from '../../types/slm'
import { formatarNumero } from '../../utils/formato'
import { CartaoBriefing } from '../campanhas/CartaoBriefing'

interface Props {
  comparacaoId: number
  resultado: ResultadoModelo
}

/** Uma nota de 1 a 5 com estrelas; clicar de novo na mesma estrela apaga a nota (fica null). */
function Nota({ rotulo, valor, aoMudar }: { rotulo: string; valor: number | null; aoMudar: (v: number | null) => void }) {
  return (
    <Box>
      <Typography variant="body2">{rotulo}</Typography>
      <Rating value={valor} onChange={(_, novo) => aoMudar(novo)} />
    </Box>
  )
}

/** Uma execução da comparação: briefing (ou resposta bruta), métricas e avaliação humana. */
export function ExecucaoComparacao({ comparacaoId, resultado: r }: Props) {
  const queryClient = useQueryClient()
  // Cópia local das notas: o usuário mexe à vontade e só grava ao clicar em "Salvar avaliação"
  const [aderencia, setAderencia] = useState(r.notaAderenciaDados)
  const [coerencia, setCoerencia] = useState(r.notaCoerenciaCanal)
  const [qualidade, setQualidade] = useState(r.notaQualidadeTexto)
  const [observacao, setObservacao] = useState(r.observacao ?? '')

  const salvar = useMutation({
    mutationFn: () =>
      avaliarResultado(comparacaoId, r.id, {
        notaAderenciaDados: aderencia,
        notaCoerenciaCanal: coerencia,
        notaQualidadeTexto: qualidade,
        observacao: observacao || null,
      }),
    // Busca a comparação de novo para atualizar as médias da tabela
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['slm', 'comparacao', comparacaoId] }),
  })

  const avaliada = r.notaAderenciaDados != null || r.notaCoerenciaCanal != null || r.notaQualidadeTexto != null

  return (
    <Accordion variant="outlined" disableGutters>
      <AccordionSummary expandIcon={<ExpandMoreIcon />}>
        <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
          <Typography sx={{ fontWeight: 600 }}>{r.modelo}</Typography>
          <Typography variant="body2" color="text.secondary">
            repetição {r.repeticao} · seed {r.seed} · {formatarNumero(Math.round(r.duracaoMs / 100) / 10)} s
            {r.cargaMs ? ` (carga ${formatarNumero(Math.round(r.cargaMs / 100) / 10)} s)` : ''}
            {r.tokensPorSegundo != null && ` · ${formatarNumero(r.tokensPorSegundo)} tokens/s`}
          </Typography>
          <Chip size="small" color={r.jsonValido ? 'success' : 'error'} label={r.jsonValido ? 'JSON válido' : 'Recusado'} />
          {r.alertaContexto && <Chip size="small" color="warning" label="Contexto > 90%" />}
          {avaliada && <Chip size="small" variant="outlined" label="Avaliada" />}
        </Stack>
      </AccordionSummary>
      <AccordionDetails>
        {r.erro && <Alert severity="error" sx={{ mb: 2 }}>{r.erro}</Alert>}
        {r.briefing ? (
          <CartaoBriefing briefing={r.briefing} />
        ) : (
          r.resposta && (
            <Box component="pre" sx={{ p: 1.5, bgcolor: 'grey.100', borderRadius: 1, fontSize: 12, whiteSpace: 'pre-wrap' }}>
              {r.resposta}
            </Box>
          )
        )}
        {r.briefing && (
          <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
            Produto escolhido: nº {r.briefing.produtoId} · rede {r.briefing.redeSocial} · formato {r.briefing.formato} ·{' '}
            {r.tokensEntrada != null && `${formatarNumero(r.tokensEntrada)} tokens de entrada`}
          </Typography>
        )}

        <Typography variant="subtitle2" sx={{ mt: 2 }}>
          Sua avaliação
        </Typography>
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={3} sx={{ my: 1 }}>
          <Nota rotulo="Aderência aos dados" valor={aderencia} aoMudar={setAderencia} />
          <Nota rotulo="Coerência com canal, rede e formato" valor={coerencia} aoMudar={setCoerencia} />
          <Nota rotulo="Qualidade do texto" valor={qualidade} aoMudar={setQualidade} />
        </Stack>
        <TextField
          label="Observação"
          multiline
          minRows={2}
          fullWidth
          value={observacao}
          onChange={(e) => setObservacao(e.target.value)}
          slotProps={{ htmlInput: { maxLength: 2000 } }}
        />
        <Stack direction="row" spacing={2} sx={{ mt: 1, alignItems: 'center' }}>
          <Button variant="contained" size="small" onClick={() => salvar.mutate()} disabled={salvar.isPending}>
            Salvar avaliação
          </Button>
          {salvar.isSuccess && <Typography variant="body2" color="success.main">Avaliação salva.</Typography>}
          {salvar.error && <Typography variant="body2" color="error">{mensagemDeErro(salvar.error)}</Typography>}
        </Stack>
      </AccordionDetails>
    </Accordion>
  )
}

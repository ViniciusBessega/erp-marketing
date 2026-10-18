import { Alert, Box, Stack, Typography } from '@mui/material'
import type { Briefing } from '../../types/slm'

/** Uma linha do briefing: título em negrito e o texto abaixo. */
function Item({ titulo, texto }: { titulo: string; texto: string | null | undefined }) {
  if (!texto) return null
  return (
    <Box>
      <Typography variant="subtitle2">{titulo}</Typography>
      {/* pre-line: respeita as quebras de linha que a IA escreveu */}
      <Typography variant="body2" sx={{ whiteSpace: 'pre-line' }}>
        {texto}
      </Typography>
    </Box>
  )
}

/** O briefing da IA interna (RF49) em linguagem simples, sem JSON. */
export function CartaoBriefing({ briefing }: { briefing: Briefing }) {
  return (
    <Stack spacing={2}>
      {briefing.avisoDados && <Alert severity="warning">{briefing.avisoDados}</Alert>}
      <Item titulo="Mensagem principal" texto={briefing.mensagemPrincipal} />
      <Item titulo="Letreiro (escrito em destaque na imagem)" texto={briefing.tituloImagem} />
      <Item titulo="Público" texto={briefing.publico} />
      <Item titulo="Objetivo" texto={briefing.objetivo} />
      <Item titulo="Tom de voz" texto={briefing.tomVoz} />
      <Item titulo="Chamada para ação" texto={briefing.chamadaParaAcao} />
      <Item titulo="Descrição da imagem (vai para a IA de imagens)" texto={briefing.promptImagem} />
      <Item titulo="Por que esta campanha (segundo os dados)" texto={briefing.justificativa} />
    </Stack>
  )
}

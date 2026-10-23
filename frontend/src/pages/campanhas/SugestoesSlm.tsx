import { Alert, Button, Card, CardActions, CardContent, Chip, Stack, Typography } from '@mui/material'
import type { Sugestao, Sugestoes } from '../../types/campanha'

interface Props {
  sugestoes: Sugestoes
  /** Função recebida de quem usa o componente: é chamada quando o usuário escolhe uma sugestão */
  aoUsar: (sugestao: Sugestao) => void
}

/** RF48: as sugestões da IA interna em cartões, cada uma com a justificativa pelos dados. */
export function SugestoesSlm({ sugestoes, aoUsar }: Props) {
  return (
    <Stack spacing={2}>
      {sugestoes.baixaConfianca && (
        <Alert severity="warning">
          Esta loja tem só {sugestoes.vendasNoPeriodo} vendas nos últimos 12 meses (o mínimo para uma análise
          confiável é {sugestoes.minimoVendasAnalise}). Use as sugestões com cautela.
        </Alert>
      )}
      {sugestoes.alertaContexto && <AlertaContexto />}
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2}>
        {sugestoes.sugestoes.map((s) => (
          <Card key={s.produtoId} variant="outlined" sx={{ flex: 1 }}>
            <CardContent>
              <Typography variant="h6">{s.produtoNome}</Typography>
              <Typography variant="body2" color="text.secondary" gutterBottom>
                {s.categoria} · saldo {s.saldo}
              </Typography>
              {s.parado && (
                <Chip
                  size="small"
                  color="warning"
                  sx={{ mb: 1 }}
                  label={s.diasSemVenda != null ? `Parado há ${s.diasSemVenda} dias` : 'Parado'}
                />
              )}
              <Typography variant="body2">
                <strong>Público:</strong> {s.publico}
              </Typography>
              <Typography variant="body2">
                <strong>Objetivo:</strong> {s.objetivo}
              </Typography>
              <Typography variant="body2" sx={{ mt: 1 }}>
                <strong>Por quê:</strong> {s.justificativa}
              </Typography>
              {/* Só aparece quando a análise de promoção foi pedida */}
              {s.promocaoRecomendada != null && (
                <Alert severity={s.promocaoRecomendada ? 'success' : 'info'} icon={false} sx={{ mt: 1 }}>
                  <strong>{s.promocaoRecomendada ? 'Promoção recomendada' : 'Promoção não recomendada'}:</strong>{' '}
                  {s.motivoPromocao}
                </Alert>
              )}
            </CardContent>
            <CardActions>
              <Button onClick={() => aoUsar(s)}>Usar esta sugestão</Button>
            </CardActions>
          </Card>
        ))}
      </Stack>
    </Stack>
  )
}

/** Os dados enviados quase encheram a janela de contexto do modelo. */
export function AlertaContexto() {
  return (
    <Alert severity="warning">
      Os dados enviados ocuparam mais de 90% da memória de contexto do modelo. A IA pode ter ignorado parte do
      início dos dados; se a resposta parecer estranha, gere de novo.
    </Alert>
  )
}

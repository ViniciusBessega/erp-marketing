import { useMutation } from '@tanstack/react-query'
import dayjs from 'dayjs'
import {
  Alert,
  AlertTitle,
  Box,
  Button,
  Divider,
  Grid,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import { BarChart } from '@mui/x-charts/BarChart'
import AutorenewIcon from '@mui/icons-material/Autorenew'
import { medirResultado } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { Variacao } from '../../components/Variacao'
import {
  ROTULO_CANAL_ALVO,
  ROTULO_CANAL_VENDA,
  type CampanhaDetalhe,
  type CanalAlvo,
  type CanalVenda,
  type ResultadoCampanha,
} from '../../types/campanha'
import { formatarDataHora, formatarMoeda, formatarNumero } from '../../utils/formato'
import { CartaoIndicador } from '../analises/CartaoIndicador'

interface Props {
  campanha: CampanhaDetalhe
  aoAtualizar: (nova: CampanhaDetalhe) => void
}

/**
 * Etapa 9 na tela da campanha publicada (RF59, RF60): quando foi publicada, quando o resultado sai e, depois do fim
 * da janela, as vendas do produto antes × depois, por canal, com os avisos de RN27.
 */
export function SecaoResultado({ campanha, aoAtualizar }: Props) {
  const medir = useMutation({ mutationFn: () => medirResultado(campanha.id), onSuccess: aoAtualizar })

  if (campanha.status !== 'PUBLICADA' || !campanha.publicadaEm || !campanha.fimJanela) return null

  // Valor derivado: calculado a cada renderização a partir das props, sem guardar em estado
  const janelaAberta = dayjs().isBefore(dayjs(campanha.fimJanela))
  const dias = dayjs(campanha.fimJanela).diff(dayjs(campanha.publicadaEm), 'day')
  const resultado = campanha.resultado

  return (
    <>
      <Divider sx={{ my: 2 }} />
      <Typography variant="h6" gutterBottom>
        Resultado da campanha
      </Typography>
      <Typography variant="body2" sx={{ mb: 2 }}>
        Publicada em {formatarDataHora(campanha.publicadaEm)}.
      </Typography>

      {!resultado && janelaAberta && (
        <Alert severity="info">
          O resultado sai em <strong>{formatarDataHora(campanha.fimJanela)}</strong>, {dias} dias depois da publicação: o
          sistema vai comparar as vendas do produto nos {dias} dias antes e nos {dias} dias depois.
        </Alert>
      )}
      {!resultado && !janelaAberta && (
        <Alert
          severity="info"
          action={
            <Button color="inherit" size="small" onClick={() => medir.mutate()} disabled={medir.isPending}>
              Medir agora
            </Button>
          }
        >
          A janela de {dias} dias terminou. A rotina diária mede o resultado sozinha, ou você pode medir agora.
        </Alert>
      )}

      {resultado && (
        <>
          <ResumoResultado resultado={resultado} canalAlvo={campanha.canalAlvo} />
          {resultado.desatualizado && (
            <Alert severity="warning" sx={{ mt: 2 }}>
              As vendas do período mudaram desde a medição (vendas importadas ou canceladas depois). Os números por
              canal já estão atualizados; meça de novo para atualizar o total.
            </Alert>
          )}
          <Box sx={{ mt: 2 }}>
            <Button
              size="small"
              startIcon={<AutorenewIcon />}
              onClick={() => medir.mutate()}
              disabled={medir.isPending}
            >
              Medir de novo
            </Button>
            <Typography variant="caption" color="text.secondary" sx={{ ml: 1 }}>
              Medido em {formatarDataHora(resultado.calculadoEm)}.
            </Typography>
          </Box>
        </>
      )}
      {medir.error && (
        <Alert severity="error" sx={{ mt: 2 }}>
          {mensagemDeErro(medir.error)}
        </Alert>
      )}
    </>
  )
}

interface ResumoProps {
  resultado: ResultadoCampanha
  canalAlvo: CanalAlvo
}

/** Os números do resultado, o gráfico e a tabela por canal e os avisos. Usado também no comparativo (RF61). */
export function ResumoResultado({ resultado: r, canalAlvo }: ResumoProps) {
  // Os canais em que a campanha mandou o cliente comprar: AMBOS = balcão e online
  const canaisDoAlvo: CanalVenda[] = canalAlvo === 'AMBOS' ? ['BALCAO', 'ONLINE'] : [canalAlvo]

  return (
    <Stack spacing={2}>
      <Typography variant="body2" color="text.secondary">
        Vendas do produto nesta loja, em todos os canais, de {formatarDataHora(r.inicioAntes)} até a publicação (
        {r.janelaDias} dias antes) e da publicação até {formatarDataHora(r.fimDepois)} ({r.janelaDias} dias depois).
        Vendas canceladas não entram.
      </Typography>

      {/* Grid do MUI: 12 colunas; size={{ xs: 12, sm: 4 }} = linha inteira no celular, um terço em telas maiores */}
      <Grid container spacing={2}>
        <Grid size={{ xs: 12, sm: 4 }}>
          <CartaoIndicador titulo="Unidades antes" valor={formatarNumero(r.qtdAntes)} />
        </Grid>
        <Grid size={{ xs: 12, sm: 4 }}>
          <CartaoIndicador titulo="Unidades depois" valor={formatarNumero(r.qtdDepois)} />
        </Grid>
        <Grid size={{ xs: 12, sm: 4 }}>
          <CartaoIndicador
            titulo="Variação em unidades"
            valor={<Variacao valor={r.variacaoQuantidade} textoSemBase="sem vendas antes" />}
          />
        </Grid>
        <Grid size={{ xs: 12, sm: 4 }}>
          <CartaoIndicador titulo="Receita antes" valor={formatarMoeda(r.receitaAntes)} />
        </Grid>
        <Grid size={{ xs: 12, sm: 4 }}>
          <CartaoIndicador titulo="Receita depois" valor={formatarMoeda(r.receitaDepois)} />
        </Grid>
        <Grid size={{ xs: 12, sm: 4 }}>
          <CartaoIndicador
            titulo="Variação na receita"
            valor={<Variacao valor={r.variacaoReceita} textoSemBase="sem vendas antes" />}
          />
        </Grid>
      </Grid>

      <Box>
        <Typography variant="subtitle1">Por canal da venda</Typography>
        <Typography variant="body2" color="text.secondary">
          Canal-alvo da campanha: <strong>{ROTULO_CANAL_ALVO[canalAlvo]}</strong>. A divisão mostra se a venda veio de
          onde a campanha chamou o cliente.
        </Typography>
        <BarChart
          height={220}
          xAxis={[{ scaleType: 'band', data: r.porCanal.map((c) => ROTULO_CANAL_VENDA[c.canal]) }]}
          series={[
            { data: r.porCanal.map((c) => c.qtdAntes), label: 'Unidades antes', valueFormatter: formatarNumero },
            { data: r.porCanal.map((c) => c.qtdDepois), label: 'Unidades depois', valueFormatter: formatarNumero },
          ]}
        />
        <Box sx={{ overflowX: 'auto' }}>
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Canal</TableCell>
                <TableCell align="right">Unidades antes</TableCell>
                <TableCell align="right">Unidades depois</TableCell>
                <TableCell align="right">Receita antes</TableCell>
                <TableCell align="right">Receita depois</TableCell>
                <TableCell align="right">Variação da receita</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {r.porCanal.map((c) => (
                <TableRow key={c.canal} selected={canaisDoAlvo.includes(c.canal)}>
                  <TableCell>
                    {ROTULO_CANAL_VENDA[c.canal]}
                    {canaisDoAlvo.includes(c.canal) && ' (canal-alvo)'}
                  </TableCell>
                  <TableCell align="right">{formatarNumero(c.qtdAntes)}</TableCell>
                  <TableCell align="right">{formatarNumero(c.qtdDepois)}</TableCell>
                  <TableCell align="right">{formatarMoeda(c.receitaAntes)}</TableCell>
                  <TableCell align="right">{formatarMoeda(c.receitaDepois)}</TableCell>
                  <TableCell align="right">
                    <Variacao valor={variacao(c.receitaAntes, c.receitaDepois)} textoSemBase="sem vendas antes" />
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        </Box>
      </Box>

      <AvisosResultado avisos={r.avisos} />
    </Stack>
  )
}

/** Mesma conta do back (MedidorResultado.variacao), para a linha de cada canal. */
function variacao(antes: number, depois: number) {
  return antes === 0 ? null : Math.round(((depois - antes) / antes) * 1000) / 10
}

/** RN27: o resultado indica associação, não causalidade; os avisos são os outros fatores que o sistema encontrou. */
export function AvisosResultado({ avisos }: { avisos: string[] }) {
  return (
    <Stack spacing={1}>
      {avisos.length > 0 && (
        <Alert severity="warning">
          <AlertTitle>Outros fatores no período</AlertTitle>
          <ul style={{ margin: 0, paddingLeft: 20 }}>
            {avisos.map((a) => (
              <li key={a}>{a}</li>
            ))}
          </ul>
        </Alert>
      )}
      <Alert severity="info">
        Este resultado mostra o que aconteceu com as vendas depois da publicação, mas não prova que foi por causa da
        campanha: clima, datas, concorrência e outros fatores também influenciam as vendas.
      </Alert>
    </Stack>
  )
}

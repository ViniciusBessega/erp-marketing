import { Link as RouterLink, useParams } from 'react-router'
import { useMutation, useQuery } from '@tanstack/react-query'
import { BarChart } from '@mui/x-charts/BarChart'
import {
  Alert,
  Box,
  Button,
  CircularProgress,
  LinearProgress,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import DownloadIcon from '@mui/icons-material/Download'
import { mensagemDeErro } from '../../api/erros'
import { baixarCsvComparacao, buscarComparacao } from '../../api/slm'
import { ROTULO_CANAL_ALVO, ROTULO_FORMATO, ROTULO_REDE } from '../../types/campanha'
import { ROTULO_STATUS_COMPARACAO } from '../../types/slm'
import { formatarDataHora, formatarNumero } from '../../utils/formato'
import { ExecucaoComparacao } from './ExecucaoComparacao'

/** Milissegundos → "12,3 s" */
function segundos(ms: number | null) {
  return ms == null ? '—' : `${formatarNumero(Math.round(ms / 100) / 10)} s`
}

/** Resultado de uma comparação de modelos: resumo por modelo, gráfico de tempo, cada execução e o CSV. */
export function ComparacaoPage() {
  const id = Number(useParams().id)

  // Polling: enquanto a comparação roda, busca de novo a cada 3 s; para quando ela termina
  const { data, isLoading, error } = useQuery({
    queryKey: ['slm', 'comparacao', id],
    queryFn: () => buscarComparacao(id),
    refetchInterval: (consulta) => (consulta.state.data?.comparacao.status === 'EM_ANDAMENTO' ? 3000 : false),
  })

  /** Baixa o CSV: cria uma URL temporária para o arquivo e "clica" num link invisível. */
  const baixar = useMutation({
    mutationFn: () => baixarCsvComparacao(id),
    onSuccess: (blob) => {
      const url = URL.createObjectURL(blob)
      const link = document.createElement('a')
      link.href = url
      link.download = `comparacao-modelos-${id}.csv`
      link.click()
      URL.revokeObjectURL(url)
    },
  })

  if (isLoading) return <CircularProgress />
  if (error || !data) return <Alert severity="error">{mensagemDeErro(error)}</Alert>

  const c = data.comparacao
  const p = c.pedido
  const rodando = c.status === 'EM_ANDAMENTO'
  const comResposta = data.resumo.filter((r) => r.duracaoMediaSemCargaMs != null)

  return (
    <Paper sx={{ p: 3 }}>
      <Button component={RouterLink} to="/ia?aba=comparacao" startIcon={<ArrowBackIcon />} sx={{ mb: 1 }}>
        Comparar modelos
      </Button>
      <Typography variant="h5" gutterBottom>
        Comparação nº {c.id} · {ROTULO_STATUS_COMPARACAO[c.status]}
      </Typography>
      <Typography color="text.secondary">
        {p.lojaNome} · {ROTULO_CANAL_ALVO[p.canalAlvo]} · {ROTULO_REDE[p.redeSocial]} · {ROTULO_FORMATO[p.formato]} ·{' '}
        {p.produtoNome ? `produto "${p.produtoNome}"` : p.categoriaNome ? `categoria "${p.categoriaNome}"` : 'a IA escolhe o produto'}
        {p.dataComemorativaNome && ` · data "${p.dataComemorativaNome}"`}
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        Temperatura {formatarNumero(c.temperatura)} · num_ctx {formatarNumero(data.numCtx)} · {c.repeticoes} repetição(ões)
        por modelo · criada por {data.criadaPorNome} em {formatarDataHora(c.criadaEm)}
        {c.concluidaEm && ` · concluída em ${formatarDataHora(c.concluidaEm)}`}
      </Typography>

      {rodando && (
        <Box sx={{ mb: 2 }}>
          <Typography variant="body2">
            Executando {c.executadas} de {c.totalExecucoes}… (cada execução pode levar mais de um minuto em CPU)
          </Typography>
          <LinearProgress variant="determinate" value={(100 * c.executadas) / c.totalExecucoes} sx={{ mt: 1, height: 8, borderRadius: 1 }} />
        </Box>
      )}
      {c.status === 'INTERROMPIDA' && (
        <Alert severity="warning" sx={{ mb: 2 }}>
          O sistema foi desligado durante a comparação; os resultados abaixo são os que chegaram a ser gravados.
        </Alert>
      )}
      {data.mensagemErro && <Alert severity="error" sx={{ mb: 2 }}>{data.mensagemErro}</Alert>}

      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
        <Typography variant="h6">Resumo por modelo</Typography>
        <Button startIcon={<DownloadIcon />} onClick={() => baixar.mutate()} disabled={baixar.isPending || c.executadas === 0}>
          Baixar CSV
        </Button>
      </Stack>
      <TableContainer>
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Modelo</TableCell>
              <TableCell align="right">JSON válido</TableCell>
              <TableCell align="right">Tempo médio</TableCell>
              <TableCell align="right">Sem a carga do modelo</TableCell>
              <TableCell align="right">Tokens/s</TableCell>
              <TableCell align="right">Tokens de entrada</TableCell>
              <TableCell align="right">Aderência aos dados</TableCell>
              <TableCell align="right">Coerência canal/rede/formato</TableCell>
              <TableCell align="right">Qualidade do texto</TableCell>
              <TableCell align="right">Média geral</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {data.resumo.map((r) => (
              <TableRow key={r.modelo}>
                <TableCell>{r.modelo}</TableCell>
                <TableCell align="right">
                  {r.jsonValidos}/{r.execucoes} ({formatarNumero(r.percentualValidos)}%)
                </TableCell>
                <TableCell align="right">{segundos(r.duracaoMediaMs)}</TableCell>
                <TableCell align="right">{segundos(r.duracaoMediaSemCargaMs)}</TableCell>
                <TableCell align="right">{formatarNumero(r.tokensPorSegundoMedio) || '—'}</TableCell>
                <TableCell align="right" sx={{ color: r.alertasContexto > 0 ? 'warning.main' : undefined }}>
                  {formatarNumero(r.tokensEntradaMedio) || '—'}
                  {r.alertasContexto > 0 && ` (${r.alertasContexto} acima de 90%)`}
                </TableCell>
                <TableCell align="right">{formatarNumero(r.mediaAderenciaDados) || '—'}</TableCell>
                <TableCell align="right">{formatarNumero(r.mediaCoerenciaCanal) || '—'}</TableCell>
                <TableCell align="right">{formatarNumero(r.mediaQualidadeTexto) || '—'}</TableCell>
                <TableCell align="right">
                  <strong>{formatarNumero(r.mediaGeral) || '—'}</strong>
                  {r.avaliadas > 0 && ` (${r.avaliadas} aval.)`}
                </TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </TableContainer>

      {comResposta.length > 0 && (
        <Box sx={{ mt: 2 }}>
          <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
            Tempo médio de resposta (segundos)
          </Typography>
          {/* Duas séries lado a lado: com e sem o tempo de carregar o modelo na memória */}
          <BarChart
            height={260}
            xAxis={[{ scaleType: 'band', data: comResposta.map((r) => r.modelo) }]}
            series={[
              { data: comResposta.map((r) => (r.duracaoMediaMs ?? 0) / 1000), label: 'Total' },
              { data: comResposta.map((r) => (r.duracaoMediaSemCargaMs ?? 0) / 1000), label: 'Sem a carga do modelo' },
            ]}
          />
        </Box>
      )}

      <Typography variant="h6" sx={{ mt: 3, mb: 1 }}>
        Execuções
      </Typography>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        Abra cada execução para ler o briefing e dar as notas (de 1 a 5, opcionais). As médias e o CSV usam as
        notas gravadas.
      </Typography>
      <Stack spacing={1}>
        {data.resultados.map((r) => (
          <ExecucaoComparacao key={r.id} comparacaoId={c.id} resultado={r} />
        ))}
      </Stack>
    </Paper>
  )
}

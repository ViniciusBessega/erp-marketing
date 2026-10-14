import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Box, Button, Chip, CircularProgress, LinearProgress, Stack, Typography } from '@mui/material'
import PlayArrowIcon from '@mui/icons-material/PlayArrow'
import { mensagemDeErro } from '../../api/erros'
import { buscarCargaInicial, buscarSituacaoSlm, iniciarCargaInicial } from '../../api/slm'
import { formatarDataHora, formatarNumero } from '../../utils/formato'

/** Lista com título; não aparece se estiver vazia. */
function Lista({ titulo, itens }: { titulo: string; itens: string[] }) {
  if (itens.length === 0) return null
  return (
    <Box>
      <Typography variant="subtitle2">{titulo}</Typography>
      <ul style={{ marginTop: 4 }}>
        {itens.map((item) => (
          <li key={item}>
            <Typography variant="body2">{item}</Typography>
          </li>
        ))}
      </ul>
    </Box>
  )
}

/** Situação do Ollama e carga inicial (RF46) com barra de progresso. */
export function AbaSituacao() {
  const queryClient = useQueryClient()
  const situacao = useQuery({ queryKey: ['slm', 'situacao'], queryFn: buscarSituacaoSlm })

  // refetchInterval: enquanto a carga roda, o TanStack Query consulta o servidor de novo a cada 2 s ("polling").
  // A função recebe a consulta e devolve o intervalo, ou false para parar quando a carga termina.
  const carga = useQuery({
    queryKey: ['slm', 'carga-inicial'],
    queryFn: buscarCargaInicial,
    refetchInterval: (consulta) => (consulta.state.data?.progresso.situacao === 'EM_ANDAMENTO' ? 2000 : false),
  })

  const iniciar = useMutation({
    mutationFn: iniciarCargaInicial,
    // Ao iniciar, busca o progresso de novo: como agora está EM_ANDAMENTO, o polling começa sozinho
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['slm', 'carga-inicial'] }),
  })

  const s = situacao.data
  const progresso = carga.data?.progresso
  const diagnostico = carga.data?.diagnostico
  const rodando = progresso?.situacao === 'EM_ANDAMENTO'

  return (
    <Stack spacing={3} sx={{ mt: 2 }}>
      <Box>
        <Typography variant="h6" gutterBottom>
          IA interna (Ollama)
        </Typography>
        {situacao.isLoading && <CircularProgress size={24} />}
        {situacao.error && <Alert severity="error">{mensagemDeErro(situacao.error)}</Alert>}
        {s && (
          <Stack spacing={1}>
            <Stack direction="row" spacing={1} sx={{ flexWrap: 'wrap' }}>
              <Chip color={s.ollamaAcessivel ? 'success' : 'error'} label={s.ollamaAcessivel ? 'Ollama no ar' : 'Ollama fora do ar'} />
              <Chip
                color={s.modeloInstalado ? 'success' : 'warning'}
                label={`Modelo configurado: ${s.modeloConfigurado}${s.modeloInstalado ? '' : ' (não instalado)'}`}
              />
            </Stack>
            {s.mensagem && <Alert severity="warning">{s.mensagem}</Alert>}
            <Typography variant="body2" color="text.secondary">
              Endereço: {s.url} · modelos instalados: {s.modelosInstalados.join(', ') || 'nenhum'} · janela de contexto
              (num_ctx): {formatarNumero(s.numCtx)} tokens · temperatura {formatarNumero(s.temperatura)} · tempo limite{' '}
              {s.timeoutSegundos} s. O modelo é trocado em Configurações.
            </Typography>
          </Stack>
        )}
      </Box>

      <Box>
        <Typography variant="h6" gutterBottom>
          Carga inicial
        </Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
          Na primeira vez, a IA recebe o histórico de vendas de todas as lojas (até 24 meses) e devolve um diagnóstico
          do negócio. Roda sozinha só quando o sistema é ligado pela primeira vez com vendas cadastradas; depois, fica
          guardada e você repete aqui quando quiser. Sugestões e briefings já usam os dados do dia: refazer a carga só
          atualiza o diagnóstico abaixo. Pode demorar alguns minutos.
        </Typography>
        {carga.data?.atualizacaoRecomendada && !rodando && (
          <Alert severity="warning" sx={{ mb: 2 }}>
            A última carga tem mais de {carga.data.diasParaAtualizar} dias. Quando o computador estiver livre, faça a
            carga de novo para atualizar o diagnóstico.
          </Alert>
        )}
        {rodando && progresso && (
          <Box sx={{ mb: 2 }}>
            <Typography variant="body2">
              {progresso.etapa} ({progresso.percentual}%)
            </Typography>
            <LinearProgress variant="determinate" value={progresso.percentual} sx={{ mt: 1, height: 8, borderRadius: 1 }} />
          </Box>
        )}
        {progresso?.situacao === 'ERRO' && (
          <Alert severity="error" sx={{ mb: 2 }}>
            A carga inicial não terminou: {progresso.erro}
          </Alert>
        )}
        {iniciar.error && <Alert severity="error" sx={{ mb: 2 }}>{mensagemDeErro(iniciar.error)}</Alert>}
        <Button
          variant="contained"
          startIcon={<PlayArrowIcon />}
          onClick={() => iniciar.mutate()}
          disabled={rodando || iniciar.isPending}
        >
          {carga.data?.ultimaCarga ? 'Fazer a carga de novo' : 'Fazer a carga inicial'}
        </Button>
      </Box>

      {carga.data?.ultimaCarga && diagnostico && (
        <Box>
          <Typography variant="h6" gutterBottom>
            O que a IA entendeu do negócio
          </Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
            Carga de {formatarDataHora(carga.data.ultimaCarga.geradoEm)} com o modelo {carga.data.ultimaCarga.modeloSlm}.
          </Typography>
          <Stack spacing={1}>
            <Typography variant="body1">{diagnostico.resumo}</Typography>
            {diagnostico.sazonalidade && (
              <Typography variant="body2">
                <strong>Sazonalidade:</strong> {diagnostico.sazonalidade}
              </Typography>
            )}
            <Lista titulo="Pontos fortes" itens={diagnostico.pontosFortes ?? []} />
            <Lista titulo="Oportunidades" itens={diagnostico.oportunidades ?? []} />
            <Lista titulo="Pontos de atenção" itens={diagnostico.alertas ?? []} />
          </Stack>
        </Box>
      )}
    </Stack>
  )
}

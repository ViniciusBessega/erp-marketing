import { useState } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  Alert,
  Button,
  CircularProgress,
  Divider,
  MenuItem,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import AutorenewIcon from '@mui/icons-material/Autorenew'
import DeleteIcon from '@mui/icons-material/Delete'
import VisibilityIcon from '@mui/icons-material/Visibility'
import { buscarCampanha, descartarCampanha, regenerarBriefing } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import {
  ROTULO_CANAL_ALVO,
  ROTULO_FORMATO,
  ROTULO_ORIGEM,
  ROTULO_REDE,
  type FormatoCampanha,
  type RedeSocialCampanha,
} from '../../types/campanha'
import { formatarDataHora, formatarNumero } from '../../utils/formato'
import { EnvioDialog } from '../ia/EnvioDialog'
import { AguardandoIa } from './AguardandoIa'
import { CartaoBriefing } from './CartaoBriefing'
import { ChipStatusCampanha } from './ChipStatusCampanha'
import { AlertaContexto } from './SugestoesSlm'

/** Detalhe da campanha: briefing da IA, o que foi enviado a ela, gerar de novo e descartar. */
export function CampanhaPage() {
  // useParams lê o ":id" da rota /campanhas/:id
  const id = Number(useParams().id)
  const queryClient = useQueryClient()
  const [envioAberto, setEnvioAberto] = useState<number | null>(null)
  const [confirmandoDescarte, setConfirmandoDescarte] = useState(false)
  // Rede e formato para a nova geração; null = manter os atuais
  const [novaRede, setNovaRede] = useState<RedeSocialCampanha | null>(null)
  const [novoFormato, setNovoFormato] = useState<FormatoCampanha | null>(null)

  const { data: campanha, isLoading, error } = useQuery({ queryKey: ['campanha', id], queryFn: () => buscarCampanha(id) })

  /** Depois de alterar: guarda a resposta no cache (a tela já mostra) e marca a listagem como desatualizada. */
  function atualizado(nova: typeof campanha) {
    queryClient.setQueryData(['campanha', id], nova)
    queryClient.invalidateQueries({ queryKey: ['campanhas'] })
  }

  const regenerar = useMutation({
    mutationFn: () => regenerarBriefing(id, novaRede ?? undefined, novoFormato ?? undefined),
    onSuccess: (nova) => {
      atualizado(nova)
      setNovaRede(null)
      setNovoFormato(null)
    },
  })
  const descartar = useMutation({
    mutationFn: () => descartarCampanha(id),
    onSuccess: (nova) => {
      atualizado(nova)
      setConfirmandoDescarte(false)
    },
  })

  if (isLoading) return <CircularProgress />
  if (error || !campanha) return <Alert severity="error">{mensagemDeErro(error)}</Alert>

  const rascunho = campanha.status === 'RASCUNHO'
  const envio = campanha.envio

  return (
    <Paper sx={{ p: 3 }}>
      <Button component={RouterLink} to="/campanhas" startIcon={<ArrowBackIcon />} sx={{ mb: 1 }}>
        Campanhas
      </Button>
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1 }}>
        <Typography variant="h5">
          Campanha nº {campanha.id}: {campanha.produtoNome}
        </Typography>
        <ChipStatusCampanha status={campanha.status} />
      </Stack>
      <Typography color="text.secondary">
        {campanha.lojaNome} · {ROTULO_CANAL_ALVO[campanha.canalAlvo]} · {ROTULO_REDE[campanha.redeSocial]} ·{' '}
        {ROTULO_FORMATO[campanha.formato]}
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        Origem: {campanha.dataComemorativaNome ? `data comemorativa "${campanha.dataComemorativaNome}"` : ROTULO_ORIGEM[campanha.origem]}
        {campanha.categoriaNome && ` · pedida pela categoria "${campanha.categoriaNome}"`} · criada por{' '}
        {campanha.criadaPorNome} em {formatarDataHora(campanha.criadaEm)}
      </Typography>

      {envio?.alertaContexto && <AlertaContexto />}

      <Divider sx={{ my: 2 }} />
      <Typography variant="h6" gutterBottom>
        Briefing da IA
      </Typography>
      {campanha.briefing ? <CartaoBriefing briefing={campanha.briefing} /> : <Alert severity="info">Sem briefing.</Alert>}

      {envio && (
        <Typography variant="body2" color="text.secondary" sx={{ mt: 2 }}>
          Gerado pelo modelo {envio.modeloSlm} em {envio.duracaoMs != null ? formatarNumero(envio.duracaoMs / 1000) : '?'} s
          {envio.tentativa > 1 && ' (na segunda tentativa)'}.{' '}
          <Button size="small" startIcon={<VisibilityIcon />} onClick={() => setEnvioAberto(envio.id)}>
            Ver o que foi enviado à IA
          </Button>
        </Typography>
      )}

      {rascunho && (
        <>
          <Divider sx={{ my: 2 }} />
          <Typography variant="subtitle1" gutterBottom>
            Não gostou? Gere de novo (com os dados de vendas atualizados) ou descarte.
          </Typography>
          <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ alignItems: 'center' }}>
            <TextField
              select
              size="small"
              label="Rede social"
              sx={{ minWidth: 160 }}
              value={novaRede ?? campanha.redeSocial}
              onChange={(e) => setNovaRede(e.target.value as RedeSocialCampanha)}
              disabled={regenerar.isPending}
            >
              {Object.entries(ROTULO_REDE).map(([valor, rotulo]) => (
                <MenuItem key={valor} value={valor}>
                  {rotulo}
                </MenuItem>
              ))}
            </TextField>
            <TextField
              select
              size="small"
              label="Formato"
              sx={{ minWidth: 200 }}
              value={novoFormato ?? campanha.formato}
              onChange={(e) => setNovoFormato(e.target.value as FormatoCampanha)}
              disabled={regenerar.isPending}
            >
              {Object.entries(ROTULO_FORMATO).map(([valor, rotulo]) => (
                <MenuItem key={valor} value={valor}>
                  {rotulo}
                </MenuItem>
              ))}
            </TextField>
            <Button variant="outlined" startIcon={<AutorenewIcon />} onClick={() => regenerar.mutate()} disabled={regenerar.isPending}>
              Gerar o briefing de novo
            </Button>
            <Button color="error" startIcon={<DeleteIcon />} onClick={() => setConfirmandoDescarte(true)} disabled={regenerar.isPending}>
              Descartar
            </Button>
          </Stack>
          <Stack spacing={2} sx={{ mt: 2 }}>
            <AguardandoIa ativo={regenerar.isPending} texto="A IA está escrevendo um novo briefing" />
            {regenerar.error && <Alert severity="error">{mensagemDeErro(regenerar.error)}</Alert>}
          </Stack>
          <Alert severity="info" sx={{ mt: 2 }}>
            A geração da imagem e da legenda pela IA externa, a revisão e a aprovação chegam na próxima etapa.
          </Alert>
        </>
      )}

      <EnvioDialog envioId={envioAberto} aoFechar={() => setEnvioAberto(null)} />
      <ConfirmacaoDialog
        aberto={confirmandoDescarte}
        titulo="Descartar campanha"
        rotuloConfirmar="Descartar"
        processando={descartar.isPending}
        aoConfirmar={() => descartar.mutate()}
        aoFechar={() => setConfirmandoDescarte(false)}
      >
        A campanha fica no histórico como descartada e não poderá mais ser usada.
        {descartar.error && <Alert severity="error" sx={{ mt: 2 }}>{mensagemDeErro(descartar.error)}</Alert>}
      </ConfirmacaoDialog>
    </Paper>
  )
}

import { useState } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  Alert,
  Button,
  Checkbox,
  Chip,
  CircularProgress,
  Divider,
  FormControlLabel,
  MenuItem,
  Paper,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import AutorenewIcon from '@mui/icons-material/Autorenew'
import DeleteIcon from '@mui/icons-material/Delete'
import EditIcon from '@mui/icons-material/Edit'
import VisibilityIcon from '@mui/icons-material/Visibility'
import { buscarCampanha, descartarCampanha, editarBriefing, regenerarBriefing } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import {
  ROTULO_CANAL_ALVO,
  ROTULO_FORMATO,
  ROTULO_ORIGEM,
  ROTULO_REDE,
  tarefaAtiva,
  type EdicaoBriefing,
  type FormatoCampanha,
  type RedeSocialCampanha,
} from '../../types/campanha'
import { useTarefasIa } from '../../hooks/useTarefasIa'
import { formatarDataHora, formatarNumero } from '../../utils/formato'
import { EnvioDialog } from '../ia/EnvioDialog'
import { AguardandoIa } from './AguardandoIa'
import { CartaoBriefing } from './CartaoBriefing'
import { EdicaoBriefingDialog } from './EdicaoBriefingDialog'
import { PropostaPromocao } from './PropostaPromocao'
import { ChipStatusCampanha } from './ChipStatusCampanha'
import { SecaoConteudo } from './SecaoConteudo'
import { SecaoResultado } from './SecaoResultado'
import { AlertaContexto } from './SugestoesSlm'

/**
 * Detalhe da campanha: briefing da IA interna, o que foi enviado a ela, gerar de novo e descartar; depois, a imagem
 * e a legenda da IA externa, a revisão e a aprovação (SecaoConteudo); por fim, a publicação e o resultado
 * (SecaoResultado).
 */
export function CampanhaPage() {
  // useParams lê o ":id" da rota /campanhas/:id
  const id = Number(useParams().id)
  const queryClient = useQueryClient()
  const [envioAberto, setEnvioAberto] = useState<number | null>(null)
  const [confirmandoDescarte, setConfirmandoDescarte] = useState(false)
  const [editando, setEditando] = useState(false)
  // O que o usuário quer diferente no próximo "gerar de novo" (vai para a IA junto com o pedido)
  const [instrucoes, setInstrucoes] = useState('')
  // Pedir proposta de promoção no novo briefing; null = como o briefing atual (com proposta, pede de novo)
  const [comPromocao, setComPromocao] = useState<boolean | null>(null)
  // Rede e formato para a nova geração; null = manter os atuais
  const [novaRede, setNovaRede] = useState<RedeSocialCampanha | null>(null)
  const [novoFormato, setNovoFormato] = useState<FormatoCampanha | null>(null)

  const { data: campanha, isLoading, error } = useQuery({ queryKey: ['campanha', id], queryFn: () => buscarCampanha(id) })

  /** Depois de alterar: guarda a resposta no cache (a tela já mostra) e marca a listagem como desatualizada. */
  function atualizado(nova: typeof campanha) {
    queryClient.setQueryData(['campanha', id], nova)
    queryClient.invalidateQueries({ queryKey: ['campanhas'] })
    queryClient.invalidateQueries({ queryKey: ['resultados-campanhas'] })
  }

  // O novo briefing roda em segundo plano: a tela acompanha pela lista de pedidos à IA (a mesma do ícone no
  // topo). Quando ele termina, o ícone manda buscar a campanha de novo e o briefing novo aparece sozinho.
  const { data: tarefas = [] } = useTarefasIa()
  const ultimoPedido = tarefas.find((t) => t.tipo === 'NOVO_BRIEFING' && t.campanhaId === id)
  const gerandoDeNovo = ultimoPedido !== undefined && tarefaAtiva(ultimoPedido)

  const regenerar = useMutation({
    mutationFn: () =>
      regenerarBriefing(
        id,
        novaRede ?? undefined,
        novoFormato ?? undefined,
        instrucoes.trim() || undefined,
        comPromocao ?? !!campanha?.briefing?.promocao,
      ),
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['tarefas-ia'] })
      setNovaRede(null)
      setNovoFormato(null)
      setInstrucoes('')
      setComPromocao(null)
    },
  })
  const ocupado = regenerar.isPending || gerandoDeNovo
  const editar = useMutation({
    mutationFn: (edicao: EdicaoBriefing) => editarBriefing(id, edicao),
    onSuccess: (nova) => {
      atualizado(nova)
      setEditando(false)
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

  // Rascunho ou gerada: o briefing ainda pode ser editado ou gerado de novo, e a campanha descartada
  const editavel = campanha.status === 'RASCUNHO' || campanha.status === 'GERADA'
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
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1 }}>
        <Typography variant="h6">Briefing da IA</Typography>
        {campanha.briefingEditado && <Chip size="small" color="info" label="Editado por você" />}
        {editavel && campanha.briefing && (
          <Button
            size="small"
            startIcon={<EditIcon />}
            disabled={ocupado}
            onClick={() => {
              editar.reset() // limpa o erro de uma tentativa anterior
              setEditando(true)
            }}
          >
            Editar textos
          </Button>
        )}
      </Stack>
      {campanha.briefing ? <CartaoBriefing briefing={campanha.briefing} /> : <Alert severity="info">Sem briefing.</Alert>}
      {campanha.briefing?.promocao && (
        <PropostaPromocao
          // key: quando a proposta muda, o React recria o componente e o formulário volta aos valores novos
          key={JSON.stringify(campanha.briefing.promocao)}
          campanha={campanha}
          proposta={campanha.briefing.promocao}
          editavel={editavel}
          aoAtualizar={atualizado}
        />
      )}

      {envio && (
        <Typography variant="body2" color="text.secondary" sx={{ mt: 2 }}>
          Gerado pelo modelo {envio.modeloSlm} em {envio.duracaoMs != null ? formatarNumero(envio.duracaoMs / 1000) : '?'} s
          {envio.tentativa > 1 && ' (na segunda tentativa)'}.{' '}
          <Button size="small" startIcon={<VisibilityIcon />} onClick={() => setEnvioAberto(envio.id)}>
            Ver o que foi enviado à IA
          </Button>
        </Typography>
      )}

      {editavel && (
        <>
          <Divider sx={{ my: 2 }} />
          <Typography variant="subtitle1" gutterBottom>
            Não gostou do briefing? Gere de novo (com os dados de vendas atualizados) ou descarte a campanha.
            {campanha.briefingEditado && ' Gerar de novo substitui os textos que você editou.'}
          </Typography>
          <TextField
            label="O que você quer diferente nesta nova versão? (opcional)"
            placeholder="Ex.: fale com mães, use um tom mais sério, cite que entregamos pela Shopee"
            value={instrucoes}
            onChange={(e) => setInstrucoes(e.target.value)}
            disabled={ocupado}
            multiline
            minRows={2}
            fullWidth
            // slotProps.htmlInput passa atributos direto ao <textarea>: aqui, o limite de caracteres
            slotProps={{ htmlInput: { maxLength: 500 } }}
            helperText={`A IA segue suas orientações sem quebrar as regras da marca e da campanha. ${instrucoes.length}/500`}
            sx={{ mb: 1 }}
          />
          <FormControlLabel
            sx={{ mb: 2, display: 'flex' }}
            control={
              <Checkbox
                checked={comPromocao ?? !!campanha.briefing?.promocao}
                onChange={(e) => setComPromocao(e.target.checked)}
                disabled={ocupado}
              />
            }
            label="Incluir uma proposta de promoção para impulsionar as vendas"
          />
          <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ alignItems: 'center' }}>
            <TextField
              select
              size="small"
              label="Rede social"
              sx={{ minWidth: 160 }}
              value={novaRede ?? campanha.redeSocial}
              onChange={(e) => setNovaRede(e.target.value as RedeSocialCampanha)}
              disabled={ocupado}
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
              disabled={ocupado}
            >
              {Object.entries(ROTULO_FORMATO).map(([valor, rotulo]) => (
                <MenuItem key={valor} value={valor}>
                  {rotulo}
                </MenuItem>
              ))}
            </TextField>
            <Button variant="outlined" startIcon={<AutorenewIcon />} onClick={() => regenerar.mutate()} disabled={ocupado}>
              Gerar o briefing de novo
            </Button>
            <Button color="error" startIcon={<DeleteIcon />} onClick={() => setConfirmandoDescarte(true)} disabled={ocupado}>
              Descartar
            </Button>
          </Stack>
          <Stack spacing={2} sx={{ mt: 2 }}>
            {ultimoPedido && (
              <AguardandoIa
                ativo={gerandoDeNovo}
                texto={ultimoPedido.situacao === 'NA_FILA' ? 'Novo briefing na fila, esperando a vez' : 'A IA está escrevendo um novo briefing'}
                desde={ultimoPedido.criadaEm}
              />
            )}
            {ultimoPedido?.situacao === 'ERRO' && (
              <Alert severity="error">O último pedido de novo briefing não deu certo: {ultimoPedido.erro}</Alert>
            )}
            {regenerar.error && <Alert severity="error">{mensagemDeErro(regenerar.error)}</Alert>}
          </Stack>
        </>
      )}

      <SecaoConteudo campanha={campanha} aoAtualizar={atualizado} />
      <SecaoResultado campanha={campanha} aoAtualizar={atualizado} />

      {campanha.briefing && (
        <EdicaoBriefingDialog
          aberto={editando}
          briefing={campanha.briefing}
          salvando={editar.isPending}
          erro={editar.error ? mensagemDeErro(editar.error) : null}
          aoFechar={() => setEditando(false)}
          aoSalvar={(edicao) => editar.mutate(edicao)}
        />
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

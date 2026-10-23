import { useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Alert, Box, Button, Divider, Link, Stack, TextField, Typography } from '@mui/material'
import AutoAwesomeIcon from '@mui/icons-material/AutoAwesome'
import AutorenewIcon from '@mui/icons-material/Autorenew'
import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import ListAltIcon from '@mui/icons-material/ListAlt'
import PublishIcon from '@mui/icons-material/Publish'
import TuneIcon from '@mui/icons-material/Tune'
import { aprovarCampanha, gerarConteudo, salvarLegenda, selecionarGeracao } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import { useTarefasIa } from '../../hooks/useTarefasIa'
import { tarefaAtiva, versaoLogo, type CampanhaDetalhe } from '../../types/campanha'
import { formatarDataHora } from '../../utils/formato'
import { AguardandoIa } from './AguardandoIa'
import { AjusteLogoDialog } from './AjusteLogoDialog'
import { ChamadasApiDialog } from './ChamadasApiDialog'
import { HistoricoGeracoes } from './HistoricoGeracoes'
import { ImagemGeracao } from './ImagemGeracao'
import { PublicacaoDialog } from './PublicacaoDialog'
import { PublicacaoManual } from './PublicacaoManual'

const LIMITE_LEGENDA = 2200

interface Props {
  campanha: CampanhaDetalhe
  /** Avisa a página que a campanha mudou (a resposta do servidor já traz a campanha atualizada) */
  aoAtualizar: (nova: CampanhaDetalhe) => void
}

/**
 * Etapa 8 na tela da campanha: gerar imagem e legenda na IA externa, revisar, editar a legenda, gerar de novo,
 * voltar a uma versão anterior, aprovar e, depois de aprovada, baixar e copiar (RF52–RF58).
 */
export function SecaoConteudo({ campanha, aoAtualizar }: Props) {
  const id = campanha.id
  const queryClient = useQueryClient()
  const [confirmandoAprovacao, setConfirmandoAprovacao] = useState(false)
  const [chamadasAbertas, setChamadasAbertas] = useState(false)
  const [ajustandoLogo, setAjustandoLogo] = useState(false)
  const [publicando, setPublicando] = useState(false)

  // A geração roda em segundo plano, como o briefing: a tela acompanha pela lista de pedidos à IA
  const { data: tarefas = [] } = useTarefasIa()
  const ultimoPedido = tarefas.find((t) => t.tipo === 'GERACAO' && t.campanhaId === id)
  const gerando = ultimoPedido !== undefined && tarefaAtiva(ultimoPedido)

  const gerar = useMutation({
    mutationFn: () => gerarConteudo(id),
    // A tarefa nova entra na lista: o hook useTarefasIa volta a consultar o servidor a cada 3 s
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['tarefas-ia'] }),
  })
  const selecionar = useMutation({ mutationFn: (geracaoId: number) => selecionarGeracao(id, geracaoId), onSuccess: aoAtualizar })
  const aprovar = useMutation({
    mutationFn: () => aprovarCampanha(id),
    onSuccess: (nova) => {
      aoAtualizar(nova)
      setConfirmandoAprovacao(false)
    },
  })

  const selecionada = campanha.geracoes.find((g) => g.selecionada) ?? null
  const stories = campanha.formato === 'STORIES'
  const podeGerar = campanha.status === 'RASCUNHO' || campanha.status === 'GERADA'
  const gerada = campanha.status === 'GERADA'
  const aprovada = campanha.status === 'APROVADA' || campanha.status === 'PUBLICADA'
  const bloqueiaAprovacao = campanha.termosNaLegenda.length > 0 || campanha.promocaoForaDoPeriodo

  if (!podeGerar && !aprovada && campanha.geracoes.length === 0) return null

  return (
    <>
      <Divider sx={{ my: 2 }} />
      <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1 }}>
        <Typography variant="h6">Imagem e legenda (IA externa)</Typography>
        <Button size="small" startIcon={<ListAltIcon />} onClick={() => setChamadasAbertas(true)}>
          Ver chamadas à IA externa
        </Button>
      </Stack>

      {/* Avisos antes de gerar */}
      {podeGerar && !campanha.produtoTemImagem && (
        <Alert severity="info" sx={{ mb: 2 }}>
          O produto não tem foto principal: a IA vai escrever só a legenda. Para ter imagem, cadastre uma foto em{' '}
          <Link component={RouterLink} to={`/produtos/${campanha.produtoId}`}>
            Produtos
          </Link>{' '}
          e gere de novo.
        </Alert>
      )}
      {podeGerar && campanha.produtoTemImagem && !campanha.empresaTemLogo && (
        <Alert severity="info" sx={{ mb: 2 }}>
          A empresa não tem logo cadastrado: a imagem sairá sem logo. Cadastre em{' '}
          <Link component={RouterLink} to="/identidade-visual">
            Identidade visual
          </Link>
          .
        </Alert>
      )}

      {/* Versão atual */}
      {selecionada && (
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={3} sx={{ mb: 2 }}>
          {selecionada.imagemMime && (
            <Box sx={{ flexShrink: 0 }}>
              <ImagemGeracao
                campanhaId={id}
                geracaoId={selecionada.id}
                larguraMaxima={stories ? 280 : 420}
                stories={stories}
                versao={versaoLogo(selecionada)}
              />
              <Typography variant="caption" color="text.secondary" component="div" sx={{ maxWidth: 420 }}>
                O logo e, quando o produto está em promoção, a etiqueta de oferta são aplicados pelo sistema, não pela IA.
              </Typography>
              {/* Ajustar o logo: só antes de aprovar e se a versão guardou a imagem sem o logo */}
              {gerada && selecionada.logoAjustavel && (
                <Button size="small" startIcon={<TuneIcon />} onClick={() => setAjustandoLogo(true)} sx={{ mt: 1 }}>
                  Ajustar o logo (canto, tamanho, cor)
                </Button>
              )}
              {gerada && !selecionada.logoAjustavel && (
                <Typography variant="caption" color="text.secondary" component="div" sx={{ maxWidth: 420 }}>
                  Esta versão foi gerada antes do ajuste de logo existir: gere a imagem de novo para poder ajustar.
                </Typography>
              )}
            </Box>
          )}
          <Box sx={{ flexGrow: 1 }}>
            {gerada ? (
              // key: quando a legenda muda no servidor (nova versão, outra versão escolhida), o editor
              // é recriado e começa com o texto novo, em vez de manter o que estava digitado
              <EditorLegenda key={`${selecionada.id}-${campanha.legenda}`} campanha={campanha} aoAtualizar={aoAtualizar} />
            ) : (
              <>
                <Typography variant="subtitle2">Legenda{aprovada && ' aprovada'}</Typography>
                <Typography variant="body2" sx={{ whiteSpace: 'pre-line' }}>
                  {campanha.legenda}
                </Typography>
              </>
            )}
          </Box>
        </Stack>
      )}

      {/* Alertas das regras da legenda (RN21, RN12) */}
      {gerada && campanha.termosNaLegenda.length > 0 && (
        <Alert severity="error" sx={{ mb: 2 }}>
          A legenda usa termos proibidos pela marca: <strong>{campanha.termosNaLegenda.join(', ')}</strong>. Edite a legenda
          para poder aprovar.
        </Alert>
      )}
      {gerada && campanha.promocaoForaDoPeriodo && (
        <Alert severity="error" sx={{ mb: 2 }}>
          A legenda fala em promoção, desconto ou cupom, mas o produto não está em promoção hoje (ou a promoção está
          agendada e a legenda não diz a data de início). Edite a legenda para poder aprovar.
        </Alert>
      )}

      {/* Ações */}
      {podeGerar && (
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ mb: 2 }}>
          <Button
            variant={selecionada ? 'outlined' : 'contained'}
            startIcon={selecionada ? <AutorenewIcon /> : <AutoAwesomeIcon />}
            onClick={() => gerar.mutate()}
            disabled={gerar.isPending || gerando}
          >
            {selecionada ? 'Gerar imagem e legenda de novo' : 'Gerar imagem e legenda'}
          </Button>
          {gerada && (
            <Button
              variant="contained"
              color="success"
              startIcon={<CheckCircleIcon />}
              onClick={() => {
                aprovar.reset()
                setConfirmandoAprovacao(true)
              }}
              disabled={bloqueiaAprovacao || gerando}
            >
              Aprovar campanha
            </Button>
          )}
        </Stack>
      )}
      {gerada && campanha.legendaEditada && (
        <Typography variant="caption" color="text.secondary" component="div" sx={{ mb: 2 }}>
          Gerar de novo ou escolher outra versão substitui a legenda que você editou.
        </Typography>
      )}

      <Stack spacing={2} sx={{ mb: 2 }}>
        {ultimoPedido && (
          <AguardandoIa
            ativo={gerando}
            texto={ultimoPedido.situacao === 'NA_FILA' ? 'Pedido na fila da IA externa' : 'A IA externa está criando a imagem e a legenda'}
            desde={ultimoPedido.criadaEm}
            dica="A IA externa costuma levar de 10 a 60 segundos; se falhar por instabilidade, o sistema tenta de novo sozinho. Pode sair desta tela: o ícone da IA na barra de cima avisa quando terminar."
          />
        )}
        {ultimoPedido?.situacao === 'ERRO' && !gerando && (
          <Alert severity="error">A última geração não deu certo: {ultimoPedido.erro}</Alert>
        )}
        {gerar.error && <Alert severity="error">{mensagemDeErro(gerar.error)}</Alert>}
        {selecionar.error && <Alert severity="error">{mensagemDeErro(selecionar.error)}</Alert>}
      </Stack>

      {/* Depois de aprovada (RF56) */}
      {aprovada && campanha.legenda && (
        <>
          <Alert severity="success" sx={{ mb: 2 }}>
            Aprovada por {campanha.aprovadaPorNome} em {formatarDataHora(campanha.aprovadaEm)}.
            {campanha.status === 'APROVADA' &&
              ' Baixe a imagem, copie a legenda, publique manualmente na rede social e depois registre aqui a publicação.'}
          </Alert>
          <PublicacaoManual campanhaId={id} legenda={campanha.legenda} temImagem={selecionada?.imagemMime != null} />
          {/* RF59: o botão só aparece enquanto a campanha está aprovada e ainda não publicada */}
          {campanha.status === 'APROVADA' && (
            <Button variant="contained" startIcon={<PublishIcon />} onClick={() => setPublicando(true)} sx={{ mt: 2 }}>
              Registrar publicação
            </Button>
          )}
        </>
      )}
      {/* Montado só enquanto aberto: ao abrir de novo, o campo volta a "agora" */}
      {publicando && (
        <PublicacaoDialog campanha={campanha} aoFechar={() => setPublicando(false)} aoAtualizar={aoAtualizar} />
      )}

      {/* Todas as versões */}
      {campanha.geracoes.length > 1 && (
        <Box sx={{ mt: 3 }}>
          <Typography variant="subtitle1" gutterBottom>
            Versões geradas
          </Typography>
          <HistoricoGeracoes
            campanhaId={id}
            geracoes={campanha.geracoes}
            stories={stories}
            podeTrocar={gerada && !gerando}
            trocando={selecionar.isPending}
            aoUsar={(geracaoId) => selecionar.mutate(geracaoId)}
          />
        </Box>
      )}

      <ConfirmacaoDialog
        aberto={confirmandoAprovacao}
        titulo="Aprovar campanha"
        rotuloConfirmar="Aprovar"
        corConfirmar="primary"
        processando={aprovar.isPending}
        aoConfirmar={() => aprovar.mutate()}
        aoFechar={() => setConfirmandoAprovacao(false)}
      >
        Depois de aprovada, a imagem e a legenda ficam fixas e liberadas para download. Não dá para gerar de novo.
        {aprovar.error && <Alert severity="error" sx={{ mt: 2 }}>{mensagemDeErro(aprovar.error)}</Alert>}
      </ConfirmacaoDialog>
      <ChamadasApiDialog campanhaId={id} aberto={chamadasAbertas} aoFechar={() => setChamadasAbertas(false)} />
      {/* Só existe enquanto aberto: ao reabrir, o formulário começa de novo com o ajuste atual da versão */}
      {selecionada && ajustandoLogo && (
        <AjusteLogoDialog
          campanhaId={id}
          geracao={selecionada}
          stories={stories}
          aberto
          aoFechar={() => setAjustandoLogo(false)}
          aoAtualizar={aoAtualizar}
        />
      )}
    </>
  )
}

/** Caixa de texto da legenda com "Salvar" (RF54). Só aparece numa campanha gerada. */
function EditorLegenda({ campanha, aoAtualizar }: Props) {
  // Estado local: o que o usuário está digitando. Começa com a legenda que vale no servidor.
  const [texto, setTexto] = useState(campanha.legenda ?? '')
  const salvar = useMutation({ mutationFn: () => salvarLegenda(campanha.id, texto.trim()), onSuccess: aoAtualizar })
  const alterado = texto.trim() !== (campanha.legenda ?? '')

  return (
    <Stack spacing={1}>
      <TextField
        label={campanha.legendaEditada ? 'Legenda (editada por você)' : 'Legenda (como a IA escreveu)'}
        value={texto}
        onChange={(e) => setTexto(e.target.value)}
        multiline
        minRows={6}
        fullWidth
        slotProps={{ htmlInput: { maxLength: LIMITE_LEGENDA } }}
        helperText={`${texto.length}/${LIMITE_LEGENDA}${alterado ? ' · alterações não salvas: salve antes de aprovar' : ''}`}
      />
      <Box>
        <Button variant="outlined" onClick={() => salvar.mutate()} disabled={!alterado || !texto.trim() || salvar.isPending}>
          Salvar legenda
        </Button>
      </Box>
      {salvar.error && <Alert severity="error">{mensagemDeErro(salvar.error)}</Alert>}
    </Stack>
  )
}

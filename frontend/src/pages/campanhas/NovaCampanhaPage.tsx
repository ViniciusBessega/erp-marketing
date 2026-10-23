import { useEffect, useState } from 'react'
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Controller, useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { Alert, Button, Checkbox, Divider, FormControlLabel, Paper, Stack, Typography } from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import AutoAwesomeIcon from '@mui/icons-material/AutoAwesome'
import LightbulbIcon from '@mui/icons-material/Lightbulb'
import { buscarTarefaIa, criarCampanha, pedirSugestoes } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { tarefaAtiva, type Sugestao, type TarefaIa } from '../../types/campanha'
import type { ProdutoResumo } from '../../types/catalogo'
import { AguardandoIa } from './AguardandoIa'
import { CamposPedido } from './CamposPedido'
import { esquemaPedido, paraEntrada, PEDIDO_INICIAL, type DadosPedido } from './pedidoCampanha'
import { SugestoesSlm } from './SugestoesSlm'

/**
 * RF48–RF50: o usuário escolhe loja, canal, rede e formato e, se quiser, produto ou categoria.
 * "Pedir sugestões" mostra ideias justificadas pelos dados; "Gerar briefing" cria a campanha em rascunho.
 * Vindo do calendário, a URL traz ?dataComemorativaId=...&nome=... (campanha para a data comemorativa).
 *
 * Os dois pedidos rodam em segundo plano no servidor: a tela recebe a tarefa na hora e guarda o número dela na
 * URL (?tarefa=...). Assim o usuário pode sair e voltar depois (pelo ícone da IA na barra de cima) e ver o
 * resultado. Se ficar na tela, as sugestões aparecem aqui e, no briefing, a tela abre a campanha criada.
 */
export function NovaCampanhaPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  // useSearchParams lê e altera os parâmetros depois do "?" na URL
  const [parametros, setParametros] = useSearchParams()
  const dataComemorativaId = Number(parametros.get('dataComemorativaId')) || undefined
  const nomeData = parametros.get('nome')
  const tarefaId = Number(parametros.get('tarefa')) || undefined

  // Produto da sugestão escolhida: se ele continuar escolhido no envio, a origem é "sugestão da IA"
  const [produtoSugerido, setProdutoSugerido] = useState<number | null>(null)

  const { control, handleSubmit, setValue, getValues, trigger } = useForm<DadosPedido>({
    resolver: zodResolver(esquemaPedido),
    defaultValues: PEDIDO_INICIAL,
  })

  // A tarefa da URL. "enabled" só deixa consultar se há tarefa; enquanto ela roda, consulta a cada 3 s.
  const { data: tarefa, error: erroTarefa } = useQuery({
    queryKey: ['tarefa-ia', tarefaId],
    queryFn: () => buscarTarefaIa(tarefaId!),
    enabled: tarefaId !== undefined,
    refetchInterval: (consulta) => (consulta.state.data && tarefaAtiva(consulta.state.data) ? 3000 : false),
  })

  /** Pedido aceito pelo servidor: guarda a tarefa na URL e avisa o ícone da barra de cima que há pedido novo. */
  function pedidoEnviado(nova: TarefaIa) {
    // Mantém os outros parâmetros (data comemorativa) e troca só o da tarefa; "replace" não cria item no histórico
    const novos = new URLSearchParams(parametros)
    novos.set('tarefa', String(nova.id))
    setParametros(novos, { replace: true })
    queryClient.invalidateQueries({ queryKey: ['tarefas-ia'] })
  }

  // useMutation: para chamadas que alteram algo; agora elas só põem o pedido na fila, então respondem rápido
  const sugerir = useMutation({
    mutationFn: () => {
      const d = getValues()
      return pedirSugestoes(
        d.lojaId,
        d.canalAlvo,
        d.escolha === 'CATEGORIA' ? d.categoriaId : undefined,
        d.comPromocao ?? false,
      )
    },
    onSuccess: pedidoEnviado,
  })

  const gerar = useMutation({
    mutationFn: (d: DadosPedido) => {
      const origem = dataComemorativaId
        ? 'DATA_COMEMORATIVA'
        : d.escolha === 'PRODUTO' && d.produto?.id === produtoSugerido
          ? 'SUGESTAO_SLM'
          : 'MANUAL'
      return criarCampanha(paraEntrada(d, dataComemorativaId, origem))
    },
    onSuccess: pedidoEnviado,
  })

  // Briefing pronto enquanto o usuário ainda está nesta tela: abre a campanha criada
  useEffect(() => {
    if (tarefa?.tipo === 'BRIEFING' && tarefa.situacao === 'CONCLUIDA' && tarefa.campanhaId != null) {
      navigate(`/campanhas/${tarefa.campanhaId}`, { replace: true })
    }
  }, [tarefa, navigate])

  async function pedirSugestoesDaIa() {
    // Só a loja e o canal são necessários para sugerir
    if (await trigger(['lojaId', 'canalAlvo'])) sugerir.mutate()
  }

  /** "Usar esta sugestão": volta a loja e o canal do pedido de sugestões e escolhe o produto sugerido. */
  function usarSugestao(s: Sugestao) {
    const pedido = tarefa?.pedidoSugestoes
    if (pedido) {
      setValue('lojaId', pedido.lojaId, { shouldValidate: true })
      setValue('canalAlvo', pedido.canalAlvo, { shouldValidate: true })
    }
    setValue('escolha', 'PRODUTO')
    // O seletor de produto só precisa de id, nome e saldo para mostrar a opção escolhida
    setValue('produto', { id: s.produtoId, nome: s.produtoNome, saldo: s.saldo } as ProdutoResumo, {
      shouldValidate: true,
    })
    setProdutoSugerido(s.produtoId)
    // Se a análise de promoção foi pedida, a caixa já vem marcada quando a IA recomendou (dá para desmarcar)
    if (s.promocaoRecomendada != null) setValue('comPromocao', s.promocaoRecomendada)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const enviando = sugerir.isPending || gerar.isPending
  const textoEspera =
    tarefa?.tipo === 'SUGESTOES'
      ? 'A IA está analisando as vendas e pensando em sugestões'
      : 'A IA está escrevendo o briefing'

  return (
    <Paper sx={{ p: 3 }}>
      <Button component={RouterLink} to="/campanhas" startIcon={<ArrowBackIcon />} sx={{ mb: 1 }}>
        Campanhas
      </Button>
      <Typography variant="h5" gutterBottom>
        Nova campanha
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        A IA interna analisa as vendas da loja (sem dados pessoais de clientes) e escreve o briefing da campanha:
        público, objetivo, mensagem, chamada para ação e a descrição da imagem.
      </Typography>
      {dataComemorativaId && (
        <Alert severity="info" sx={{ mb: 2 }}>
          Campanha para a data comemorativa <strong>{nomeData ?? `nº ${dataComemorativaId}`}</strong>. A IA usa as
          vendas da mesma data no ano passado.
        </Alert>
      )}

      <form onSubmit={handleSubmit((d) => gerar.mutate(d))}>
        <CamposPedido control={control} setValue={setValue} desabilitado={enviando} />
        {/* Controller liga um componente do MUI ao React Hook Form: field.value é o valor no formulário e
            field.onChange avisa o formulário quando o usuário clica */}
        <Controller
          control={control}
          name="comPromocao"
          render={({ field }) => (
            <FormControlLabel
              sx={{ mt: 2, display: 'flex' }}
              control={
                <Checkbox
                  checked={field.value ?? false}
                  onChange={(e) => field.onChange(e.target.checked)}
                  disabled={enviando}
                />
              }
              label="Quero uma proposta de promoção para impulsionar as vendas"
            />
          )}
        />
        <Typography variant="body2" color="text.secondary" sx={{ ml: 4 }}>
          A IA diz se vale fazer promoção, por quê, como fazer, o desconto e as datas. Você revisa e decide se aplica
          no produto. A resposta demora um pouco mais.
        </Typography>
        <Stack direction="row" spacing={2} sx={{ mt: 3 }}>
          <Button variant="outlined" startIcon={<LightbulbIcon />} onClick={pedirSugestoesDaIa} disabled={enviando}>
            Pedir sugestões à IA
          </Button>
          <Button type="submit" variant="contained" startIcon={<AutoAwesomeIcon />} disabled={enviando}>
            Gerar briefing
          </Button>
        </Stack>
      </form>

      <Stack spacing={2} sx={{ mt: 2 }}>
        {sugerir.error && <Alert severity="error">{mensagemDeErro(sugerir.error)}</Alert>}
        {gerar.error && <Alert severity="error">{mensagemDeErro(gerar.error)}</Alert>}
        {erroTarefa && <Alert severity="warning">{mensagemDeErro(erroTarefa)}</Alert>}
        {tarefa && (
          <AguardandoIa
            ativo={tarefaAtiva(tarefa)}
            texto={tarefa.situacao === 'NA_FILA' ? `${tarefa.descricao}: na fila, esperando a vez` : textoEspera}
            desde={tarefa.criadaEm}
          />
        )}
        {tarefa?.situacao === 'ERRO' && (
          <Alert severity="error">
            {tarefa.descricao}: não deu certo. {tarefa.erro}
          </Alert>
        )}
      </Stack>

      {tarefa?.tipo === 'SUGESTOES' && tarefa.sugestoes && (
        <>
          <Divider sx={{ my: 3 }} />
          <Typography variant="h6" gutterBottom>
            {tarefa.descricao}
          </Typography>
          <SugestoesSlm sugestoes={tarefa.sugestoes} aoUsar={usarSugestao} />
        </>
      )}
    </Paper>
  )
}

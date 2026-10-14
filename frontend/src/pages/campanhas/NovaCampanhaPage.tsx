import { useState } from 'react'
import { Link as RouterLink, useNavigate, useSearchParams } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { Alert, Button, Divider, Paper, Stack, Typography } from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import AutoAwesomeIcon from '@mui/icons-material/AutoAwesome'
import LightbulbIcon from '@mui/icons-material/Lightbulb'
import { criarCampanha, pedirSugestoes } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import type { Sugestao } from '../../types/campanha'
import type { ProdutoResumo } from '../../types/catalogo'
import { AguardandoIa } from './AguardandoIa'
import { CamposPedido } from './CamposPedido'
import { esquemaPedido, paraEntrada, PEDIDO_INICIAL, type DadosPedido } from './pedidoCampanha'
import { SugestoesSlm } from './SugestoesSlm'

/**
 * RF48–RF50: o usuário escolhe loja, canal, rede e formato e, se quiser, produto ou categoria.
 * "Pedir sugestões" mostra ideias justificadas pelos dados; "Gerar briefing" cria a campanha em rascunho.
 * Vindo do calendário, a URL traz ?dataComemorativaId=...&nome=... (campanha para a data comemorativa).
 */
export function NovaCampanhaPage() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  // useSearchParams lê os parâmetros depois do "?" na URL
  const [parametros] = useSearchParams()
  const dataComemorativaId = Number(parametros.get('dataComemorativaId')) || undefined
  const nomeData = parametros.get('nome')

  // Produto da sugestão escolhida: se ele continuar escolhido no envio, a origem é "sugestão da IA"
  const [produtoSugerido, setProdutoSugerido] = useState<number | null>(null)

  const { control, handleSubmit, setValue, getValues, trigger } = useForm<DadosPedido>({
    resolver: zodResolver(esquemaPedido),
    defaultValues: PEDIDO_INICIAL,
  })

  // useMutation: para chamadas que alteram algo ou demoram; isPending fica true enquanto espera a resposta
  const sugerir = useMutation({
    mutationFn: () => {
      const d = getValues()
      return pedirSugestoes(d.lojaId, d.canalAlvo, d.escolha === 'CATEGORIA' ? d.categoriaId : undefined)
    },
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
    onSuccess: (campanha) => {
      queryClient.invalidateQueries({ queryKey: ['campanhas'] })
      navigate(`/campanhas/${campanha.id}`)
    },
  })

  async function pedirSugestoesDaIa() {
    // Só a loja e o canal são necessários para sugerir
    if (await trigger(['lojaId', 'canalAlvo'])) sugerir.mutate()
  }

  /** "Usar esta sugestão": escolhe o produto sugerido no formulário. */
  function usarSugestao(s: Sugestao) {
    setValue('escolha', 'PRODUTO')
    // O seletor de produto só precisa de id, nome e saldo para mostrar a opção escolhida
    setValue('produto', { id: s.produtoId, nome: s.produtoNome, saldo: s.saldo } as ProdutoResumo, {
      shouldValidate: true,
    })
    setProdutoSugerido(s.produtoId)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }

  const ocupado = sugerir.isPending || gerar.isPending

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
        <CamposPedido control={control} setValue={setValue} desabilitado={ocupado} />
        <Stack direction="row" spacing={2} sx={{ mt: 3 }}>
          <Button variant="outlined" startIcon={<LightbulbIcon />} onClick={pedirSugestoesDaIa} disabled={ocupado}>
            Pedir sugestões à IA
          </Button>
          <Button type="submit" variant="contained" startIcon={<AutoAwesomeIcon />} disabled={ocupado}>
            Gerar briefing
          </Button>
        </Stack>
      </form>

      <Stack spacing={2} sx={{ mt: 2 }}>
        <AguardandoIa ativo={sugerir.isPending} texto="A IA está analisando as vendas e pensando em sugestões" />
        <AguardandoIa ativo={gerar.isPending} texto="A IA está escrevendo o briefing" />
        {sugerir.error && <Alert severity="error">{mensagemDeErro(sugerir.error)}</Alert>}
        {gerar.error && <Alert severity="error">{mensagemDeErro(gerar.error)}</Alert>}
      </Stack>

      {sugerir.data && (
        <>
          <Divider sx={{ my: 3 }} />
          <Typography variant="h6" gutterBottom>
            Sugestões da IA
          </Typography>
          <SugestoesSlm sugestoes={sugerir.data} aoUsar={usarSugestao} />
        </>
      )}
    </Paper>
  )
}

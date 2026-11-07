import { useEffect, useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, CircularProgress, MenuItem, Paper, Stack, Typography } from '@mui/material'
import { buscarConfiguracoes, salvarConfiguracoes } from '../api/configuracoes'
import { mensagemDeErro } from '../api/erros'
import { CampoTexto } from '../components/CampoTexto'
import { Mensagem, type TextoMensagem } from '../components/Mensagem'
import { POSICOES_LOGO } from '../types/configuracao'

const inteiroPositivo = (campo: string) =>
  z.number({ error: `Informe ${campo}.` }).int('Use um número inteiro.').positive('Deve ser maior que zero.')

const esquema = z.object({
  modeloSlm: z.string().trim().min(1, 'Informe o modelo da SLM.').max(80, 'Máximo de 80 caracteres.'),
  diasProdutoParado: inteiroPositivo('os dias sem venda'),
  minimoVendasAnalise: inteiroPositivo('o mínimo de vendas'),
  janelaResultadoDias: inteiroPositivo('a janela em dias'),
  posicaoLogo: z.enum(['SUP_ESQ', 'SUP_DIR', 'INF_ESQ', 'INF_DIR']),
})
type DadosConfiguracao = z.infer<typeof esquema>

/** RF06: parâmetros do sistema. Tela exclusiva do Administrador (RN29). */
export function ConfiguracoesPage() {
  const queryClient = useQueryClient()
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)
  const { data: configuracao, isLoading, error } = useQuery({
    queryKey: ['configuracoes'],
    queryFn: buscarConfiguracoes,
  })

  const { control, handleSubmit, reset } = useForm<DadosConfiguracao>({ resolver: zodResolver(esquema) })

  // Quando os dados chegam do servidor, preenche o formulário com eles.
  // O array [configuracao, reset] diz ao React: rode de novo só quando estes valores mudarem.
  useEffect(() => {
    if (configuracao) reset(configuracao)
  }, [configuracao, reset])

  const salvar = useMutation({
    mutationFn: salvarConfiguracoes,
    onSuccess: (salva) => {
      queryClient.setQueryData(['configuracoes'], salva) // atualiza o cache sem nova requisição
      setMensagem({ tipo: 'success', texto: 'Configurações salvas.' })
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  if (isLoading) return <CircularProgress />
  if (error) return <Alert severity="error">{mensagemDeErro(error)}</Alert>

  return (
    <Paper sx={{ p: 3, maxWidth: 640 }}>
      <Typography variant="h5" gutterBottom>
        Configurações
      </Typography>
      <form onSubmit={handleSubmit((dados) => salvar.mutate(dados))} noValidate>
        <Stack spacing={2}>
          <CampoTexto
            control={control}
            name="modeloSlm"
            label="Modelo da IA interna (SLM)"
            helperText="Nome do modelo no Ollama, ex.: qwen3:4b"
          />
          <CampoTexto
            control={control}
            name="diasProdutoParado"
            label="Dias sem venda para considerar um produto parado"
            type="number"
          />
          <CampoTexto
            control={control}
            name="minimoVendasAnalise"
            label="Mínimo de vendas para uma análise confiável"
            type="number"
          />
          <CampoTexto
            control={control}
            name="janelaResultadoDias"
            label="Janela, em dias, para medir o resultado da campanha"
            type="number"
          />
          <CampoTexto
            control={control}
            name="posicaoLogo"
            label="Posição preferida do logo na imagem"
            helperText="A IA tenta usar este canto, mas pode escolher outro para o logo não ficar sobre o produto."
            select
          >
            {POSICOES_LOGO.map((p) => (
              <MenuItem key={p.valor} value={p.valor}>
                {p.rotulo}
              </MenuItem>
            ))}
          </CampoTexto>

          {/* A chave nunca vem do servidor: só a informação se está configurada (RNF05) */}
          <Alert severity={configuracao?.chaveIaExternaConfigurada ? 'success' : 'warning'}>
            Chave da IA externa:{' '}
            {configuracao?.chaveIaExternaConfigurada
              ? 'configurada'
              : 'não configurada (defina IA_EXTERNA_API_KEY no servidor)'}
          </Alert>

          <Button type="submit" variant="contained" disabled={salvar.isPending}>
            Salvar
          </Button>
        </Stack>
      </form>
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

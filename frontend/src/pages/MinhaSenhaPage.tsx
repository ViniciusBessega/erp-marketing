import { useState } from 'react'
import { useMutation } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Button, Paper, Stack, Typography } from '@mui/material'
import { trocarMinhaSenha } from '../api/auth'
import { mensagemDeErro } from '../api/erros'
import { CampoTexto } from '../components/CampoTexto'
import { Mensagem, type TextoMensagem } from '../components/Mensagem'

const esquema = z
  .object({
    senhaAtual: z.string().min(1, 'Informe a senha atual.'),
    novaSenha: z.string().min(8, 'A nova senha deve ter ao menos 8 caracteres.').max(72, 'Máximo de 72 caracteres.'),
    confirmacao: z.string(),
  })
  // refine: regra que envolve mais de um campo; o erro aparece no campo "confirmacao"
  .refine((dados) => dados.novaSenha === dados.confirmacao, {
    message: 'A confirmação não confere com a nova senha.',
    path: ['confirmacao'],
  })
type DadosSenha = z.infer<typeof esquema>

/** RF05: cada usuário troca a própria senha. */
export function MinhaSenhaPage() {
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)
  const { control, handleSubmit, reset } = useForm<DadosSenha>({
    resolver: zodResolver(esquema),
    defaultValues: { senhaAtual: '', novaSenha: '', confirmacao: '' },
  })

  // useMutation: para operações que ALTERAM dados no servidor (o useQuery é para leitura)
  const troca = useMutation({
    mutationFn: (dados: DadosSenha) => trocarMinhaSenha(dados.senhaAtual, dados.novaSenha),
    onSuccess: () => {
      reset()
      setMensagem({ tipo: 'success', texto: 'Senha alterada com sucesso.' })
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  return (
    <Paper sx={{ p: 3, maxWidth: 480 }}>
      <Typography variant="h5" gutterBottom>
        Minha senha
      </Typography>
      <form onSubmit={handleSubmit((dados) => troca.mutate(dados))} noValidate>
        <Stack spacing={2}>
          <CampoTexto control={control} name="senhaAtual" label="Senha atual" type="password" />
          <CampoTexto control={control} name="novaSenha" label="Nova senha" type="password" />
          <CampoTexto control={control} name="confirmacao" label="Confirme a nova senha" type="password" />
          <Button type="submit" variant="contained" disabled={troca.isPending}>
            Alterar senha
          </Button>
        </Stack>
      </form>
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

import { useState } from 'react'
import { Navigate, useNavigate } from 'react-router'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Box, Button, Paper, Stack, Typography } from '@mui/material'
import { mensagemDeErro } from '../api/erros'
import { useAuth } from '../auth/useAuth'
import { CampoTexto } from '../components/CampoTexto'

// Zod descreve as regras do formulário; o TypeScript deduz o tipo dos dados a partir delas
const esquema = z.object({
  login: z.string().trim().min(1, 'Informe o login.'),
  senha: z.string().min(1, 'Informe a senha.'),
})
type DadosLogin = z.infer<typeof esquema>

export function LoginPage() {
  const { usuario, entrar } = useAuth()
  const navigate = useNavigate()
  const [erro, setErro] = useState<string | null>(null)

  // useForm guarda os valores dos campos; o zodResolver valida com o esquema antes do envio
  const { control, handleSubmit, formState } = useForm<DadosLogin>({
    resolver: zodResolver(esquema),
    defaultValues: { login: '', senha: '' },
  })

  // Já logado? Vai direto para o início
  if (usuario) {
    return <Navigate to="/" replace />
  }

  // handleSubmit só chama esta função se a validação passar
  async function enviar(dados: DadosLogin) {
    setErro(null)
    try {
      await entrar(dados.login, dados.senha)
      navigate('/')
    } catch (e) {
      setErro(mensagemDeErro(e))
    }
  }

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', bgcolor: 'grey.100' }}>
      <Paper sx={{ p: 4, width: 360 }}>
        <Typography variant="h5" gutterBottom>
          ERP Marketing
        </Typography>
        <Typography color="text.secondary" sx={{ mb: 3 }}>
          Entre com seu login e senha
        </Typography>
        <form onSubmit={handleSubmit(enviar)} noValidate>
          <Stack spacing={2}>
            {erro && <Alert severity="error">{erro}</Alert>}
            <CampoTexto control={control} name="login" label="Login" autoFocus />
            <CampoTexto control={control} name="senha" label="Senha" type="password" />
            <Button type="submit" variant="contained" size="large" disabled={formState.isSubmitting}>
              Entrar
            </Button>
          </Stack>
        </form>
      </Paper>
    </Box>
  )
}

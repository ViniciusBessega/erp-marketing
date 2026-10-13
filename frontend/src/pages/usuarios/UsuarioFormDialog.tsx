import { useEffect } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack } from '@mui/material'
import { CampoTexto } from '../../components/CampoTexto'
import { PERFIS, type Usuario } from '../../types/usuario'

const esquema = z.object({
  nome: z.string().trim().min(1, 'Informe o nome.').max(120, 'Máximo de 120 caracteres.'),
  login: z.string().trim().min(1, 'Informe o login.').max(60, 'Máximo de 60 caracteres.'),
  // A senha só é pedida na criação; na edição o campo nem aparece (ver "superRefine" abaixo)
  senha: z.string(),
  perfil: z.enum(['ADMINISTRADOR', 'OPERADOR']),
})
export type DadosUsuario = z.infer<typeof esquema>

interface Props {
  aberto: boolean
  /** null = criando um novo usuário; preenchido = editando este usuário */
  usuario: Usuario | null
  salvando: boolean
  aoFechar: () => void
  aoSalvar: (dados: DadosUsuario) => void
}

/** Diálogo de criar/editar usuário. Recebe tudo por props: quem decide o que fazer ao salvar é a página. */
export function UsuarioFormDialog({ aberto, usuario, salvando, aoFechar, aoSalvar }: Props) {
  const criando = usuario === null

  // Na criação, a senha passa a ser obrigatória e com no mínimo 8 caracteres
  const esquemaFinal = esquema.superRefine((dados, ctx) => {
    if (criando && (dados.senha.length < 8 || dados.senha.length > 72)) {
      ctx.addIssue({ code: 'custom', path: ['senha'], message: 'A senha deve ter entre 8 e 72 caracteres.' })
    }
  })

  const { control, handleSubmit, reset } = useForm<DadosUsuario>({ resolver: zodResolver(esquemaFinal) })

  // Sempre que o diálogo abre, preenche com o usuário em edição (ou limpa, se for criação)
  useEffect(() => {
    if (aberto) {
      reset({
        nome: usuario?.nome ?? '',
        login: usuario?.login ?? '',
        senha: '',
        perfil: usuario?.perfil ?? 'OPERADOR',
      })
    }
  }, [aberto, usuario, reset])

  return (
    <Dialog open={aberto} onClose={aoFechar} fullWidth maxWidth="sm">
      <form onSubmit={handleSubmit(aoSalvar)} noValidate>
        <DialogTitle>{criando ? 'Novo usuário' : 'Editar usuário'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <CampoTexto control={control} name="nome" label="Nome" autoFocus />
            <CampoTexto control={control} name="login" label="Login" />
            {criando && (
              <CampoTexto
                control={control}
                name="senha"
                label="Senha inicial"
                type="password"
                helperText="Mínimo de 8 caracteres. O usuário pode trocá-la depois em Minha senha."
              />
            )}
            <CampoTexto control={control} name="perfil" label="Perfil" select>
              {PERFIS.map((p) => (
                <MenuItem key={p.valor} value={p.valor}>
                  {p.rotulo}
                </MenuItem>
              ))}
            </CampoTexto>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={aoFechar}>Cancelar</Button>
          <Button type="submit" variant="contained" disabled={salvando}>
            Salvar
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

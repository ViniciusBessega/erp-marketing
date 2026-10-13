import { useEffect } from 'react'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Button, Dialog, DialogActions, DialogContent, DialogTitle } from '@mui/material'
import { CampoTexto } from '../../components/CampoTexto'
import type { Usuario } from '../../types/usuario'

const esquema = z.object({
  novaSenha: z.string().min(8, 'A senha deve ter ao menos 8 caracteres.').max(72, 'Máximo de 72 caracteres.'),
})
type DadosSenha = z.infer<typeof esquema>

interface Props {
  usuario: Usuario | null
  salvando: boolean
  aoFechar: () => void
  aoSalvar: (novaSenha: string) => void
}

/** RF05: o Administrador define uma nova senha para outro usuário. Aberto quando "usuario" não é null. */
export function RedefinirSenhaDialog({ usuario, salvando, aoFechar, aoSalvar }: Props) {
  const { control, handleSubmit, reset } = useForm<DadosSenha>({
    resolver: zodResolver(esquema),
    defaultValues: { novaSenha: '' },
  })

  useEffect(() => {
    if (usuario) reset({ novaSenha: '' })
  }, [usuario, reset])

  return (
    <Dialog open={usuario !== null} onClose={aoFechar} fullWidth maxWidth="xs">
      <form onSubmit={handleSubmit((dados) => aoSalvar(dados.novaSenha))} noValidate>
        <DialogTitle>Redefinir senha de {usuario?.nome}</DialogTitle>
        <DialogContent>
          <CampoTexto
            control={control}
            name="novaSenha"
            label="Nova senha"
            type="password"
            autoFocus
            sx={{ mt: 1 }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={aoFechar}>Cancelar</Button>
          <Button type="submit" variant="contained" disabled={salvando}>
            Redefinir
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}

import { useEffect } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import {
  Autocomplete,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  TextField,
} from '@mui/material'
import { CampoTexto } from '../../components/CampoTexto'
import { useLojasOpcoes } from '../../hooks/useLojasOpcoes'
import { PERFIS, type Usuario } from '../../types/usuario'

const esquema = z.object({
  nome: z.string().trim().min(1, 'Informe o nome.').max(120, 'Máximo de 120 caracteres.'),
  login: z.string().trim().min(1, 'Informe o login.').max(60, 'Máximo de 60 caracteres.'),
  // A senha só é pedida na criação; na edição o campo nem aparece (ver "superRefine" abaixo)
  senha: z.string(),
  perfil: z.enum(['ADMINISTRADOR', 'OPERADOR']),
  lojaIds: z.array(z.number()),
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
  const { data: lojas = [] } = useLojasOpcoes()

  const esquemaFinal = esquema.superRefine((dados, ctx) => {
    // Na criação, a senha passa a ser obrigatória e com no mínimo 8 caracteres
    if (criando && (dados.senha.length < 8 || dados.senha.length > 72)) {
      ctx.addIssue({ code: 'custom', path: ['senha'], message: 'A senha deve ter entre 8 e 72 caracteres.' })
    }
    // RF04: o Operador trabalha em ao menos uma loja
    if (dados.perfil === 'OPERADOR' && dados.lojaIds.length === 0) {
      ctx.addIssue({ code: 'custom', path: ['lojaIds'], message: 'Escolha pelo menos uma loja para o Operador.' })
    }
  })

  const { control, handleSubmit, reset } = useForm<DadosUsuario>({ resolver: zodResolver(esquemaFinal) })
  // O campo de lojas só aparece quando o perfil escolhido é Operador
  const perfil = useWatch({ control, name: 'perfil' })

  // Sempre que o diálogo abre, preenche com o usuário em edição (ou limpa, se for criação)
  useEffect(() => {
    if (aberto) {
      reset({
        nome: usuario?.nome ?? '',
        login: usuario?.login ?? '',
        senha: '',
        perfil: usuario?.perfil ?? 'OPERADOR',
        lojaIds: usuario?.lojas.map((l) => l.id) ?? [],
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

            {perfil === 'OPERADOR' && (
              // Autocomplete com "multiple": escolhe várias lojas, que aparecem como etiquetas no campo.
              // O formulário guarda só os ids; o Autocomplete trabalha com os objetos de loja.
              <Controller
                control={control}
                name="lojaIds"
                render={({ field, fieldState }) => (
                  <Autocomplete
                    multiple
                    options={lojas}
                    getOptionLabel={(loja) => loja.nome}
                    value={lojas.filter((l) => field.value?.includes(l.id))}
                    onChange={(_, escolhidas) => field.onChange(escolhidas.map((l) => l.id))}
                    renderInput={(params) => (
                      <TextField
                        {...params}
                        label="Lojas em que o Operador trabalha"
                        error={!!fieldState.error}
                        helperText={fieldState.error?.message ?? 'Ele só registra e consulta vendas e estoque destas lojas.'}
                      />
                    )}
                  />
                )}
              />
            )}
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

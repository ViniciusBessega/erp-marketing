import { useEffect, useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useFieldArray, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import {
  Alert,
  Button,
  CircularProgress,
  IconButton,
  Link,
  MenuItem,
  Paper,
  Stack,
  Tooltip,
  Typography,
} from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import DeleteIcon from '@mui/icons-material/Delete'
import { salvarDadosEmpresa } from '../api/empresa'
import { mensagemDeErro } from '../api/erros'
import { CampoTexto } from '../components/CampoTexto'
import { Mensagem, type TextoMensagem } from '../components/Mensagem'
import { useEmpresa } from '../hooks/useEmpresa'
import { REDES_SOCIAIS } from '../types/empresa'

const esquema = z.object({
  nome: z.string().trim().min(1, 'Informe o nome da empresa.').max(150, 'Máximo de 150 caracteres.'),
  segmento: z.string().max(100, 'Máximo de 100 caracteres.'),
  descricao: z.string(),
  publicoAlvo: z.string(),
  redesSociais: z.array(
    z
      .object({
        rede: z.enum(['INSTAGRAM', 'FACEBOOK', 'TIKTOK', 'OUTRA']),
        endereco: z.string().trim().min(1, 'Informe o perfil ou link.').max(255, 'Máximo de 255 caracteres.'),
      })
      // O formato depende da rede escolhida: perfil (@usuario) ou link completo.
      // A mesma regra é conferida no back-end (EmpresaService); aqui é só para avisar antes de enviar.
      .superRefine((item, ctx) => {
        if (item.endereco === '') return
        const valido =
          item.rede === 'OUTRA'
            ? /^https?:\/\/\S+$/.test(item.endereco)
            : /^@?[A-Za-z0-9._]{1,50}$/.test(item.endereco)
        if (!valido) {
          ctx.addIssue({
            code: 'custom',
            path: ['endereco'],
            message:
              item.rede === 'OUTRA'
                ? 'Informe o link completo, começando com https://'
                : 'Informe só o nome do perfil, ex.: @lojaexemplo (sem o link).',
          })
        }
      }),
  ),
})
type DadosEmpresa = z.infer<typeof esquema>

/** RF07: dados da empresa e redes sociais. O primeiro salvamento cria o registro da empresa. */
export function EmpresaPage() {
  const queryClient = useQueryClient()
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)
  const { data: empresa, isLoading } = useEmpresa()

  const { control, handleSubmit, reset } = useForm<DadosEmpresa>({
    resolver: zodResolver(esquema),
    defaultValues: { nome: '', segmento: '', descricao: '', publicoAlvo: '', redesSociais: [] },
  })

  // useFieldArray: lista dinâmica de campos (adicionar/remover linhas de redes sociais)
  const redes = useFieldArray({ control, name: 'redesSociais' })
  // useWatch: acompanha os valores atuais das redes, para trocar o rótulo do campo conforme a rede escolhida
  const redesAtuais = useWatch({ control, name: 'redesSociais' })

  useEffect(() => {
    if (empresa) {
      reset({
        nome: empresa.nome,
        segmento: empresa.segmento ?? '',
        descricao: empresa.descricao ?? '',
        publicoAlvo: empresa.publicoAlvo ?? '',
        // O "link" vem calculado do back; o formulário só edita rede e endereço
        redesSociais: empresa.redesSociais.map(({ rede, endereco }) => ({ rede, endereco })),
      })
    }
  }, [empresa, reset])

  const salvar = useMutation({
    mutationFn: salvarDadosEmpresa,
    onSuccess: (salva) => {
      queryClient.setQueryData(['empresa'], salva) // o nome no topo da tela atualiza na hora
      setMensagem({ tipo: 'success', texto: 'Dados da empresa salvos.' })
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  if (isLoading) return <CircularProgress />

  return (
    <Paper sx={{ p: 3, maxWidth: 800 }}>
      <Typography variant="h5" gutterBottom>
        Dados da empresa
      </Typography>
      {!empresa && (
        <Alert severity="info" sx={{ mb: 2 }}>
          A empresa ainda não foi cadastrada. Preencha os dados e salve.
        </Alert>
      )}
      <form onSubmit={handleSubmit((dados) => salvar.mutate(dados))} noValidate>
        <Stack spacing={2}>
          <CampoTexto control={control} name="nome" label="Nome da empresa" />
          <CampoTexto control={control} name="segmento" label="Segmento" helperText="Ex.: moda feminina, padaria" />
          <CampoTexto control={control} name="descricao" label="Descrição do negócio" multiline minRows={3} />
          <CampoTexto
            control={control}
            name="publicoAlvo"
            label="Público-alvo declarado"
            multiline
            minRows={2}
            helperText="Quem a empresa acredita que são seus clientes"
          />

          <Typography variant="h6">Redes sociais</Typography>
          {/* redes.fields tem um "id" estável gerado pelo React Hook Form, usado como key */}
          {redes.fields.map((campo, indice) => (
            <Stack key={campo.id} direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
              <CampoTexto control={control} name={`redesSociais.${indice}.rede`} label="Rede" select sx={{ maxWidth: 180 }}>
                {REDES_SOCIAIS.map((r) => (
                  <MenuItem key={r.valor} value={r.valor}>
                    {r.rotulo}
                  </MenuItem>
                ))}
              </CampoTexto>
              {redesAtuais?.[indice]?.rede === 'OUTRA' ? (
                <CampoTexto
                  control={control}
                  name={`redesSociais.${indice}.endereco`}
                  label="Link da página"
                  placeholder="https://..."
                  helperText="Link completo, começando com https://"
                />
              ) : (
                <CampoTexto
                  control={control}
                  name={`redesSociais.${indice}.endereco`}
                  label="Perfil"
                  placeholder="@lojaexemplo"
                  helperText="Só o nome do perfil. O link é montado pelo sistema."
                />
              )}
              <Tooltip title="Remover">
                <IconButton onClick={() => redes.remove(indice)} sx={{ mt: 1 }}>
                  <DeleteIcon />
                </IconButton>
              </Tooltip>
            </Stack>
          ))}
          <Button
            startIcon={<AddIcon />}
            onClick={() => redes.append({ rede: 'INSTAGRAM', endereco: '' })}
            sx={{ alignSelf: 'flex-start' }}
          >
            Adicionar rede social
          </Button>

          {/* Links montados pelo back-end a partir do que já está salvo, para conferir se abrem a página certa */}
          {empresa && empresa.redesSociais.length > 0 && (
            <Stack spacing={0.5}>
              <Typography variant="body2" color="text.secondary">
                Links salvos (clique para conferir):
              </Typography>
              {empresa.redesSociais.map((r) => (
                <Link key={r.link} href={r.link} target="_blank" rel="noopener noreferrer" variant="body2">
                  {r.link}
                </Link>
              ))}
            </Stack>
          )}

          <Button type="submit" variant="contained" disabled={salvar.isPending}>
            Salvar
          </Button>
        </Stack>
      </form>
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

import { useEffect } from 'react'
import { useFieldArray, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  IconButton,
  MenuItem,
  Stack,
  Tooltip,
  Typography,
} from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import DeleteIcon from '@mui/icons-material/Delete'
import { CampoTexto } from '../../components/CampoTexto'
import { TIPOS_LOJA, UFS, type Loja, type LojaEntrada } from '../../types/loja'

const esquema = z
  .object({
    nome: z.string().trim().min(1, 'Informe o nome da loja.').max(120, 'Máximo de 120 caracteres.'),
    tipo: z.enum(['FISICA', 'ONLINE', 'MISTA']),
    cep: z.string(),
    logradouro: z.string().max(150, 'Máximo de 150 caracteres.'),
    numero: z.string().max(20, 'Máximo de 20 caracteres.'),
    complemento: z.string().max(80, 'Máximo de 80 caracteres.'),
    bairro: z.string().max(80, 'Máximo de 80 caracteres.'),
    cidade: z.string().max(100, 'Máximo de 100 caracteres.'),
    uf: z.string(),
    horarioFuncionamento: z.string().max(255, 'Máximo de 255 caracteres.'),
    plataformas: z.array(
      z.object({
        id: z.number().nullable(),
        nome: z.string().trim().min(1, 'Informe o nome.').max(80, 'Máximo de 80 caracteres.'),
        link: z.string().trim().regex(/^https?:\/\/\S+$/, 'O link deve começar com https://'),
      }),
    ),
  })
  // RN01: as exigências mudam conforme o tipo da loja
  .superRefine((dados, ctx) => {
    const exigir = (campo: keyof typeof dados, mensagem: string) => {
      if (String(dados[campo]).trim() === '') ctx.addIssue({ code: 'custom', path: [campo], message: mensagem })
    }
    if (dados.tipo !== 'ONLINE') {
      if (dados.cep.replace(/\D/g, '').length !== 8) {
        ctx.addIssue({ code: 'custom', path: ['cep'], message: 'Informe o CEP com 8 dígitos.' })
      }
      exigir('logradouro', 'Informe o logradouro.')
      exigir('numero', 'Informe o número.')
      exigir('cidade', 'Informe a cidade.')
      exigir('uf', 'Escolha a UF.')
      exigir('horarioFuncionamento', 'Informe o horário de funcionamento.')
    }
    if (dados.tipo !== 'FISICA' && dados.plataformas.length === 0) {
      ctx.addIssue({
        code: 'custom',
        path: ['plataformas'],
        message: 'Loja online ou mista precisa de ao menos uma plataforma de venda.',
      })
    }
  })
type DadosLoja = z.infer<typeof esquema>

interface Props {
  aberto: boolean
  loja: Loja | null
  salvando: boolean
  aoFechar: () => void
  aoSalvar: (dados: LojaEntrada) => void
}

/** Criar/editar loja. Os campos mostrados mudam conforme o tipo (física, online ou mista). */
export function LojaFormDialog({ aberto, loja, salvando, aoFechar, aoSalvar }: Props) {
  const { control, handleSubmit, reset, formState } = useForm<DadosLoja>({ resolver: zodResolver(esquema) })
  const plataformas = useFieldArray({ control, name: 'plataformas' })
  const tipo = useWatch({ control, name: 'tipo' })

  useEffect(() => {
    if (aberto) {
      reset({
        nome: loja?.nome ?? '',
        tipo: loja?.tipo ?? 'FISICA',
        cep: loja?.cep ?? '',
        logradouro: loja?.logradouro ?? '',
        numero: loja?.numero ?? '',
        complemento: loja?.complemento ?? '',
        bairro: loja?.bairro ?? '',
        cidade: loja?.cidade ?? '',
        uf: loja?.uf ?? '',
        horarioFuncionamento: loja?.horarioFuncionamento ?? '',
        // O formulário mostra só as plataformas ativas; as inativas ficam guardadas no histórico
        plataformas: (loja?.plataformas ?? [])
          .filter((p) => p.ativo)
          .map((p) => ({ id: p.id, nome: p.nome, link: p.link })),
      })
    }
  }, [aberto, loja, reset])

  const temEndereco = tipo !== 'ONLINE'
  const vendeOnline = tipo !== 'FISICA'

  return (
    <Dialog open={aberto} onClose={aoFechar} fullWidth maxWidth="md">
      <form onSubmit={handleSubmit(aoSalvar)} noValidate>
        <DialogTitle>{loja ? 'Editar loja' : 'Nova loja'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Stack direction="row" spacing={2}>
              <CampoTexto control={control} name="nome" label="Nome da loja" autoFocus />
              <CampoTexto control={control} name="tipo" label="Tipo" select sx={{ maxWidth: 260 }}>
                {TIPOS_LOJA.map((t) => (
                  <MenuItem key={t.valor} value={t.valor}>
                    {t.rotulo}
                  </MenuItem>
                ))}
              </CampoTexto>
            </Stack>

            {temEndereco && (
              <>
                <Typography variant="h6">Endereço e horário</Typography>
                <Stack direction="row" spacing={2}>
                  <CampoTexto control={control} name="cep" label="CEP" placeholder="00000-000" sx={{ maxWidth: 160 }} />
                  <CampoTexto control={control} name="logradouro" label="Logradouro" />
                  <CampoTexto control={control} name="numero" label="Número" sx={{ maxWidth: 120 }} />
                </Stack>
                <Stack direction="row" spacing={2}>
                  <CampoTexto control={control} name="complemento" label="Complemento" />
                  <CampoTexto control={control} name="bairro" label="Bairro" />
                </Stack>
                <Stack direction="row" spacing={2}>
                  <CampoTexto control={control} name="cidade" label="Cidade" />
                  <CampoTexto control={control} name="uf" label="UF" select sx={{ maxWidth: 100 }}>
                    {UFS.map((uf) => (
                      <MenuItem key={uf} value={uf}>
                        {uf}
                      </MenuItem>
                    ))}
                  </CampoTexto>
                </Stack>
                <CampoTexto
                  control={control}
                  name="horarioFuncionamento"
                  label="Horário de funcionamento"
                  placeholder="Ex.: seg a sex, 9h às 18h; sáb, 9h às 13h"
                />
              </>
            )}

            {vendeOnline && (
              <>
                <Typography variant="h6">Plataformas de venda online</Typography>
                {formState.errors.plataformas?.message && (
                  <Alert severity="error">{formState.errors.plataformas.message}</Alert>
                )}
                {plataformas.fields.map((campo, indice) => (
                  <Stack key={campo.id} direction="row" spacing={2} sx={{ alignItems: 'flex-start' }}>
                    <CampoTexto
                      control={control}
                      name={`plataformas.${indice}.nome`}
                      label="Plataforma"
                      placeholder="Ex.: Mercado Livre"
                      sx={{ maxWidth: 240 }}
                    />
                    <CampoTexto
                      control={control}
                      name={`plataformas.${indice}.link`}
                      label="Link da loja na plataforma"
                      placeholder="https://..."
                    />
                    <Tooltip title="Retirar (a plataforma fica inativa, o histórico de vendas é mantido)">
                      <IconButton onClick={() => plataformas.remove(indice)} sx={{ mt: 1 }}>
                        <DeleteIcon />
                      </IconButton>
                    </Tooltip>
                  </Stack>
                ))}
                <Button
                  startIcon={<AddIcon />}
                  onClick={() => plataformas.append({ id: null, nome: '', link: '' })}
                  sx={{ alignSelf: 'flex-start' }}
                >
                  Adicionar plataforma
                </Button>
              </>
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

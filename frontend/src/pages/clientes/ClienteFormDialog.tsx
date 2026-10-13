import { useEffect } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import dayjs, { type Dayjs } from 'dayjs'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'
import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  MenuItem,
  Stack,
  ToggleButton,
  ToggleButtonGroup,
} from '@mui/material'
import { CampoTexto } from '../../components/CampoTexto'
import {
  formatarCnpj,
  formatarCpf,
  GENEROS,
  TIPOS_PESSOA,
  type ClienteDetalhe,
  type ClienteEntrada,
  type Genero,
} from '../../types/cliente'
import { UFS } from '../../types/loja'

/** Tira pontuação e espaços: "11.222.333/0001-81" → "11222333000181". */
const semPontuacao = (v: string) => v.replace(/[^0-9A-Za-z]/g, '')

const esquema = z
  .object({
    tipoPessoa: z.enum(['FISICA', 'JURIDICA']),
    nome: z.string().trim().min(1, 'Informe este campo.').max(150, 'Máximo de 150 caracteres.'),
    cpf: z.string(),
    cnpj: z.string(),
    inscricaoEstadual: z.string().max(20, 'Máximo de 20 caracteres.'),
    nomeFantasia: z.string().max(150, 'Máximo de 150 caracteres.'),
    email: z.union([z.literal(''), z.email('E-mail inválido.').max(150, 'Máximo de 150 caracteres.')]),
    telefone: z.string().max(20, 'Máximo de 20 caracteres.'),
    // A data de nascimento não pode ser futura (o back confere de novo)
    dataNascimento: z
      .custom<Dayjs | null>()
      .refine((d) => d === null || d.isValid(), 'Data inválida.')
      .refine((d) => d === null || !d.isAfter(dayjs(), 'day'), 'A data de nascimento não pode ser futura.'),
    genero: z.union([z.literal(''), z.enum(['FEMININO', 'MASCULINO', 'OUTRO', 'NAO_INFORMADO'])]),
    cidade: z.string().max(100, 'Máximo de 100 caracteres.'),
    uf: z.string(),
    pais: z.string().max(60, 'Máximo de 60 caracteres.'),
  })
  // Regras que dependem do tipo. Os dígitos verificadores de CPF e CNPJ são conferidos no back.
  .superRefine((d, ctx) => {
    if (d.tipoPessoa === 'JURIDICA') {
      const cnpj = semPontuacao(d.cnpj)
      if (cnpj.length === 0) {
        ctx.addIssue({ code: 'custom', path: ['cnpj'], message: 'Informe o CNPJ.' })
      } else if (cnpj.length !== 14) {
        ctx.addIssue({ code: 'custom', path: ['cnpj'], message: 'O CNPJ deve ter 14 caracteres.' })
      }
    } else {
      const cpf = semPontuacao(d.cpf)
      if (cpf.length !== 0 && cpf.length !== 11) {
        ctx.addIssue({ code: 'custom', path: ['cpf'], message: 'O CPF deve ter 11 dígitos.' })
      }
    }
  })
type DadosCliente = z.infer<typeof esquema>

/** Converte os dados do formulário no formato que o back espera (só os campos do tipo escolhido). */
function paraEntrada(d: DadosCliente): ClienteEntrada {
  const empresa = d.tipoPessoa === 'JURIDICA'
  return {
    tipoPessoa: d.tipoPessoa,
    nome: d.nome,
    cpf: empresa ? '' : d.cpf,
    cnpj: empresa ? d.cnpj : '',
    inscricaoEstadual: empresa ? d.inscricaoEstadual : '',
    nomeFantasia: empresa ? d.nomeFantasia : '',
    email: d.email,
    telefone: d.telefone,
    dataNascimento: !empresa && d.dataNascimento ? d.dataNascimento.format('YYYY-MM-DD') : null,
    genero: empresa || d.genero === '' ? null : (d.genero as Genero),
    cidade: d.cidade,
    uf: d.uf,
    pais: d.pais,
  }
}

interface Props {
  aberto: boolean
  /** null = novo cliente; preenchido = editando este cliente */
  cliente: ClienteDetalhe | null
  salvando: boolean
  aoFechar: () => void
  aoSalvar: (dados: ClienteEntrada) => void
}

/**
 * Diálogo de criar/editar cliente (RF27), pessoa física ou empresa.
 * Pessoa física: só o nome é obrigatório. Empresa: razão social e CNPJ obrigatórios.
 * O tipo só é escolhido no cadastro; na edição o botão fica travado.
 */
export function ClienteFormDialog({ aberto, cliente, salvando, aoFechar, aoSalvar }: Props) {
  const { control, handleSubmit, reset } = useForm<DadosCliente>({ resolver: zodResolver(esquema) })
  // Os campos mudam conforme o tipo escolhido
  const tipoPessoa = useWatch({ control, name: 'tipoPessoa' })
  const empresa = tipoPessoa === 'JURIDICA'

  // Sempre que o diálogo abre, preenche com o cliente em edição (ou limpa, para um novo)
  useEffect(() => {
    if (aberto) {
      reset({
        tipoPessoa: cliente?.tipoPessoa ?? 'FISICA',
        nome: cliente?.nome ?? '',
        cpf: formatarCpf(cliente?.cpf),
        cnpj: formatarCnpj(cliente?.cnpj),
        inscricaoEstadual: cliente?.inscricaoEstadual ?? '',
        nomeFantasia: cliente?.nomeFantasia ?? '',
        email: cliente?.email ?? '',
        telefone: cliente?.telefone ?? '',
        dataNascimento: cliente?.dataNascimento ? dayjs(cliente.dataNascimento) : null,
        genero: cliente?.genero ?? '',
        cidade: cliente?.cidade ?? '',
        uf: cliente?.uf ?? '',
        pais: cliente ? (cliente.pais ?? '') : 'Brasil',
      })
    }
  }, [aberto, cliente, reset])

  return (
    <Dialog open={aberto} onClose={aoFechar} fullWidth maxWidth="sm">
      <form onSubmit={handleSubmit((d) => aoSalvar(paraEntrada(d)))} noValidate>
        <DialogTitle>{cliente ? 'Editar cliente' : 'Novo cliente'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Controller
              control={control}
              name="tipoPessoa"
              render={({ field }) => (
                <ToggleButtonGroup
                  exclusive
                  color="primary"
                  value={field.value}
                  onChange={(_, novo) => novo && field.onChange(novo)}
                  disabled={cliente !== null}
                >
                  {TIPOS_PESSOA.map((t) => (
                    <ToggleButton key={t.valor} value={t.valor}>
                      {t.rotulo}
                    </ToggleButton>
                  ))}
                </ToggleButtonGroup>
              )}
            />

            <CampoTexto control={control} name="nome" label={empresa ? 'Razão social' : 'Nome'} autoFocus />

            {empresa ? (
              <>
                <CampoTexto control={control} name="nomeFantasia" label="Nome fantasia (opcional)" />
                <Stack direction="row" spacing={2}>
                  <CampoTexto
                    control={control}
                    name="cnpj"
                    label="CNPJ"
                    placeholder="00.000.000/0000-00"
                    helperText="Aceita também o CNPJ com letras."
                  />
                  <CampoTexto control={control} name="inscricaoEstadual" label="Inscrição estadual (opcional)" />
                </Stack>
              </>
            ) : (
              <>
                <Stack direction="row" spacing={2}>
                  <CampoTexto control={control} name="cpf" label="CPF (opcional)" placeholder="000.000.000-00" />
                  <Controller
                    control={control}
                    name="dataNascimento"
                    render={({ field, fieldState }) => (
                      <DatePicker
                        label="Data de nascimento"
                        value={field.value}
                        onChange={field.onChange}
                        disableFuture
                        slotProps={{
                          field: { clearable: true },
                          textField: { fullWidth: true, error: !!fieldState.error, helperText: fieldState.error?.message },
                        }}
                      />
                    )}
                  />
                </Stack>
                <CampoTexto control={control} name="genero" label="Gênero" select>
                  <MenuItem value="">Não informado no cadastro</MenuItem>
                  {GENEROS.map((g) => (
                    <MenuItem key={g.valor} value={g.valor}>
                      {g.rotulo}
                    </MenuItem>
                  ))}
                </CampoTexto>
              </>
            )}

            <Stack direction="row" spacing={2}>
              <CampoTexto control={control} name="email" label="E-mail" type="email" />
              <CampoTexto control={control} name="telefone" label="Telefone" />
            </Stack>
            <Stack direction="row" spacing={2}>
              <CampoTexto control={control} name="cidade" label="Cidade" />
              <CampoTexto control={control} name="uf" label="UF" select sx={{ maxWidth: 110 }}>
                <MenuItem value="">—</MenuItem>
                {UFS.map((uf) => (
                  <MenuItem key={uf} value={uf}>
                    {uf}
                  </MenuItem>
                ))}
              </CampoTexto>
              <CampoTexto control={control} name="pais" label="País" />
            </Stack>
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

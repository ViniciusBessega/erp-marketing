import { useEffect } from 'react'
import { useForm, useWatch } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { z } from 'zod'
import { Alert, Button, Dialog, DialogActions, DialogContent, DialogTitle, MenuItem, Stack } from '@mui/material'
import { CampoTexto } from '../../components/CampoTexto'
import {
  DIAS_SEMANA,
  MESES,
  ORDENS_SEMANA,
  TIPOS_REGRA,
  type DataComemorativa,
  type DataComemorativaEntrada,
} from '../../types/calendario'

const esquema = z
  .object({
    nome: z.string().trim().min(1, 'Informe o nome da data.').max(100, 'Máximo de 100 caracteres.'),
    tipoRegra: z.enum(['FIXA', 'N_ESIMO_DIA_SEMANA', 'PASCOA', 'CARNAVAL', 'BLACK_FRIDAY']),
    dia: z.number().int('Use um número inteiro.').min(1, 'O dia vai de 1 a 31.').max(31, 'O dia vai de 1 a 31.').optional(),
    mes: z.number().optional(),
    ordemSemana: z.number().optional(),
    diaSemana: z.number().optional(),
    antecedenciaDias: z
      .number({ error: 'Informe a antecedência.' })
      .int('Use um número inteiro.')
      .min(1, 'Deve ser maior que zero.')
      .max(365, 'No máximo 365 dias.'),
  })
  // Os campos obrigatórios mudam conforme a regra
  .superRefine((dados, ctx) => {
    const exigir = (campo: 'dia' | 'mes' | 'ordemSemana' | 'diaSemana', mensagem: string) => {
      if (dados[campo] === undefined) ctx.addIssue({ code: 'custom', path: [campo], message: mensagem })
    }
    if (dados.tipoRegra === 'FIXA') {
      exigir('dia', 'Informe o dia.')
      exigir('mes', 'Escolha o mês.')
      // new Date(2024, mes, 0) = último dia do mês (2024 é bissexto: aceita 29/02)
      if (dados.dia !== undefined && dados.mes !== undefined && dados.dia > new Date(2024, dados.mes, 0).getDate()) {
        ctx.addIssue({ code: 'custom', path: ['dia'], message: `${MESES[dados.mes - 1]} não tem dia ${dados.dia}.` })
      }
    }
    if (dados.tipoRegra === 'N_ESIMO_DIA_SEMANA') {
      exigir('ordemSemana', 'Escolha qual ocorrência.')
      exigir('diaSemana', 'Escolha o dia da semana.')
      exigir('mes', 'Escolha o mês.')
    }
  })
type DadosData = z.infer<typeof esquema>

interface Props {
  aberto: boolean
  data: DataComemorativa | null
  salvando: boolean
  aoFechar: () => void
  aoSalvar: (dados: DataComemorativaEntrada) => void
}

/**
 * Criar/editar data comemorativa (RF41). Os campos da regra aparecem conforme o tipo escolhido.
 * Nas datas do calendário padrão só a antecedência fica habilitada.
 */
export function DataComemorativaFormDialog({ aberto, data, salvando, aoFechar, aoSalvar }: Props) {
  const { control, handleSubmit, reset } = useForm<DadosData>({ resolver: zodResolver(esquema) })
  // useWatch "assiste" um campo: quando o usuário troca o tipo de regra, o componente redesenha
  // e passa a mostrar os campos daquela regra
  const tipoRegra = useWatch({ control, name: 'tipoRegra' })
  const travada = data?.padraoSistema ?? false

  // Ao abrir, preenche o formulário com a data em edição (ou vazio, para uma nova)
  useEffect(() => {
    if (aberto) {
      reset({
        nome: data?.nome ?? '',
        tipoRegra: data?.tipoRegra ?? 'FIXA',
        dia: data?.dia ?? undefined,
        mes: data?.mes ?? undefined,
        ordemSemana: data?.ordemSemana ?? undefined,
        diaSemana: data?.diaSemana ?? undefined,
        antecedenciaDias: data?.antecedenciaDias ?? 14,
      })
    }
  }, [aberto, data, reset])

  // Envia só os campos que a regra usa
  function enviar(dados: DadosData) {
    const fixa = dados.tipoRegra === 'FIXA'
    const nEsimo = dados.tipoRegra === 'N_ESIMO_DIA_SEMANA'
    aoSalvar({
      nome: dados.nome,
      tipoRegra: dados.tipoRegra,
      dia: fixa ? dados.dia : undefined,
      mes: fixa || nEsimo ? dados.mes : undefined,
      ordemSemana: nEsimo ? dados.ordemSemana : undefined,
      diaSemana: nEsimo ? dados.diaSemana : undefined,
      antecedenciaDias: dados.antecedenciaDias,
    })
  }

  const seletorMes = (
    <CampoTexto control={control} name="mes" label="Mês" select disabled={travada}>
      {MESES.map((nome, indice) => (
        <MenuItem key={nome} value={indice + 1}>
          {nome}
        </MenuItem>
      ))}
    </CampoTexto>
  )

  return (
    <Dialog open={aberto} onClose={aoFechar} fullWidth maxWidth="sm">
      <form onSubmit={handleSubmit(enviar)} noValidate>
        <DialogTitle>{data ? 'Editar data comemorativa' : 'Nova data comemorativa'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            {travada && (
              <Alert severity="info">
                Esta data faz parte do calendário comercial padrão: só a antecedência pode ser alterada. Para uma
                regra diferente, cadastre uma data própria.
              </Alert>
            )}
            <CampoTexto control={control} name="nome" label="Nome" autoFocus={!travada} disabled={travada} />
            <CampoTexto control={control} name="tipoRegra" label="Como a data é definida" select disabled={travada}>
              {TIPOS_REGRA.map((t) => (
                <MenuItem key={t.valor} value={t.valor}>
                  {t.rotulo}
                </MenuItem>
              ))}
            </CampoTexto>

            {tipoRegra === 'FIXA' && (
              <Stack direction="row" spacing={2}>
                <CampoTexto control={control} name="dia" label="Dia" type="number" disabled={travada} sx={{ maxWidth: 120 }} />
                {seletorMes}
              </Stack>
            )}

            {tipoRegra === 'N_ESIMO_DIA_SEMANA' && (
              <Stack direction="row" spacing={2}>
                <CampoTexto control={control} name="ordemSemana" label="Qual" select disabled={travada}>
                  {ORDENS_SEMANA.map((o) => (
                    <MenuItem key={o.valor} value={o.valor}>
                      {o.rotulo}
                    </MenuItem>
                  ))}
                </CampoTexto>
                <CampoTexto control={control} name="diaSemana" label="Dia da semana" select disabled={travada}>
                  {DIAS_SEMANA.map((nome, indice) => (
                    <MenuItem key={nome} value={indice + 1}>
                      {nome}
                    </MenuItem>
                  ))}
                </CampoTexto>
                {seletorMes}
              </Stack>
            )}

            <CampoTexto
              control={control}
              name="antecedenciaDias"
              label="Antecedência da campanha (dias)"
              type="number"
              autoFocus={travada}
              helperText="Quantos dias antes da data a campanha deve começar a ser preparada."
            />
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

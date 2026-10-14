import { Controller, useWatch, type Control, type UseFormSetValue } from 'react-hook-form'
import { FormControlLabel, MenuItem, Radio, RadioGroup, Stack, TextField, Typography } from '@mui/material'
import { SeletorCategoria } from '../../components/SeletorCategoria'
import { SeletorLoja } from '../../components/SeletorLoja'
import { SeletorProduto } from '../../components/SeletorProduto'
import { useLojasOpcoes } from '../../hooks/useLojasOpcoes'
import {
  CANAIS_ALVO_POR_TIPO,
  ROTULO_CANAL_ALVO,
  ROTULO_FORMATO,
  ROTULO_REDE,
  type FormatoCampanha,
  type RedeSocialCampanha,
} from '../../types/campanha'
import type { DadosPedido } from './pedidoCampanha'

interface Props {
  control: Control<DadosPedido>
  setValue: UseFormSetValue<DadosPedido>
  desabilitado?: boolean
}

/**
 * Campos do pedido de campanha (RF50). Recebe por props o "control" e o "setValue" do useForm de quem usa,
 * assim o mesmo bloco de campos serve à tela de campanha e à comparação de modelos.
 */
export function CamposPedido({ control, setValue, desabilitado }: Props) {
  const { data: lojas = [] } = useLojasOpcoes()
  // useWatch "observa" campos: o componente redesenha quando eles mudam
  const lojaId = useWatch({ control, name: 'lojaId' })
  const escolha = useWatch({ control, name: 'escolha' })

  const tipoLoja = lojas.find((l) => l.id === lojaId)?.tipo
  const canais = tipoLoja ? CANAIS_ALVO_POR_TIPO[tipoLoja] : []

  /** Trocou a loja: o canal passa a ser o padrão do tipo dela e o produto é limpo (o saldo é por loja). */
  function trocarLoja(novaLojaId: number | '') {
    if (novaLojaId === '') return
    setValue('lojaId', novaLojaId, { shouldValidate: true })
    const tipo = lojas.find((l) => l.id === novaLojaId)?.tipo
    if (tipo) {
      const permitidos = CANAIS_ALVO_POR_TIPO[tipo]
      setValue('canalAlvo', permitidos[permitidos.length - 1], { shouldValidate: true })
    }
    setValue('produto', null)
  }

  return (
    <Stack spacing={2}>
      <Stack direction={{ xs: 'column', md: 'row' }} spacing={2}>
        <Controller
          control={control}
          name="lojaId"
          render={({ field, fieldState }) => (
            <SeletorLoja
              label="Loja"
              sx={{ minWidth: 220 }}
              value={field.value ?? ''}
              onChange={trocarLoja}
              error={!!fieldState.error}
              helperText={fieldState.error?.message}
              disabled={desabilitado}
            />
          )}
        />
        <Controller
          control={control}
          name="canalAlvo"
          render={({ field, fieldState }) => (
            <TextField
              select
              label="Canal-alvo"
              sx={{ minWidth: 220 }}
              value={field.value ?? ''}
              onChange={field.onChange}
              error={!!fieldState.error}
              helperText={fieldState.error?.message ?? (lojaId ? undefined : 'Escolha a loja primeiro')}
              disabled={desabilitado || canais.length === 0}
            >
              {canais.map((c) => (
                <MenuItem key={c} value={c}>
                  {ROTULO_CANAL_ALVO[c]}
                </MenuItem>
              ))}
            </TextField>
          )}
        />
        <Controller
          control={control}
          name="redeSocial"
          render={({ field }) => (
            <TextField select label="Rede social" sx={{ minWidth: 160 }} {...field} disabled={desabilitado}>
              {(Object.keys(ROTULO_REDE) as RedeSocialCampanha[]).map((r) => (
                <MenuItem key={r} value={r}>
                  {ROTULO_REDE[r]}
                </MenuItem>
              ))}
            </TextField>
          )}
        />
        <Controller
          control={control}
          name="formato"
          render={({ field }) => (
            <TextField select label="Formato" sx={{ minWidth: 200 }} {...field} disabled={desabilitado}>
              {(Object.keys(ROTULO_FORMATO) as FormatoCampanha[]).map((f) => (
                <MenuItem key={f} value={f}>
                  {ROTULO_FORMATO[f]}
                </MenuItem>
              ))}
            </TextField>
          )}
        />
      </Stack>

      <div>
        <Typography variant="subtitle2">O que divulgar?</Typography>
        <Controller
          control={control}
          name="escolha"
          render={({ field }) => (
            <RadioGroup row {...field}>
              <FormControlLabel value="IA" control={<Radio />} label="Deixar a IA escolher" disabled={desabilitado} />
              <FormControlLabel value="PRODUTO" control={<Radio />} label="Um produto" disabled={desabilitado} />
              <FormControlLabel value="CATEGORIA" control={<Radio />} label="Uma categoria" disabled={desabilitado} />
            </RadioGroup>
          )}
        />
      </div>

      {/* Só um dos dois campos aparece, conforme a escolha acima */}
      {escolha === 'PRODUTO' && (
        <Controller
          control={control}
          name="produto"
          render={({ field, fieldState }) => (
            <SeletorProduto
              label="Produto (só os que têm saldo na loja)"
              value={field.value}
              onChange={field.onChange}
              lojaId={lojaId}
              soComSaldo
              error={!!fieldState.error}
              helperText={fieldState.error?.message}
              disabled={desabilitado || !lojaId}
            />
          )}
        />
      )}
      {escolha === 'CATEGORIA' && (
        <Controller
          control={control}
          name="categoriaId"
          render={({ field, fieldState }) => (
            <SeletorCategoria
              label="Categoria (a IA escolhe o produto dentro dela)"
              value={field.value ?? ''}
              onChange={(id) => field.onChange(id === '' ? undefined : id)}
              error={!!fieldState.error}
              helperText={fieldState.error?.message}
              disabled={desabilitado}
              fullWidth
            />
          )}
        />
      )}
    </Stack>
  )
}

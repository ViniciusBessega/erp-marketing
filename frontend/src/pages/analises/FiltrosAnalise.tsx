import { MenuItem, Stack, TextField } from '@mui/material'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'
import { SeletorLoja } from '../../components/SeletorLoja'
import type { FiltroAnalise } from '../../types/analise'
import { ROTULO_CANAL, type CanalVenda } from '../../types/venda'

interface Props {
  valor: FiltroAnalise
  onChange: (novo: FiltroAnalise) => void
  mostrarCanal?: boolean
}

/**
 * Barra de filtros das análises. É um componente "controlado": não guarda estado próprio. Recebe o filtro atual
 * pela prop "valor" e avisa o pai pela prop "onChange", que decide o que fazer (normalmente, guardar no estado).
 */
export function FiltrosAnalise({ valor, onChange, mostrarCanal = true }: Props) {
  // Copia o filtro trocando só um campo: { ...valor } espalha os campos antigos e o segundo sobrescreve um
  function alterar<K extends keyof FiltroAnalise>(campo: K, novo: FiltroAnalise[K]) {
    onChange({ ...valor, [campo]: novo })
  }

  return (
    <Stack direction="row" spacing={2} sx={{ flexWrap: 'wrap', rowGap: 2 }}>
      <DatePicker
        label="De"
        value={valor.dataInicio}
        onChange={(data) => alterar('dataInicio', data)}
        slotProps={{ textField: { size: 'small', sx: { width: 160 } }, field: { clearable: true } }}
      />
      <DatePicker
        label="Até"
        value={valor.dataFim}
        onChange={(data) => alterar('dataFim', data)}
        slotProps={{ textField: { size: 'small', sx: { width: 160 } }, field: { clearable: true } }}
      />
      <SeletorLoja
        label="Loja"
        size="small"
        sx={{ minWidth: 200 }}
        rotuloVazio="Todas"
        value={valor.lojaId}
        onChange={(lojaId) => alterar('lojaId', lojaId)}
      />
      {mostrarCanal && (
        <TextField
          select
          label="Canal"
          size="small"
          sx={{ minWidth: 140 }}
          value={valor.canal}
          onChange={(e) => alterar('canal', e.target.value as CanalVenda | '')}
        >
          <MenuItem value="">Todos</MenuItem>
          <MenuItem value="BALCAO">{ROTULO_CANAL.BALCAO}</MenuItem>
          <MenuItem value="ONLINE">{ROTULO_CANAL.ONLINE}</MenuItem>
        </TextField>
      )}
    </Stack>
  )
}

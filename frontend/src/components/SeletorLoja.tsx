import { MenuItem, TextField, type TextFieldProps } from '@mui/material'
import { useLojasOpcoes } from '../hooks/useLojasOpcoes'

type Props = Omit<TextFieldProps, 'value' | 'onChange' | 'select'> & {
  value: number | ''
  onChange: (lojaId: number | '') => void
  rotuloVazio?: string
}

/** Select das lojas ativas que o usuário pode usar (o Operador só vê as dele). */
export function SeletorLoja({ value, onChange, rotuloVazio, ...resto }: Props) {
  const { data: lojas = [] } = useLojasOpcoes()
  return (
    <TextField
      {...resto}
      select
      value={value}
      onChange={(e) => onChange(e.target.value === '' ? '' : Number(e.target.value))}
    >
      {rotuloVazio !== undefined && <MenuItem value="">{rotuloVazio}</MenuItem>}
      {lojas.map((l) => (
        <MenuItem key={l.id} value={l.id}>
          {l.nome}
        </MenuItem>
      ))}
    </TextField>
  )
}

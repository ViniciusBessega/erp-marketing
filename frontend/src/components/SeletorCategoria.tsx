import { MenuItem, TextField, type TextFieldProps } from '@mui/material'
import { listarCategorias, useArvoreCategorias } from '../hooks/useArvoreCategorias'

type Props = Omit<TextFieldProps, 'value' | 'onChange' | 'select'> & {
  /** Id da categoria escolhida, ou '' para nenhuma */
  value: number | ''
  onChange: (categoriaId: number | '') => void
  /** true: só categorias folha e ativas (as únicas que recebem produtos, RN08) */
  somenteFolhas?: boolean
  /** Texto da opção vazia; se omitido, não há opção vazia */
  rotuloVazio?: string
}

/**
 * Select de categorias mostrando o caminho completo ("Roupas › Feminino › Vestidos").
 * É um componente "controlado": quem usa guarda o valor e recebe as mudanças por onChange.
 */
export function SeletorCategoria({ value, onChange, somenteFolhas = false, rotuloVazio, ...resto }: Props) {
  const { data: arvore = [] } = useArvoreCategorias()
  // Com somenteFolhas, a categoria já escolhida continua na lista mesmo se tiver sido desativada depois
  const opcoes = listarCategorias(arvore).filter(
    (c) => !somenteFolhas || (c.folha && (c.ativo || c.id === value)),
  )

  return (
    <TextField
      {...resto}
      select
      value={value}
      onChange={(e) => onChange(e.target.value === '' ? '' : Number(e.target.value))}
    >
      {rotuloVazio !== undefined && <MenuItem value="">{rotuloVazio}</MenuItem>}
      {opcoes.map((c) => (
        <MenuItem key={c.id} value={c.id} sx={{ color: c.ativo ? undefined : 'text.disabled' }}>
          {c.caminho}
          {!c.ativo && ' (inativa)'}
        </MenuItem>
      ))}
    </TextField>
  )
}

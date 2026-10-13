import { TextField, type TextFieldProps } from '@mui/material'
import { Controller, type Control, type FieldValues, type Path } from 'react-hook-form'

// Props = as do TextField do MUI + o "control" e o "name" do React Hook Form.
// O <T> (generic) faz o TypeScript conferir que "name" é um campo que existe no formulário.
type Props<T extends FieldValues> = Omit<TextFieldProps, 'name'> & {
  control: Control<T>
  name: Path<T>
}

/**
 * Liga um TextField do MUI ao React Hook Form e mostra a mensagem de erro do Zod abaixo do campo.
 * O <Controller> faz a ponte: entrega ao TextField o valor atual (field.value) e a função
 * que avisa o formulário quando o usuário digita (field.onChange).
 */
export function CampoTexto<T extends FieldValues>({ control, name, type, ...resto }: Props<T>) {
  return (
    <Controller
      control={control}
      name={name}
      render={({ field, fieldState }) => (
        <TextField
          {...resto}
          type={type}
          name={field.name}
          inputRef={field.ref}
          value={field.value ?? ''}
          onBlur={field.onBlur}
          onChange={(e) => {
            // Campos numéricos: o input devolve texto, o formulário guarda número
            const valor = e.target.value
            field.onChange(type === 'number' ? (valor === '' ? undefined : Number(valor)) : valor)
          }}
          error={!!fieldState.error}
          helperText={fieldState.error?.message ?? resto.helperText}
          fullWidth
        />
      )}
    />
  )
}

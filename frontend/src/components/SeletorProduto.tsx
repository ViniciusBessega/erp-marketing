import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Autocomplete, TextField } from '@mui/material'
import { listarProdutos } from '../api/produtos'
import { useValorAtrasado } from '../hooks/useValorAtrasado'
import type { ProdutoResumo } from '../types/catalogo'

interface Props {
  value: ProdutoResumo | null
  onChange: (produto: ProdutoResumo | null) => void
  /** Com loja: mostra o saldo nela e, se "soComSaldo", só lista os produtos com saldo lá */
  lojaId?: number
  soComSaldo?: boolean
  label?: string
  error?: boolean
  helperText?: string
  size?: 'small' | 'medium'
  sx?: object
  disabled?: boolean
}

/** Campo de busca de produto ativo pelo nome, usando a listagem de produtos do back. */
export function SeletorProduto({
  value,
  onChange,
  lojaId,
  soComSaldo,
  label = 'Produto',
  error,
  helperText,
  size,
  sx,
  disabled,
}: Props) {
  const [texto, setTexto] = useState('')
  const nome = useValorAtrasado(texto)
  const filtro = {
    nome: nome || undefined,
    ativo: true,
    lojaId,
    estoque: lojaId && soComSaldo ? ('COM_SALDO' as const) : undefined,
    page: 0,
    size: 20,
  }
  const { data, isFetching } = useQuery({
    queryKey: ['produtos', filtro],
    queryFn: () => listarProdutos(filtro),
    placeholderData: keepPreviousData,
  })

  return (
    <Autocomplete
      value={value}
      onChange={(_, escolhido) => onChange(escolhido)}
      onInputChange={(_, digitado, motivo) => {
        // Ao escolher uma opção o campo passa a mostrar o nome dela; não é preciso buscar por esse texto
        if (motivo === 'input' || motivo === 'clear') setTexto(digitado)
      }}
      options={data?.content ?? []}
      filterOptions={(x) => x}
      getOptionLabel={(p) => (lojaId ? `${p.nome} (saldo: ${p.saldo})` : p.nome)}
      isOptionEqualToValue={(a, b) => a.id === b.id}
      loading={isFetching}
      noOptionsText={soComSaldo ? 'Nenhum produto com saldo nesta loja' : 'Nenhum produto encontrado'}
      loadingText="Buscando..."
      size={size}
      sx={sx}
      disabled={disabled}
      renderInput={(params) => <TextField {...params} label={label} error={error} helperText={helperText} />}
    />
  )
}

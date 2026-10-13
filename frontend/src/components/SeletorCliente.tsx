import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { Autocomplete, TextField } from '@mui/material'
import { buscarClientesOpcoes } from '../api/clientes'
import { useValorAtrasado } from '../hooks/useValorAtrasado'
import { formatarDocumento, type ClienteOpcao, type TipoPessoa } from '../types/cliente'

interface Props {
  value: ClienteOpcao | null
  onChange: (cliente: ClienteOpcao | null) => void
  /** Só pessoas físicas ou só empresas; sem valor = todos */
  tipoPessoa?: TipoPessoa
  label?: string
  helperText?: string
  size?: 'small' | 'medium'
  sx?: object
}

/** Rótulo da opção: "Nome (CPF)" ou "Razão social – Nome fantasia (CNPJ)". */
function rotulo(c: ClienteOpcao) {
  const nome = c.nomeFantasia ? `${c.nome} – ${c.nomeFantasia}` : c.nome
  const documento = formatarDocumento(c)
  return documento ? `${nome} (${documento})` : nome
}

/**
 * Campo de busca de cliente por nome, razão social, nome fantasia, CPF ou CNPJ, com as opções vindas do servidor
 * conforme o usuário digita. Guarda o objeto inteiro do cliente, para mostrar o escolhido sem nova consulta.
 */
export function SeletorCliente({ value, onChange, tipoPessoa, label = 'Cliente', helperText, size, sx }: Props) {
  // "texto" é o que está digitado no campo; a busca só dispara 300 ms depois de parar de digitar
  const [texto, setTexto] = useState('')
  const busca = useValorAtrasado(texto)
  // O tipo entra na queryKey: ao trocar Pessoa/Empresa, o TanStack Query faz uma nova busca
  const { data: opcoes = [], isFetching } = useQuery({
    queryKey: ['clientes', 'opcoes', busca, tipoPessoa],
    queryFn: () => buscarClientesOpcoes(busca, tipoPessoa),
  })

  return (
    <Autocomplete
      value={value}
      onChange={(_, escolhido) => onChange(escolhido)}
      onInputChange={(_, digitado, motivo) => {
        // Ao escolher uma opção o campo passa a mostrar o nome dela; não é preciso buscar por esse texto
        if (motivo === 'input' || motivo === 'clear') setTexto(digitado)
      }}
      options={opcoes}
      // O filtro é feito no servidor; sem isto o Autocomplete filtraria de novo pelo rótulo
      filterOptions={(x) => x}
      getOptionLabel={rotulo}
      isOptionEqualToValue={(a, b) => a.id === b.id}
      loading={isFetching}
      noOptionsText={tipoPessoa === 'JURIDICA' ? 'Nenhuma empresa encontrada' : 'Nenhum cliente encontrado'}
      loadingText="Buscando..."
      size={size}
      sx={sx}
      renderInput={(params) => <TextField {...params} label={label} helperText={helperText} />}
    />
  )
}

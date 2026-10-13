import { useEffect, useMemo } from 'react'
import { useQuery } from '@tanstack/react-query'
import { buscarLogo } from '../api/empresa'

/**
 * Baixa o logo (com o token, via Axios) e devolve uma URL local "blob:..." para usar no <img src>.
 * Só busca quando a empresa tem logo (enabled).
 */
export function useLogoUrl(possuiLogo: boolean) {
  const { data: blob } = useQuery({
    queryKey: ['empresa', 'logo'],
    queryFn: buscarLogo,
    enabled: possuiLogo,
  })

  // useMemo: só cria uma nova URL quando o blob muda (e não a cada redesenho)
  const url = useMemo(() => (possuiLogo && blob ? URL.createObjectURL(blob) : null), [possuiLogo, blob])

  // A função devolvida pelo useEffect é a "limpeza": roda quando a URL muda ou o componente sai da tela,
  // liberando a memória da URL anterior.
  useEffect(() => {
    return () => {
      if (url) URL.revokeObjectURL(url)
    }
  }, [url])

  return url
}

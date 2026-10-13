import { useEffect, useMemo } from 'react'
import { useQuery, type QueryKey } from '@tanstack/react-query'

/**
 * Baixa um arquivo protegido por token (via Axios) e devolve uma URL local "blob:..." para usar no <img src>.
 * Usado pelo logo da empresa e pelas imagens dos produtos. Só busca quando "habilitado" for true.
 */
export function useBlobUrl(queryKey: QueryKey, buscar: () => Promise<Blob>, habilitado = true) {
  const { data: blob } = useQuery({ queryKey, queryFn: buscar, enabled: habilitado })

  // useMemo: só cria uma nova URL quando o blob muda (e não a cada redesenho)
  const url = useMemo(() => (habilitado && blob ? URL.createObjectURL(blob) : null), [habilitado, blob])

  // A função devolvida pelo useEffect é a "limpeza": roda quando a URL muda ou o componente sai da tela,
  // liberando a memória da URL anterior.
  useEffect(() => {
    return () => {
      if (url) URL.revokeObjectURL(url)
    }
  }, [url])

  return url
}

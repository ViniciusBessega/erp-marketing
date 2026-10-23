import { useEffect, useMemo } from 'react'
import { keepPreviousData, useQuery, type QueryKey } from '@tanstack/react-query'

/**
 * Baixa um arquivo protegido por token (via Axios) e devolve uma URL local "blob:..." para usar no <img src>.
 * Usado pelo logo da empresa e pelas imagens dos produtos e das campanhas. Só busca quando "habilitado" for true.
 * Com "manterAnterior", a imagem anterior continua na tela enquanto a nova carrega (ex.: prévia que muda com
 * um controle deslizante), em vez de sumir e voltar.
 */
export function useBlobUrl(queryKey: QueryKey, buscar: () => Promise<Blob>, habilitado = true, manterAnterior = false) {
  const { data: blob } = useQuery({
    queryKey,
    queryFn: buscar,
    enabled: habilitado,
    placeholderData: manterAnterior ? keepPreviousData : undefined,
  })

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

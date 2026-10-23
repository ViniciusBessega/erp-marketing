import { Box, Skeleton } from '@mui/material'
import { buscarImagemGeracao } from '../../api/campanhas'
import { useBlobUrl } from '../../hooks/useBlobUrl'

interface Props {
  campanhaId: number
  geracaoId: number
  /** Largura máxima em pixels na tela (a imagem real continua com o tamanho original) */
  larguraMaxima: number
  /**
   * Muda quando o logo é ajustado (a imagem da versão é refeita): entra na queryKey, então a imagem nova é
   * baixada sozinha
   */
  versao?: string
  /** Proporção do formato, para o espaço reservado enquanto a imagem carrega não "pular" */
  stories: boolean
}

/**
 * Mostra a imagem de uma versão gerada. A rota da imagem exige o token, e o <img src="..."> do navegador não manda
 * o token; por isso a imagem é baixada pelo Axios (que manda) e vira uma URL local "blob:" com o hook useBlobUrl.
 */
export function ImagemGeracao({ campanhaId, geracaoId, larguraMaxima, stories, versao = '' }: Props) {
  // A queryKey identifica a imagem no cache do TanStack Query: a mesma versão não é baixada duas vezes
  const url = useBlobUrl(['geracao-imagem', geracaoId, versao], () => buscarImagemGeracao(campanhaId, geracaoId))
  const altura = stories ? (larguraMaxima * 16) / 9 : larguraMaxima

  if (!url) return <Skeleton variant="rectangular" width={larguraMaxima} height={altura} />
  return (
    <Box
      component="img"
      src={url}
      alt="Imagem gerada pela IA externa"
      sx={{ width: '100%', maxWidth: larguraMaxima, borderRadius: 1, border: 1, borderColor: 'divider' }}
    />
  )
}

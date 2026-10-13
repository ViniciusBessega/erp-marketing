import { Box } from '@mui/material'
import ImageNotSupportedIcon from '@mui/icons-material/ImageNotSupported'
import { buscarMiniaturaProduto } from '../api/produtos'
import { useBlobUrl } from '../hooks/useBlobUrl'

interface Props {
  produtoId: number
  /** Id da imagem principal; null = produto sem imagem (mostra um ícone no lugar) */
  imagemId: number | null
  /** Lado do quadrado, em pixels */
  tamanho?: number
}

/**
 * Foto pequena do produto, para reconhecê-lo nas listas.
 * Pede a miniatura gerada pelo back (até 96 px), e não a foto original, que pode ter até 5 MB.
 */
export function MiniaturaProduto({ produtoId, imagemId, tamanho = 40 }: Props) {
  // Com imagemId nulo o hook não faz requisição (terceiro argumento = habilitado)
  const url = useBlobUrl(
    ['miniatura-produto', imagemId],
    () => buscarMiniaturaProduto(produtoId, imagemId!),
    imagemId !== null,
  )

  return (
    <Box
      sx={{
        width: tamanho,
        height: tamanho,
        flexShrink: 0, // não deixa a miniatura encolher quando o nome do produto é comprido
        borderRadius: 1,
        overflow: 'hidden',
        bgcolor: 'grey.100',
        display: 'grid',
        placeItems: 'center',
      }}
    >
      {url ? (
        <img src={url} alt="" style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
      ) : (
        <ImageNotSupportedIcon fontSize="small" sx={{ color: 'grey.400' }} />
      )}
    </Box>
  )
}

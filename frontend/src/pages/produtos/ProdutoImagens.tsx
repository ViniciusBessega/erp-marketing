import { useState, type ChangeEvent } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { Box, Button, IconButton, Stack, Tooltip, Typography } from '@mui/material'
import UploadIcon from '@mui/icons-material/Upload'
import StarIcon from '@mui/icons-material/Star'
import StarBorderIcon from '@mui/icons-material/StarBorder'
import DeleteIcon from '@mui/icons-material/Delete'
import { mensagemDeErro } from '../../api/erros'
import {
  buscarImagemProduto,
  definirImagemPrincipal,
  enviarImagemProduto,
  excluirImagemProduto,
} from '../../api/produtos'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { useBlobUrl } from '../../hooks/useBlobUrl'
import { MAXIMO_IMAGENS, type ProdutoImagem } from '../../types/catalogo'

const TAMANHO_MAXIMO = 5 * 1024 * 1024

interface Props {
  produtoId: number
  imagens: ProdutoImagem[]
  podeEditar: boolean
}

/** RF19: galeria de imagens do produto (até 10), com uma principal (usada nas campanhas). */
export function ProdutoImagens({ produtoId, imagens, podeEditar }: Props) {
  const queryClient = useQueryClient()
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  // Depois de qualquer alteração, recarrega o produto (que traz a lista de imagens)
  const recarregar = () => queryClient.invalidateQueries({ queryKey: ['produto', produtoId] })
  const falha = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })

  const enviar = useMutation({
    mutationFn: (arquivo: File) => enviarImagemProduto(produtoId, arquivo),
    onSuccess: recarregar,
    onError: falha,
  })
  const principal = useMutation({
    mutationFn: (imagemId: number) => definirImagemPrincipal(produtoId, imagemId),
    onSuccess: recarregar,
    onError: falha,
  })
  const excluir = useMutation({
    mutationFn: (imagemId: number) => excluirImagemProduto(produtoId, imagemId),
    onSuccess: recarregar,
    onError: falha,
  })

  function escolherArquivo(evento: ChangeEvent<HTMLInputElement>) {
    const arquivo = evento.target.files?.[0]
    evento.target.value = ''
    if (!arquivo) return
    if (arquivo.size > TAMANHO_MAXIMO) {
      setMensagem({ tipo: 'error', texto: 'A imagem deve ter no máximo 5 MB.' })
      return
    }
    enviar.mutate(arquivo)
  }

  const cheio = imagens.length >= MAXIMO_IMAGENS

  return (
    <Box>
      <Stack direction="row" sx={{ alignItems: 'center', justifyContent: 'space-between', mb: 1 }}>
        <Typography variant="h6">
          Imagens ({imagens.length}/{MAXIMO_IMAGENS})
        </Typography>
        {podeEditar && (
          <Button variant="outlined" component="label" startIcon={<UploadIcon />} disabled={cheio || enviar.isPending}>
            Enviar imagem
            <input hidden type="file" accept="image/png,image/jpeg,image/webp" onChange={escolherArquivo} />
          </Button>
        )}
      </Stack>
      <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
        {cheio
          ? 'Limite de 10 imagens atingido. Exclua uma para enviar outra.'
          : 'PNG, JPEG ou WebP, até 5 MB. A imagem principal (estrela) é a usada nas campanhas.'}
      </Typography>

      {imagens.length === 0 ? (
        <Typography color="text.secondary">
          Nenhuma imagem. Sem imagem principal, as campanhas deste produto geram só a legenda.
        </Typography>
      ) : (
        <Stack direction="row" sx={{ flexWrap: 'wrap', gap: 2 }}>
          {imagens.map((imagem) => (
            <Miniatura
              key={imagem.id}
              produtoId={produtoId}
              imagem={imagem}
              podeEditar={podeEditar}
              aoMarcarPrincipal={() => principal.mutate(imagem.id)}
              aoExcluir={() => {
                if (window.confirm('Excluir esta imagem?')) excluir.mutate(imagem.id)
              }}
            />
          ))}
        </Stack>
      )}
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Box>
  )
}

interface PropsMiniatura {
  produtoId: number
  imagem: ProdutoImagem
  podeEditar: boolean
  aoMarcarPrincipal: () => void
  aoExcluir: () => void
}

/**
 * Uma imagem da galeria. Cada miniatura é um componente próprio porque cada uma chama o hook useBlobUrl:
 * hooks não podem ser chamados dentro de um .map(), só no corpo de um componente.
 */
function Miniatura({ produtoId, imagem, podeEditar, aoMarcarPrincipal, aoExcluir }: PropsMiniatura) {
  // A chave não começa com ['produto', id]: assim recarregar o produto não baixa de novo todas as imagens
  const url = useBlobUrl(['imagem-produto', imagem.id], () => buscarImagemProduto(produtoId, imagem.id))
  return (
    <Box
      sx={{
        width: 150,
        border: 2,
        borderColor: imagem.principal ? 'primary.main' : 'divider',
        borderRadius: 1,
        overflow: 'hidden',
      }}
    >
      <Box sx={{ height: 130, display: 'grid', placeItems: 'center', bgcolor: 'grey.50' }}>
        {url && <img src={url} alt="" style={{ maxWidth: '100%', maxHeight: '100%' }} />}
      </Box>
      <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', px: 0.5 }}>
        <Tooltip title={imagem.principal ? 'Imagem principal' : 'Tornar principal'}>
          {/* span: o Tooltip precisa de um elemento ativo mesmo quando o botão está desabilitado */}
          <span>
            <IconButton size="small" disabled={!podeEditar || imagem.principal} onClick={aoMarcarPrincipal}>
              {imagem.principal ? <StarIcon color="warning" /> : <StarBorderIcon />}
            </IconButton>
          </span>
        </Tooltip>
        {podeEditar && (
          <Tooltip title="Excluir">
            <IconButton size="small" onClick={aoExcluir}>
              <DeleteIcon fontSize="small" />
            </IconButton>
          </Tooltip>
        )}
      </Stack>
    </Box>
  )
}

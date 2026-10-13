import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { RichTreeView } from '@mui/x-tree-view/RichTreeView'
import { Alert, Box, Button, CircularProgress, Divider, Paper, Stack, Typography } from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import EditIcon from '@mui/icons-material/Edit'
import DeleteIcon from '@mui/icons-material/Delete'
import BlockIcon from '@mui/icons-material/Block'
import CheckCircleIcon from '@mui/icons-material/CheckCircle'
import {
  alterarSituacaoCategoria,
  criarCategoria,
  excluirCategoria,
  renomearCategoria,
} from '../api/categorias'
import { mensagemDeErro } from '../api/erros'
import { Mensagem, type TextoMensagem } from '../components/Mensagem'
import { NomeDialog } from '../components/NomeDialog'
import { listarCategorias, useArvoreCategorias } from '../hooks/useArvoreCategorias'
import type { CategoriaNo } from '../types/catalogo'

/** Qual diálogo está aberto: criar raiz, criar subcategoria ou renomear. */
type Dialogo = { tipo: 'raiz' } | { tipo: 'sub'; pai: CategoriaNo } | { tipo: 'renomear'; categoria: CategoriaNo }

/** RF16, RF17: categorias em árvore com até 3 níveis. */
export function CategoriasPage() {
  const queryClient = useQueryClient()
  const { data: arvore = [], isLoading } = useArvoreCategorias()
  const [selecionadaId, setSelecionadaId] = useState<string | null>(null)
  const [dialogo, setDialogo] = useState<Dialogo | null>(null)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  // A categoria selecionada é procurada na árvore a cada redesenho: assim ela reflete os dados mais novos
  const todas = listarCategorias(arvore)
  const selecionada = todas.find((c) => String(c.id) === selecionadaId) ?? null

  function aposAlterar(texto: string) {
    // Recarrega a árvore (e os seletores de categoria das outras telas, que usam a mesma queryKey)
    queryClient.invalidateQueries({ queryKey: ['categorias'] })
    setDialogo(null)
    setMensagem({ tipo: 'success', texto })
  }
  const mostrarErro = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })

  const salvarNome = useMutation({
    mutationFn: async (nome: string) => {
      if (dialogo?.tipo === 'renomear') return renomearCategoria(dialogo.categoria.id, nome)
      return criarCategoria(nome, dialogo?.tipo === 'sub' ? dialogo.pai.id : null)
    },
    onSuccess: (categoria) => {
      aposAlterar(dialogo?.tipo === 'renomear' ? 'Categoria renomeada.' : 'Categoria criada.')
      setSelecionadaId(String(categoria.id))
    },
    onError: mostrarErro,
  })

  const alterarSituacao = useMutation({
    mutationFn: (c: CategoriaNo) => alterarSituacaoCategoria(c.id, !c.ativo),
    onSuccess: (c) => aposAlterar(c.ativo ? 'Categoria ativada.' : 'Categoria desativada.'),
    onError: mostrarErro,
  })

  const excluir = useMutation({
    mutationFn: (c: CategoriaNo) => excluirCategoria(c.id),
    onSuccess: () => {
      setSelecionadaId(null)
      aposAlterar('Categoria excluída.')
    },
    onError: mostrarErro,
  })

  if (isLoading) return <CircularProgress />

  // Por que não dá para criar subcategoria (null = pode)
  const bloqueioSub = !selecionada
    ? null
    : selecionada.nivel >= 3
      ? 'Esta categoria já está no 3º nível, o último permitido.'
      : selecionada.quantidadeProdutos > 0
        ? 'Esta categoria tem produtos; só categorias sem produtos podem ganhar subcategorias.'
        : !selecionada.ativo
          ? 'Ative a categoria antes de criar subcategorias.'
          : null

  return (
    <Paper sx={{ p: 3 }}>
      <Stack direction="row" sx={{ mb: 2, justifyContent: 'space-between', alignItems: 'center' }}>
        <Typography variant="h5">Categorias</Typography>
        <Button variant="contained" startIcon={<AddIcon />} onClick={() => setDialogo({ tipo: 'raiz' })}>
          Nova categoria principal
        </Button>
      </Stack>

      <Stack direction="row" spacing={3} sx={{ alignItems: 'flex-start' }}>
        {/* ---------- Árvore (RF17) ---------- */}
        <Box sx={{ flex: 1, minHeight: 300, border: 1, borderColor: 'divider', borderRadius: 1, p: 1 }}>
          {arvore.length === 0 ? (
            <Typography color="text.secondary" sx={{ p: 2 }}>
              Nenhuma categoria cadastrada. Comece pela categoria principal (ex.: Roupas).
            </Typography>
          ) : (
            // RichTreeView desenha a árvore a partir dos dados; as funções get... dizem onde estão
            // o id, o texto e os filhos de cada item. A árvore só é montada depois que os dados chegam,
            // por isso defaultExpandedItems já abre todos os níveis.
            <RichTreeView
              items={arvore}
              getItemId={(c) => String(c.id)}
              getItemLabel={(c) =>
                `${c.nome}${c.ativo ? '' : ' (inativa)'}${c.quantidadeProdutos ? ` — ${c.quantidadeProdutos} produto(s)` : ''}`
              }
              getItemChildren={(c) => c.filhos}
              defaultExpandedItems={todas.map((c) => String(c.id))}
              selectedItems={selecionadaId}
              onSelectedItemsChange={(_, id) => setSelecionadaId(id)}
            />
          )}
        </Box>

        {/* ---------- Ações da categoria selecionada ---------- */}
        <Box sx={{ width: 340 }}>
          {!selecionada ? (
            <Typography color="text.secondary">Clique numa categoria para ver as opções.</Typography>
          ) : (
            <Stack spacing={1.5}>
              <Typography variant="h6">{selecionada.nome}</Typography>
              <Typography variant="body2" color="text.secondary">
                {selecionada.caminho}
                <br />
                Nível {selecionada.nivel} · {selecionada.ativo ? 'ativa' : 'inativa'} ·{' '}
                {selecionada.folha ? 'recebe produtos' : 'tem subcategorias'}
              </Typography>
              <Divider />
              <Button
                startIcon={<EditIcon />}
                onClick={() => setDialogo({ tipo: 'renomear', categoria: selecionada })}
              >
                Renomear
              </Button>
              <Button
                startIcon={<AddIcon />}
                disabled={bloqueioSub !== null}
                onClick={() => setDialogo({ tipo: 'sub', pai: selecionada })}
              >
                Criar subcategoria
              </Button>
              {bloqueioSub && <Alert severity="info">{bloqueioSub}</Alert>}
              <Button
                startIcon={selecionada.ativo ? <BlockIcon /> : <CheckCircleIcon />}
                color={selecionada.ativo ? 'warning' : 'success'}
                onClick={() => alterarSituacao.mutate(selecionada)}
              >
                {selecionada.ativo ? 'Desativar' : 'Ativar'}
              </Button>
              <Button
                startIcon={<DeleteIcon />}
                color="error"
                onClick={() => {
                  // window.confirm: caixa de confirmação nativa do navegador, simples e suficiente aqui
                  if (window.confirm(`Excluir a categoria "${selecionada.nome}"?`)) excluir.mutate(selecionada)
                }}
              >
                Excluir
              </Button>
              <Typography variant="caption" color="text.secondary">
                Só é possível excluir categorias sem subcategorias e sem produtos. Nos demais casos, desative.
              </Typography>
            </Stack>
          )}
        </Box>
      </Stack>

      <NomeDialog
        aberto={dialogo !== null}
        titulo={
          dialogo?.tipo === 'renomear'
            ? 'Renomear categoria'
            : dialogo?.tipo === 'sub'
              ? `Nova subcategoria de "${dialogo.pai.nome}"`
              : 'Nova categoria principal'
        }
        rotulo="Nome da categoria"
        valorInicial={dialogo?.tipo === 'renomear' ? dialogo.categoria.nome : ''}
        salvando={salvarNome.isPending}
        aoFechar={() => setDialogo(null)}
        aoConfirmar={(nome) => salvarNome.mutate(nome)}
      />
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

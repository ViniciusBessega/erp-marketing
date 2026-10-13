import { useState, type ReactNode } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, Button, CircularProgress, Grid, Paper, Stack, Typography } from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import { mensagemDeErro } from '../../api/erros'
import { buscarImportacao, descartarImportacao } from '../../api/importacoes'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { ROTULO_TIPO_IMPORTACAO } from '../../types/importacao'
import { formatarDataHora } from '../../utils/formato'
import { ChipStatusImportacao } from './ChipStatusImportacao'
import { TabelaErros } from './TabelaErros'

function Dado({ rotulo, children }: { rotulo: string; children: ReactNode }) {
  return (
    <Grid size={{ xs: 12, sm: 6, md: 4 }}>
      <Typography variant="caption" color="text.secondary">
        {rotulo}
      </Typography>
      <Typography>{children}</Typography>
    </Grid>
  )
}

/** Detalhe de uma importação do histórico, com o relatório de erros por linha (RF36). */
export function ImportacaoPage() {
  // useParams lê o ":id" da rota /importacoes/:id
  const id = Number(useParams().id)
  const queryClient = useQueryClient()
  const [confirmando, setConfirmando] = useState(false)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  const { data: importacao, isLoading, error } = useQuery({
    queryKey: ['importacao', id],
    queryFn: () => buscarImportacao(id),
  })

  const descartar = useMutation({
    mutationFn: () => descartarImportacao(id),
    onSuccess: (salva) => {
      // Põe a resposta direto no cache (a tela redesenha na hora) e marca a lista do histórico como desatualizada
      queryClient.setQueryData(['importacao', id], salva)
      queryClient.invalidateQueries({ queryKey: ['importacoes'] })
      setConfirmando(false)
      setMensagem({ tipo: 'success', texto: 'Importação descartada.' })
    },
    onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
  })

  if (isLoading) {
    return <CircularProgress />
  }
  if (error || !importacao) {
    return <Alert severity="error">{mensagemDeErro(error)}</Alert>
  }

  return (
    <Paper sx={{ p: 3 }}>
      <Button component={RouterLink} to="/importacoes" startIcon={<ArrowBackIcon />} sx={{ mb: 1 }}>
        Importações
      </Button>
      <Stack direction="row" spacing={2} sx={{ mb: 2, alignItems: 'center' }}>
        <Typography variant="h5">Importação nº {importacao.id}</Typography>
        <ChipStatusImportacao status={importacao.status} />
      </Stack>

      <Grid container spacing={2} sx={{ mb: 3 }}>
        <Dado rotulo="Tipo">{ROTULO_TIPO_IMPORTACAO[importacao.tipo]}</Dado>
        <Dado rotulo="Arquivo">{importacao.arquivoNome}</Dado>
        <Dado rotulo="Data">{formatarDataHora(importacao.criadaEm)}</Dado>
        <Dado rotulo="Usuário">{importacao.usuarioNome}</Dado>
        <Dado rotulo="Linhas">{importacao.totalLinhas}</Dado>
        <Dado rotulo="Linhas com erro">{importacao.linhasComErro}</Dado>
      </Grid>

      {importacao.status === 'VALIDADA' && (
        <Alert
          severity="warning"
          sx={{ mb: 2 }}
          action={
            <Button color="inherit" size="small" onClick={() => setConfirmando(true)}>
              Descartar
            </Button>
          }
        >
          Esta importação foi validada mas não confirmada: nada foi gravado. Para importar, use "Nova importação" e
          envie o arquivo de novo.
        </Alert>
      )}

      {importacao.erros.length > 0 ? (
        <TabelaErros erros={importacao.erros} />
      ) : (
        <Typography color="text.secondary">Nenhum erro encontrado no arquivo.</Typography>
      )}

      <ConfirmacaoDialog
        aberto={confirmando}
        titulo="Descartar importação?"
        rotuloConfirmar="Descartar"
        processando={descartar.isPending}
        aoConfirmar={() => descartar.mutate()}
        aoFechar={() => setConfirmando(false)}
      >
        A validação fica no histórico como descartada e não poderá mais ser confirmada.
      </ConfirmacaoDialog>
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

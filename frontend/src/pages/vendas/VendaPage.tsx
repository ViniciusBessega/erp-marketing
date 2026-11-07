import { useState, type ReactNode } from 'react'
import { Link as RouterLink, useLocation, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  Alert,
  Button,
  Chip,
  CircularProgress,
  Grid,
  Link,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import AddIcon from '@mui/icons-material/Add'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import { mensagemDeErro } from '../../api/erros'
import { buscarVenda, cancelarVenda } from '../../api/vendas'
import { useAuth } from '../../auth/useAuth'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { ROTULO_CANAL, ROTULO_FORMA_PAGAMENTO } from '../../types/venda'
import { invalidarVendasEEstoque } from '../../utils/cache'
import { formatarDataHora, formatarMoeda } from '../../utils/formato'

function Dado({ rotulo, children }: { rotulo: string; children: ReactNode }) {
  return (
    <Grid size={{ xs: 12, sm: 6, md: 4 }}>
      <Typography variant="caption" color="text.secondary">
        {rotulo}
      </Typography>
      <Typography component="div">{children}</Typography>
    </Grid>
  )
}

/** RF31–RF33: detalhe da venda, com os itens e o cancelamento (só Administrador). */
export function VendaPage() {
  const vendaId = Number(useParams().id)
  const { ehAdministrador } = useAuth()
  const queryClient = useQueryClient()
  // useLocation().state traz o que a tela anterior mandou ao navegar (aqui, o aviso "venda registrada")
  const avisoDaTelaAnterior = (useLocation().state as { mensagem?: string } | null)?.mensagem
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(
    avisoDaTelaAnterior ? { tipo: 'success', texto: avisoDaTelaAnterior } : null,
  )
  const [confirmando, setConfirmando] = useState(false)

  const { data: venda, isLoading, error } = useQuery({
    queryKey: ['venda', vendaId],
    queryFn: () => buscarVenda(vendaId),
  })

  const cancelar = useMutation({
    mutationFn: () => cancelarVenda(vendaId),
    onSuccess: (salva) => {
      queryClient.setQueryData(['venda', salva.id], salva)
      invalidarVendasEEstoque(queryClient)
      setConfirmando(false)
      setMensagem({ tipo: 'success', texto: 'Venda cancelada. O estoque foi devolvido.' })
    },
    onError: (erro) => {
      setConfirmando(false)
      setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })
    },
  })

  if (isLoading) return <CircularProgress />
  if (error || !venda) return <Alert severity="error">{mensagemDeErro(error)}</Alert>

  const cancelada = venda.status === 'CANCELADA'

  return (
    <Paper sx={{ p: 3, maxWidth: 960 }}>
      <Stack direction="row" spacing={2} sx={{ mb: 2, alignItems: 'center' }}>
        <Button component={RouterLink} to="/vendas" startIcon={<ArrowBackIcon />}>
          Vendas
        </Button>
        <Typography variant="h5" sx={{ flexGrow: 1 }}>
          Venda nº {venda.id}
        </Typography>
        <Chip label={cancelada ? 'Cancelada' : 'Concluída'} color={cancelada ? 'error' : 'success'} />
        {ehAdministrador && !cancelada && (
          <Button color="error" variant="outlined" onClick={() => setConfirmando(true)}>
            Cancelar venda
          </Button>
        )}
        {/* Atalho para registrar a próxima venda sem voltar à lista */}
        <Button component={RouterLink} to="/vendas/nova" variant="contained" startIcon={<AddIcon />}>
          Nova venda
        </Button>
      </Stack>

      {cancelada && (
        <Alert severity="warning" sx={{ mb: 2 }}>
          Cancelada em {formatarDataHora(venda.canceladaEm)} por {venda.canceladaPorNome}. O estoque foi devolvido e a
          venda não entra nas análises.
        </Alert>
      )}

      <Grid container spacing={2} sx={{ mb: 3 }}>
        <Dado rotulo="Data e hora">{formatarDataHora(venda.dataHora)}</Dado>
        <Dado rotulo="Loja">{venda.lojaNome}</Dado>
        <Dado rotulo="Canal">
          {ROTULO_CANAL[venda.canal]}
          {venda.plataformaNome && ` (${venda.plataformaNome})`}
        </Dado>
        <Dado rotulo="Forma de pagamento">{ROTULO_FORMA_PAGAMENTO[venda.formaPagamento]}</Dado>
        <Dado rotulo="Cliente">
          {venda.clienteId ? (
            <Link component={RouterLink} to={`/clientes/${venda.clienteId}`}>
              {venda.clienteNome}
            </Link>
          ) : (
            'Venda anônima'
          )}
        </Dado>
        <Dado rotulo="Registrada por">{venda.usuarioNome}</Dado>
      </Grid>

      <Table size="small">
        <TableHead>
          <TableRow>
            <TableCell>Produto</TableCell>
            <TableCell align="right">Qtd.</TableCell>
            <TableCell align="right">Preço unit.</TableCell>
            <TableCell align="right">Desconto</TableCell>
            <TableCell align="right">Subtotal</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {venda.itens.map((item) => (
            <TableRow key={item.id}>
              <TableCell>
                <Link component={RouterLink} to={`/produtos/${item.produtoId}`}>
                  {item.produtoNome}
                </Link>
              </TableCell>
              <TableCell align="right">{item.quantidade}</TableCell>
              <TableCell align="right">{formatarMoeda(item.precoUnitario)}</TableCell>
              <TableCell align="right">{item.desconto > 0 ? formatarMoeda(item.desconto) : '—'}</TableCell>
              <TableCell align="right">{formatarMoeda(item.subtotal)}</TableCell>
            </TableRow>
          ))}
          <TableRow>
            <TableCell colSpan={4} align="right">
              <strong>Total</strong>
            </TableCell>
            <TableCell align="right">
              <strong>{formatarMoeda(venda.total)}</strong>
            </TableCell>
          </TableRow>
        </TableBody>
      </Table>

      <ConfirmacaoDialog
        aberto={confirmando}
        titulo={`Cancelar a venda nº ${venda.id}?`}
        rotuloConfirmar="Cancelar venda"
        processando={cancelar.isPending}
        aoConfirmar={() => cancelar.mutate()}
        aoFechar={() => setConfirmando(false)}
      >
        <Typography gutterBottom>
          A venda continua registrada como <strong>cancelada</strong>, os itens voltam para o estoque da loja e ela
          deixa de contar nas análises.
        </Typography>
        <Alert severity="warning">O cancelamento não pode ser desfeito.</Alert>
      </ConfirmacaoDialog>
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

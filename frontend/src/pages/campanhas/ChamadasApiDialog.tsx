import { useQuery } from '@tanstack/react-query'
import {
  Alert,
  Button,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
} from '@mui/material'
import { listarChamadasApi } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { formatarDataHora, formatarNumero } from '../../utils/formato'

interface Props {
  campanhaId: number
  aberto: boolean
  aoFechar: () => void
}

/** RF58: cada chamada à IA externa desta campanha, com a duração e o erro (as novas tentativas aparecem uma a uma). */
export function ChamadasApiDialog({ campanhaId, aberto, aoFechar }: Props) {
  // enabled: só busca quando a janela abre; ao reabrir, busca de novo (a lista pode ter crescido)
  const { data: chamadas, isLoading, error } = useQuery({
    queryKey: ['chamadas-api', campanhaId],
    queryFn: () => listarChamadasApi(campanhaId),
    enabled: aberto,
    staleTime: 0,
  })

  return (
    <Dialog open={aberto} onClose={aoFechar} maxWidth="md" fullWidth>
      <DialogTitle>Chamadas à IA externa</DialogTitle>
      <DialogContent>
        {isLoading && <CircularProgress />}
        {error && <Alert severity="error">{mensagemDeErro(error)}</Alert>}
        {chamadas && chamadas.length === 0 && <Alert severity="info">Nenhuma chamada ainda.</Alert>}
        {chamadas && chamadas.length > 0 && (
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Data e hora</TableCell>
                <TableCell>Provedor</TableCell>
                <TableCell align="right">Duração</TableCell>
                <TableCell>Resultado</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {chamadas.map((c) => (
                <TableRow key={c.id}>
                  <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatarDataHora(c.dataHora)}</TableCell>
                  <TableCell>{c.provedor}</TableCell>
                  <TableCell align="right">{formatarNumero(c.duracaoMs / 1000)} s</TableCell>
                  <TableCell>
                    {c.sucesso ? (
                      <Chip size="small" color="success" label="Sucesso" />
                    ) : (
                      <>
                        <Chip size="small" color="error" label="Erro" sx={{ mb: 0.5 }} />
                        <br />
                        {c.mensagemErro}
                      </>
                    )}
                  </TableCell>
                </TableRow>
              ))}
            </TableBody>
          </Table>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={aoFechar}>Fechar</Button>
      </DialogActions>
    </Dialog>
  )
}

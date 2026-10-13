import { useState } from 'react'
import { Link as RouterLink, useParams } from 'react-router'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import dayjs, { type Dayjs } from 'dayjs'
import { DateTimePicker } from '@mui/x-date-pickers/DateTimePicker'
import {
  Alert,
  Button,
  Chip,
  CircularProgress,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  Grid,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import {
  alterarSituacaoCliente,
  anonimizarCliente,
  buscarCliente,
  editarCliente,
  registrarConsentimento,
  revogarConsentimento,
} from '../../api/clientes'
import { mensagemDeErro } from '../../api/erros'
import { useAuth } from '../../auth/useAuth'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { formatarCnpj, formatarCpf, GENEROS, type ClienteDetalhe, type ClienteEntrada } from '../../types/cliente'
import { formatarData, formatarDataHora } from '../../utils/formato'
import { ClienteFormDialog } from './ClienteFormDialog'

/** Um par "rótulo: valor" da ficha do cliente. */
function Dado({ rotulo, valor }: { rotulo: string; valor: string | null | undefined }) {
  return (
    <Grid size={{ xs: 12, sm: 6, md: 4 }}>
      <Typography variant="caption" color="text.secondary">
        {rotulo}
      </Typography>
      <Typography>{valor || '—'}</Typography>
    </Grid>
  )
}

/** RF27–RF30: ficha do cliente, consentimento LGPD, desativação e anonimização. */
export function ClientePage() {
  const clienteId = Number(useParams().id)
  const { ehAdministrador } = useAuth()
  const queryClient = useQueryClient()
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)
  const [editando, setEditando] = useState(false)
  const [confirmandoAnonimizar, setConfirmandoAnonimizar] = useState(false)
  // Diálogo de data do consentimento: null = fechado; 'aceite' ou 'revogacao' = aberto para essa ação
  const [acaoConsentimento, setAcaoConsentimento] = useState<'aceite' | 'revogacao' | null>(null)
  const [dataConsentimento, setDataConsentimento] = useState<Dayjs | null>(null)

  const { data: cliente, isLoading, error } = useQuery({
    queryKey: ['cliente', clienteId],
    queryFn: () => buscarCliente(clienteId),
  })

  // Todas as ações devolvem o cliente atualizado: guardamos direto no cache e atualizamos a lista
  function aoAtualizar(texto: string) {
    return (salvo: ClienteDetalhe) => {
      queryClient.setQueryData(['cliente', salvo.id], salvo)
      queryClient.invalidateQueries({ queryKey: ['clientes'] })
      setMensagem({ tipo: 'success', texto })
    }
  }
  const aoErrar = (erro: unknown) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) })

  const editar = useMutation({
    mutationFn: (dados: ClienteEntrada) => editarCliente(clienteId, dados),
    onSuccess: (salvo) => {
      aoAtualizar('Cliente salvo.')(salvo)
      setEditando(false)
    },
    onError: aoErrar,
  })
  const alterarSituacao = useMutation({
    mutationFn: () => alterarSituacaoCliente(clienteId, !cliente!.ativo),
    onSuccess: (salvo) => aoAtualizar(salvo.ativo ? 'Cliente ativado.' : 'Cliente desativado.')(salvo),
    onError: aoErrar,
  })
  const anonimizar = useMutation({
    mutationFn: () => anonimizarCliente(clienteId),
    onSuccess: (salvo) => {
      aoAtualizar('Dados pessoais apagados. As vendas continuam no histórico como anônimas.')(salvo)
      setConfirmandoAnonimizar(false)
    },
    onError: aoErrar,
  })
  const consentimento = useMutation({
    mutationFn: () => {
      // Sem data escolhida, o back usa o momento atual
      const data = dataConsentimento ? dataConsentimento.format('YYYY-MM-DDTHH:mm:ss') : null
      return acaoConsentimento === 'aceite'
        ? registrarConsentimento(clienteId, data)
        : revogarConsentimento(clienteId, data)
    },
    onSuccess: (salvo) => {
      aoAtualizar(acaoConsentimento === 'aceite' ? 'Consentimento registrado.' : 'Consentimento revogado.')(salvo)
      setAcaoConsentimento(null)
    },
    onError: aoErrar,
  })

  function abrirConsentimento(acao: 'aceite' | 'revogacao') {
    setDataConsentimento(dayjs())
    setAcaoConsentimento(acao)
  }

  if (isLoading) return <CircularProgress />
  if (error || !cliente) return <Alert severity="error">{mensagemDeErro(error)}</Alert>

  const rotuloGenero = GENEROS.find((g) => g.valor === cliente.genero)?.rotulo
  const empresa = cliente.tipoPessoa === 'JURIDICA'

  return (
    <Paper sx={{ p: 3, maxWidth: 960 }}>
      <Stack direction="row" spacing={2} sx={{ mb: 2, alignItems: 'center' }}>
        <Button component={RouterLink} to="/clientes" startIcon={<ArrowBackIcon />}>
          Clientes
        </Button>
        <Typography variant="h5" sx={{ flexGrow: 1 }}>
          {cliente.nome}
        </Typography>
        <Chip variant="outlined" label={empresa ? 'Empresa' : 'Pessoa física'} />
        {cliente.anonimizado ? (
          <Chip label={`Anonimizado em ${formatarData(cliente.anonimizadoEm)}`} />
        ) : (
          <Chip label={cliente.ativo ? 'Ativo' : 'Inativo'} color={cliente.ativo ? 'success' : 'default'} />
        )}
      </Stack>

      <Grid container spacing={2}>
        {/* Os campos mostrados dependem do tipo: empresa tem CNPJ e IE; pessoa física tem CPF, nascimento e gênero */}
        {empresa ? (
          <>
            <Dado rotulo="Nome fantasia" valor={cliente.nomeFantasia} />
            <Dado rotulo="CNPJ" valor={formatarCnpj(cliente.cnpj)} />
            <Dado rotulo="Inscrição estadual" valor={cliente.inscricaoEstadual} />
          </>
        ) : (
          <>
            <Dado rotulo="CPF" valor={formatarCpf(cliente.cpf)} />
            <Dado rotulo="Data de nascimento" valor={formatarData(cliente.dataNascimento)} />
            <Dado rotulo="Gênero" valor={rotuloGenero} />
          </>
        )}
        <Dado rotulo="E-mail" valor={cliente.email} />
        <Dado rotulo="Telefone" valor={cliente.telefone} />
        <Dado rotulo="Cidade" valor={cliente.cidade && `${cliente.cidade}${cliente.uf ? ' / ' + cliente.uf : ''}`} />
        <Dado rotulo="País" valor={cliente.pais} />
        <Dado rotulo="Cadastrado em" valor={formatarDataHora(cliente.criadoEm)} />
      </Grid>

      {/* Anonimizado não tem mais ações: os dados pessoais já foram apagados */}
      {!cliente.anonimizado && (
        <Stack direction="row" spacing={1} sx={{ mt: 2 }}>
          <Button variant="outlined" onClick={() => setEditando(true)}>
            Editar
          </Button>
          {ehAdministrador && (
            <>
              <Button color={cliente.ativo ? 'warning' : 'success'} onClick={() => alterarSituacao.mutate()}>
                {cliente.ativo ? 'Desativar' : 'Ativar'}
              </Button>
              {/* A LGPD protege só pessoas físicas: empresa não é anonimizada */}
              {!empresa && (
                <Button color="error" onClick={() => setConfirmandoAnonimizar(true)}>
                  Anonimizar (LGPD)
                </Button>
              )}
            </>
          )}
        </Stack>
      )}

      {/* Consentimento LGPD só para pessoa física; empresa vê só o aviso */}
      {empresa ? (
        <Alert severity="info" sx={{ mt: 3 }}>
          Empresa não tem consentimento LGPD (a lei protege pessoas físicas). As compras dela entram nas análises de
          vendas, mas não nas análises de perfil (gênero, idade, cidade).
        </Alert>
      ) : (
        <>
          <Divider sx={{ my: 3 }} />
          <Stack direction="row" spacing={2} sx={{ mb: 1, alignItems: 'center' }}>
            <Typography variant="h6" sx={{ flexGrow: 1 }}>
              Consentimento LGPD
            </Typography>
            {!cliente.anonimizado &&
              (cliente.consentimentoAtivo ? (
                <Button color="warning" onClick={() => abrirConsentimento('revogacao')}>
                  Revogar consentimento
                </Button>
              ) : (
                <Button variant="contained" onClick={() => abrirConsentimento('aceite')}>
                  Registrar aceite
                </Button>
              ))}
          </Stack>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            Só as compras de clientes com consentimento ativo entram nas análises de perfil (gênero, idade, cidade). Sem
            consentimento, as compras contam apenas como vendas anônimas.
          </Typography>
          {cliente.consentimentos.length === 0 ? (
            <Typography color="text.secondary">Nenhum consentimento registrado.</Typography>
          ) : (
            <Table size="small">
              <TableHead>
                <TableRow>
                  <TableCell>Aceite</TableCell>
                  <TableCell>Revogação</TableCell>
                  <TableCell>Registrado por</TableCell>
                  <TableCell />
                </TableRow>
              </TableHead>
              <TableBody>
                {cliente.consentimentos.map((c) => (
                  <TableRow key={c.id}>
                    <TableCell>{formatarDataHora(c.dataAceite)}</TableCell>
                    <TableCell>{formatarDataHora(c.dataRevogacao) || '—'}</TableCell>
                    <TableCell>{c.registradoPorNome}</TableCell>
                    <TableCell>{c.ativo && <Chip size="small" color="info" label="Ativo" />}</TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          )}
        </>
      )}

      <ClienteFormDialog
        aberto={editando}
        cliente={cliente}
        salvando={editar.isPending}
        aoFechar={() => setEditando(false)}
        aoSalvar={(dados) => editar.mutate(dados)}
      />

      <Dialog open={acaoConsentimento !== null} onClose={() => setAcaoConsentimento(null)}>
        <DialogTitle>{acaoConsentimento === 'aceite' ? 'Registrar aceite' : 'Revogar consentimento'}</DialogTitle>
        <DialogContent>
          <Typography variant="body2" sx={{ mb: 2 }}>
            {acaoConsentimento === 'aceite'
              ? 'Informe quando o cliente aceitou o uso dos dados para análises de marketing.'
              : 'Informe quando o cliente pediu a revogação.'}
          </Typography>
          <DateTimePicker
            label="Data e hora"
            value={dataConsentimento}
            onChange={setDataConsentimento}
            disableFuture
            slotProps={{ textField: { fullWidth: true } }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setAcaoConsentimento(null)}>Voltar</Button>
          <Button variant="contained" onClick={() => consentimento.mutate()} disabled={consentimento.isPending}>
            Confirmar
          </Button>
        </DialogActions>
      </Dialog>

      <ConfirmacaoDialog
        aberto={confirmandoAnonimizar}
        titulo="Anonimizar cliente"
        rotuloConfirmar="Anonimizar"
        processando={anonimizar.isPending}
        aoConfirmar={() => anonimizar.mutate()}
        aoFechar={() => setConfirmandoAnonimizar(false)}
      >
        <Typography gutterBottom>
          Os dados pessoais de <strong>{cliente.nome}</strong> (nome, CPF, e-mail, telefone, nascimento, gênero e
          endereço) serão apagados, e o consentimento LGPD será revogado.
        </Typography>
        <Typography gutterBottom>
          As compras continuam no histórico como vendas anônimas.
        </Typography>
        <Alert severity="warning">Esta ação não pode ser desfeita.</Alert>
      </ConfirmacaoDialog>

      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

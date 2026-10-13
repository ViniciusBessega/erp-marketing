import { useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import {
  Alert,
  Button,
  MenuItem,
  Paper,
  Stack,
  Step,
  StepLabel,
  Stepper,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material'
import ArrowBackIcon from '@mui/icons-material/ArrowBack'
import DownloadIcon from '@mui/icons-material/Download'
import UploadFileIcon from '@mui/icons-material/UploadFile'
import { mensagemDeErro } from '../../api/erros'
import { baixarModelo, confirmarImportacao, descartarImportacao, validarImportacao } from '../../api/importacoes'
import { ConfirmacaoDialog } from '../../components/ConfirmacaoDialog'
import { Mensagem, type TextoMensagem } from '../../components/Mensagem'
import { ROTULO_TIPO_IMPORTACAO, type ImportacaoDetalhe, type TipoImportacao } from '../../types/importacao'
import { LAYOUTS, ORDEM_IMPORTACAO } from './layouts'
import { TabelaErros } from './TabelaErros'

const PASSOS = ['O que importar', 'Arquivo', 'Revisão']

/**
 * RF35, RF36: assistente de importação em três passos.
 * 1) escolhe o tipo e vê o layout; 2) escolhe o arquivo e valida; 3) revisa os erros e confirma ou descarta.
 * O arquivo fica guardado no estado da tela, porque a confirmação precisa enviá-lo de novo ao servidor.
 */
export function NovaImportacaoPage() {
  const queryClient = useQueryClient()
  // Estado da tela: cada useState guarda um valor que, ao mudar, faz o React redesenhar o componente
  const [passo, setPasso] = useState(0)
  const [tipo, setTipo] = useState<TipoImportacao | ''>('')
  const [arquivo, setArquivo] = useState<File | null>(null)
  const [resultado, setResultado] = useState<ImportacaoDetalhe | null>(null)
  const [confirmandoDescarte, setConfirmandoDescarte] = useState(false)
  const [mensagem, setMensagem] = useState<TextoMensagem | null>(null)

  // useMutation: chamada que altera dados no servidor. Dá "mutate" para disparar e "isPending"/"error" para a tela.
  const validar = useMutation({
    mutationFn: () => validarImportacao(tipo as TipoImportacao, arquivo as File),
    onSuccess: (detalhe) => {
      setResultado(detalhe)
      setPasso(2)
    },
  })

  const confirmar = useMutation({
    mutationFn: () => confirmarImportacao(resultado!.id, arquivo as File),
    onSuccess: (detalhe) => {
      setResultado(detalhe)
      // A importação pode ter criado categorias, produtos, clientes, saldos ou vendas:
      // marca todas as consultas em cache como desatualizadas, para as outras telas buscarem de novo.
      queryClient.invalidateQueries()
    },
  })

  const descartar = useMutation({
    mutationFn: () => descartarImportacao(resultado!.id),
  })

  /** Volta ao passo do arquivo para enviar uma versão corrigida (a validação anterior é descartada). */
  function enviarCorrigido() {
    descartar.mutate(undefined, {
      onSettled: () => {
        setResultado(null)
        setArquivo(null)
        setPasso(1)
      },
    })
  }

  function descartarTudo() {
    descartar.mutate(undefined, {
      onSuccess: () => {
        setConfirmandoDescarte(false)
        recomecar()
        setMensagem({ tipo: 'success', texto: 'Importação descartada. Nada foi gravado.' })
      },
      onError: (erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }),
    })
  }

  function recomecar() {
    setPasso(0)
    setTipo('')
    setArquivo(null)
    setResultado(null)
    validar.reset()
    confirmar.reset()
  }

  const layout = tipo ? LAYOUTS[tipo] : null

  return (
    <Paper sx={{ p: 3 }}>
      <Button component={RouterLink} to="/importacoes" startIcon={<ArrowBackIcon />} sx={{ mb: 1 }}>
        Importações
      </Button>
      <Typography variant="h5" gutterBottom>
        Nova importação
      </Typography>

      <Stepper activeStep={passo} sx={{ my: 3 }}>
        {PASSOS.map((rotulo) => (
          <Step key={rotulo}>
            <StepLabel>{rotulo}</StepLabel>
          </Step>
        ))}
      </Stepper>

      {/* Passo 1: o que importar. "&&" só desenha o bloco quando a condição é verdadeira. */}
      {passo === 0 && (
        <Stack spacing={2}>
          <Alert severity="info">
            Importe nesta ordem, porque cada arquivo usa o que o anterior cadastrou:{' '}
            {ORDEM_IMPORTACAO.map((t) => ROTULO_TIPO_IMPORTACAO[t]).join(' → ')}. As lojas são cadastradas na tela
            de Lojas.
          </Alert>
          <TextField
            select
            label="O que você quer importar?"
            value={tipo}
            onChange={(e) => setTipo(e.target.value as TipoImportacao)}
            sx={{ maxWidth: 360 }}
          >
            {ORDEM_IMPORTACAO.map((t) => (
              <MenuItem key={t} value={t}>
                {ROTULO_TIPO_IMPORTACAO[t]}
              </MenuItem>
            ))}
          </TextField>

          {layout && tipo && (
            <>
              <Typography>{layout.descricao}</Typography>
              {layout.avisos.map((aviso) => (
                <Alert key={aviso} severity="warning">
                  {aviso}
                </Alert>
              ))}
              <Typography variant="subtitle2">
                Colunas do arquivo (a primeira linha deve ter estes nomes; as obrigatórias estão em negrito):
              </Typography>
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Coluna</TableCell>
                    <TableCell>O que preencher</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {layout.colunas.map((coluna) => (
                    <TableRow key={coluna.nome}>
                      <TableCell sx={{ fontFamily: 'monospace', fontWeight: coluna.obrigatoria ? 700 : 400 }}>
                        {coluna.nome}
                      </TableCell>
                      <TableCell>{coluna.explicacao}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
              <Typography variant="body2" color="text.secondary">
                Salve a planilha como CSV (separado por ponto e vírgula ou vírgula). Datas no formato dd/mm/aaaa e
                valores como 149,90.
              </Typography>
              <Stack direction="row" spacing={2}>
                <Button
                  variant="outlined"
                  startIcon={<DownloadIcon />}
                  onClick={() =>
                    baixarModelo(tipo).catch((erro) => setMensagem({ tipo: 'error', texto: mensagemDeErro(erro) }))
                  }
                >
                  Baixar modelo
                </Button>
                <Button variant="contained" onClick={() => setPasso(1)}>
                  Continuar
                </Button>
              </Stack>
            </>
          )}
        </Stack>
      )}

      {/* Passo 2: escolher o arquivo e validar */}
      {passo === 1 && tipo && (
        <Stack spacing={2} sx={{ alignItems: 'flex-start' }}>
          <Typography>
            Arquivo de <strong>{ROTULO_TIPO_IMPORTACAO[tipo].toLowerCase()}</strong>. Nada é gravado nesta etapa: o
            sistema só confere o arquivo e mostra os problemas encontrados.
          </Typography>
          {/* O <input type="file"> fica escondido dentro do botão: clicar no botão abre a janela de arquivos */}
          <Button variant="outlined" component="label" startIcon={<UploadFileIcon />}>
            Escolher arquivo CSV
            <input
              hidden
              type="file"
              accept=".csv,text/csv"
              onChange={(e) => {
                setArquivo(e.target.files?.[0] ?? null)
                e.target.value = '' // permite escolher o mesmo arquivo de novo depois de corrigi-lo
              }}
            />
          </Button>
          {arquivo && (
            <Typography color="text.secondary">
              {arquivo.name} ({Math.ceil(arquivo.size / 1024)} KB)
            </Typography>
          )}
          {validar.error && <Alert severity="error">{mensagemDeErro(validar.error)}</Alert>}
          <Stack direction="row" spacing={2}>
            <Button onClick={() => setPasso(0)}>Voltar</Button>
            <Button variant="contained" disabled={!arquivo || validar.isPending} onClick={() => validar.mutate()}>
              {validar.isPending ? 'Validando…' : 'Validar arquivo'}
            </Button>
          </Stack>
        </Stack>
      )}

      {/* Passo 3: revisão. Três situações: confirmada, com erros ou pronta para confirmar. */}
      {passo === 2 && resultado && layout && (
        <Stack spacing={2}>
          <Typography>
            Arquivo <strong>{resultado.arquivoNome}</strong>: {resultado.totalLinhas} linha(s) de{' '}
            {ROTULO_TIPO_IMPORTACAO[resultado.tipo].toLowerCase()}.
          </Typography>

          {resultado.status === 'CONFIRMADA' ? (
            <>
              <Alert severity="success">
                Importação concluída: {resultado.totalLinhas} linha(s) gravada(s).
              </Alert>
              <Stack direction="row" spacing={2}>
                <Button variant="contained" component={RouterLink} to={layout.destino.caminho}>
                  {layout.destino.rotulo}
                </Button>
                <Button onClick={recomecar}>Nova importação</Button>
              </Stack>
            </>
          ) : resultado.linhasComErro > 0 ? (
            <>
              <Alert severity="warning">
                {resultado.linhasComErro} de {resultado.totalLinhas} linha(s) têm erro. Corrija a planilha e envie o
                arquivo de novo. Nada foi gravado: a importação só acontece quando o arquivo inteiro está certo.
              </Alert>
              <TabelaErros erros={resultado.erros} />
              <Stack direction="row" spacing={2}>
                <Button variant="contained" onClick={enviarCorrigido} disabled={descartar.isPending}>
                  Enviar arquivo corrigido
                </Button>
                <Button color="error" onClick={() => setConfirmandoDescarte(true)}>
                  Descartar
                </Button>
              </Stack>
            </>
          ) : (
            <>
              <Alert severity="success">
                Nenhum erro encontrado. Confirme para gravar os dados no sistema.
              </Alert>
              {confirmar.error && <Alert severity="error">{mensagemDeErro(confirmar.error)}</Alert>}
              <Stack direction="row" spacing={2}>
                <Button variant="contained" onClick={() => confirmar.mutate()} disabled={confirmar.isPending}>
                  {confirmar.isPending ? 'Gravando…' : 'Confirmar importação'}
                </Button>
                <Button color="error" onClick={() => setConfirmandoDescarte(true)} disabled={confirmar.isPending}>
                  Descartar
                </Button>
              </Stack>
            </>
          )}
        </Stack>
      )}

      <ConfirmacaoDialog
        aberto={confirmandoDescarte}
        titulo="Descartar importação?"
        rotuloConfirmar="Descartar"
        processando={descartar.isPending}
        aoConfirmar={descartarTudo}
        aoFechar={() => setConfirmandoDescarte(false)}
      >
        Os dados deste arquivo não serão gravados. A validação fica no histórico como descartada.
      </ConfirmacaoDialog>
      <Mensagem mensagem={mensagem} aoFechar={() => setMensagem(null)} />
    </Paper>
  )
}

import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { useQueries } from '@tanstack/react-query'
import {
  Alert,
  Box,
  Button,
  Checkbox,
  CircularProgress,
  Divider,
  FormControlLabel,
  GlobalStyles,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableRow,
  Typography,
} from '@mui/material'
import PrintIcon from '@mui/icons-material/Print'
import { mensagemDeErro } from '../../api/erros'
import { buscarContexto } from '../../api/slm'
import { ROTULO_FINALIDADE, type ContextoSlmDetalhe } from '../../types/slm'
import { formatarData, formatarDataHora, formatarNumero, formatarPercentual } from '../../utils/formato'
import { DadosLegiveis } from './DadosLegiveis'

/** Texto pré-formatado que quebra linha no papel (sem rolagem). */
function Bloco({ conteudo }: { conteudo: string }) {
  return (
    <Box
      component="pre"
      sx={{ m: 0, p: 1, border: '1px solid #ccc', borderRadius: 1, fontSize: 11, whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}
    >
      {conteudo}
    </Box>
  )
}

function Secao({ titulo, children }: { titulo: string; children: React.ReactNode }) {
  return (
    <Box sx={{ mt: 2 }}>
      <Typography variant="h6" sx={{ fontSize: 16, borderBottom: '1px solid #999', mb: 1 }}>
        {titulo}
      </Typography>
      {children}
    </Box>
  )
}

/** A resposta da IA é um texto; se for JSON válido, mostra legível, senão o texto como veio. */
function lerJson(texto: string | null): { ok: true; valor: unknown } | { ok: false } {
  if (!texto) return { ok: false }
  try {
    return { ok: true, valor: JSON.parse(texto) }
  } catch {
    return { ok: false }
  }
}

/** Um envio, do jeito que sai no papel. */
function Envio({ envio, incluirJson }: { envio: ContextoSlmDetalhe; incluirJson: boolean }) {
  const r = envio.resumo
  const resposta = lerJson(envio.resposta)
  const linhas: [string, string][] = [
    ['Data e hora', formatarDataHora(r.geradoEm)],
    ['Finalidade', `${ROTULO_FINALIDADE[r.finalidade]} (${r.tipo === 'CARGA_INICIAL' ? 'carga inicial' : 'atualização'})`],
    ['Tentativa', String(r.tentativa)],
    ['Pedido por', r.usuarioNome ?? 'Automático (rotina do sistema)'],
    ['Modelo', r.modeloSlm],
    ['Temperatura', formatarNumero(r.temperatura)],
    ['Janela de contexto (num_ctx)', `${formatarNumero(r.numCtx)} tokens`],
    [
      'Tokens de entrada',
      r.tokensEntrada == null ? '—' : `${formatarNumero(r.tokensEntrada)} (${formatarPercentual(Math.round((r.tokensEntrada / r.numCtx) * 1000) / 10)} da janela)`,
    ],
    ['Tempo de resposta', r.duracaoMs == null ? 'sem resposta' : `${formatarNumero(r.duracaoMs / 1000)} s`],
    ['Período dos dados', `${formatarData(r.periodoInicio)} a ${formatarData(r.periodoFim)}`],
    ['Resultado', r.aceito ? 'Resposta aceita' : 'Resposta recusada'],
  ]
  if (r.erro) linhas.push([r.aceito ? 'Observação' : 'Motivo da recusa', r.erro])

  return (
    <Box>
      <Typography variant="h5" sx={{ fontSize: 20 }}>
        Envio nº {r.id}: {ROTULO_FINALIDADE[r.finalidade]}
      </Typography>
      <Table size="small" sx={{ mt: 1, '& td': { border: '1px solid #ccc', py: 0.25, fontSize: 12 } }}>
        <TableBody>
          {linhas.map(([nome, valor]) => (
            <TableRow key={nome}>
              <TableCell sx={{ fontWeight: 'bold', width: 220 }}>{nome}</TableCell>
              <TableCell>{valor}</TableCell>
            </TableRow>
          ))}
        </TableBody>
      </Table>
      {r.alertaContexto && (
        <Typography variant="body2" sx={{ mt: 1 }}>
          <strong>Atenção:</strong> os tokens de entrada passaram de 90% da janela de contexto; o Ollama pode ter
          cortado o início do que foi enviado.
        </Typography>
      )}

      <Secao titulo="1. Instruções do sistema (papel da IA)">
        <Bloco conteudo={envio.instrucoes} />
      </Secao>
      <Secao titulo="2. Tarefa pedida à IA">
        <Bloco conteudo={envio.pedido} />
      </Secao>
      <Secao titulo="3. Dados enviados (agregados, sem dados pessoais de clientes)">
        {envio.dadosEnviados ? <DadosLegiveis dados={envio.dadosEnviados} /> : <Typography variant="body2">—</Typography>}
      </Secao>
      <Secao titulo="4. Resposta da IA">
        {resposta.ok ? <DadosLegiveis dados={resposta.valor} /> : <Bloco conteudo={envio.resposta ?? '(sem resposta)'} />}
      </Secao>

      {incluirJson && (
        <Secao titulo="Anexo: JSON originais">
          <Typography variant="subtitle2">Dados enviados</Typography>
          <Bloco conteudo={JSON.stringify(envio.dadosEnviados, null, 2)} />
          <Typography variant="subtitle2" sx={{ mt: 1 }}>
            Resposta da IA (texto exato devolvido)
          </Typography>
          <Bloco conteudo={envio.resposta ?? '(sem resposta)'} />
          <Typography variant="subtitle2" sx={{ mt: 1 }}>
            Corpo completo enviado ao Ollama
          </Typography>
          <Bloco conteudo={JSON.stringify(envio.conteudo, null, 2)} />
        </Secao>
      )}
    </Box>
  )
}

/**
 * Página para imprimir ou salvar em PDF os envios à IA interna (/ia/envios/imprimir?ids=25,24).
 * Abre numa aba própria, sem o menu do sistema. O PDF é feito pelo próprio navegador: o botão chama
 * window.print() e, na janela de impressão, o usuário escolhe a impressora ou "Salvar como PDF".
 */
export function ImpressaoEnviosPage() {
  const [parametros] = useSearchParams()
  const ids = (parametros.get('ids') ?? '')
    .split(',')
    .map(Number)
    .filter((n) => Number.isInteger(n) && n > 0)
  const [incluirJson, setIncluirJson] = useState(false)

  // useQueries: várias consultas de uma vez, uma por envio. Usa a mesma queryKey do diálogo "Ver o que foi
  // enviado", então o que já foi aberto lá vem do cache sem nova chamada ao servidor.
  const consultas = useQueries({
    queries: ids.map((id) => ({ queryKey: ['slm', 'contexto', id], queryFn: () => buscarContexto(id) })),
  })
  const carregando = consultas.some((c) => c.isLoading)
  const erro = consultas.find((c) => c.error)?.error
  const envios = consultas.flatMap((c) => (c.data ? [c.data] : []))

  return (
    <Box sx={{ p: { xs: 2, md: 4 }, maxWidth: 1000, mx: 'auto', bgcolor: 'white' }}>
      {/* Regras só para o papel: margens da folha e esconder o que tem a classe "nao-imprimir" */}
      <GlobalStyles
        styles={{
          '@page': { size: 'A4', margin: '15mm' },
          '@media print': {
            '.nao-imprimir': { display: 'none !important' },
            body: { backgroundColor: 'white' },
          },
        }}
      />

      <Paper className="nao-imprimir" variant="outlined" sx={{ p: 2, mb: 3 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { sm: 'center' } }}>
          <Button variant="contained" startIcon={<PrintIcon />} onClick={() => window.print()} disabled={carregando || envios.length === 0}>
            Imprimir ou salvar em PDF
          </Button>
          <FormControlLabel
            control={<Checkbox checked={incluirJson} onChange={(e) => setIncluirJson(e.target.checked)} />}
            label="Incluir os JSON originais (anexo técnico)"
          />
        </Stack>
        <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>
          Na janela de impressão, escolha a impressora ou, em "Destino", a opção "Salvar como PDF". Esta parte de
          cima não sai no papel.
        </Typography>
      </Paper>

      {ids.length === 0 && <Alert severity="warning">Nenhum envio escolhido.</Alert>}
      {carregando && <CircularProgress />}
      {erro && <Alert severity="error">{mensagemDeErro(erro)}</Alert>}

      {envios.length > 0 && (
        <>
          <Typography variant="h4" sx={{ fontSize: 24 }}>
            Registro de envios à IA interna
          </Typography>
          <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
            {envios.length === 1 ? '1 envio' : `${envios.length} envios`} · emitido em {formatarDataHora(new Date().toISOString())} ·
            cada envio mostra exatamente o que o sistema mandou ao modelo (tabela contexto_slm) e o que ele respondeu.
          </Typography>
          {envios.map((envio, i) => (
            // A partir do segundo envio, cada um começa numa folha nova
            <Box key={envio.resumo.id} sx={{ breakBefore: i > 0 ? 'page' : 'auto' }}>
              {i > 0 && <Divider className="nao-imprimir" sx={{ my: 4 }} />}
              <Envio envio={envio} incluirJson={incluirJson} />
            </Box>
          ))}
        </>
      )}
    </Box>
  )
}

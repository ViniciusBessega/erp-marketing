import { Box, Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material'
import { formatarData } from '../../utils/formato'

/**
 * Nomes legíveis para os campos do JSON enviado à IA e do que ela devolve. Campo que não estiver aqui vira
 * texto pelo nome dele ("vendasNoPeriodo" → "Vendas no periodo").
 */
const ROTULOS: Record<string, string> = {
  dataDeHoje: 'Data de hoje',
  empresa: 'Empresa',
  descricao: 'Descrição',
  publicoAlvoDeclarado: 'Público-alvo declarado',
  tomVoz: 'Tom de voz',
  tomVozDescricao: 'Descrição do tom de voz',
  coresDaMarca: 'Cores da marca',
  redesSociais: 'Redes sociais',
  termosProibidos: 'Termos proibidos',
  endereco: 'Endereço',
  horario: 'Horário',
  plataformasOnline: 'Plataformas online',
  confianca: 'Confiança da análise',
  vendasNoPeriodo: 'Vendas no período',
  minimoParaAnaliseConfiavel: 'Mínimo para análise confiável',
  baixaConfianca: 'Baixa confiança',
  periodoInicio: 'Início do período',
  periodoFim: 'Fim do período',
  ticketMedio: 'Ticket médio',
  porMes: 'Por mês',
  porDiaDaSemana: 'Por dia da semana',
  horariosComMaisVendas: 'Horários com mais vendas',
  generos: 'Gêneros',
  faixasEtarias: 'Faixas etárias',
  vendasComGeneroEIdade: 'Vendas com gênero e idade',
  categoriasPorGenero: 'Categorias por gênero',
  categoriasPorFaixaEtaria: 'Categorias por faixa etária',
  vendasIdentificadas: 'Vendas identificadas (RF39)',
  exemplosAnteriores: 'Exemplos de campanhas anteriores (RF51)',
  dataComemorativa: 'Data comemorativa',
  diasAte: 'Dias até a data',
  semHistoricoNoAnoAnterior: 'Sem histórico no ano anterior',
  categoriasNoAnoAnterior: 'Categorias no ano anterior (RF45)',
  unidadesNaData: 'Unidades na data',
  unidadesEsperadas: 'Unidades esperadas',
  variacaoPercentual: 'Variação (%)',
  produtosCandidatos: 'Produtos candidatos',
  preco: 'Preço',
  precoPromocionalHoje: 'Preço promocional hoje',
  promocaoAte: 'Promoção até',
  unidadesVendidas90Dias: 'Vendidas em 90 dias',
  diasSemVenda: 'Dias sem venda',
  temFoto: 'Tem foto',
  canalAlvo: 'Canal-alvo',
  redeSocial: 'Rede social',
  produtoEscolhido: 'Produto escolhido (id)',
  categoriaEscolhida: 'Categoria escolhida',
  legendaEditadaPeloUsuario: 'Legenda editada pelo usuário',
  produtoId: 'Produto (id)',
  publico: 'Público',
  mensagemPrincipal: 'Mensagem principal',
  chamadaParaAcao: 'Chamada para ação',
  promptImagem: 'Descrição da imagem para a IA externa',
  tituloImagem: 'Letreiro da imagem',
  avisoDados: 'Aviso sobre os dados',
  sugestoes: 'Sugestões',
  pontosFortes: 'Pontos fortes',
  sazonalidade: 'Sazonalidade',
  oportunidades: 'Oportunidades',
  promocaoAgendada: 'Promoção agendada',
  promocao: 'Proposta de promoção',
  recomendada: 'Recomendada',
  comoFazer: 'Como fazer',
  percentualDesconto: 'Desconto (%)',
  inicioEmDias: 'Começa em (dias)',
  duracaoDias: 'Duração (dias)',
  promocaoRecomendada: 'Promoção recomendada',
  motivoPromocao: 'Motivo (promoção)',
}

/** "vendasNoPeriodo" → "Vendas no periodo", quando o campo não está na lista acima. */
function rotulo(chave: string) {
  if (ROTULOS[chave]) return ROTULOS[chave]
  const palavras = chave.replace(/([A-Z0-9]+)/g, ' $1').trim().toLowerCase()
  return palavras.charAt(0).toUpperCase() + palavras.slice(1)
}

function textoSimples(valor: unknown): string {
  if (valor === null || valor === undefined || valor === '') return '—'
  if (typeof valor === 'boolean') return valor ? 'sim' : 'não'
  if (typeof valor === 'object') return JSON.stringify(valor)
  // Datas do JSON ("2026-10-14") no formato brasileiro
  if (typeof valor === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(valor)) return formatarData(valor)
  return String(valor)
}

const ehObjeto = (v: unknown): v is Record<string, unknown> => typeof v === 'object' && v !== null && !Array.isArray(v)

/** Lista de objetos "planos" (sem nada aninhado) vira tabela; o resto é mostrado item a item. */
function ehTabela(lista: unknown[]): lista is Record<string, unknown>[] {
  return lista.length > 0 && lista.every((item) => ehObjeto(item) && Object.values(item).every((v) => !ehObjeto(v) && !Array.isArray(v)))
}

interface Props {
  dados: unknown
  /** Nível do título das seções (1 = mais externo); controla o tamanho da fonte */
  nivel?: number
}

/**
 * Mostra qualquer JSON como texto para leitura e impressão: objeto vira "campo: valor", lista de textos vira
 * lista com marcadores e lista de objetos vira tabela.
 *
 * É um componente recursivo: ele chama a si mesmo para os pedaços aninhados (um objeto dentro de outro),
 * passando nivel + 1 por props. Assim um único componente desenha o JSON inteiro, qualquer que seja o formato.
 */
export function DadosLegiveis({ dados, nivel = 1 }: Props) {
  if (Array.isArray(dados)) {
    if (dados.length === 0) return <Typography variant="body2">—</Typography>
    if (ehTabela(dados)) {
      // As colunas são a união dos campos de todos os itens (um item pode não ter um campo opcional)
      const colunas = [...new Set(dados.flatMap((item) => Object.keys(item)))]
      return (
        <Table size="small" sx={{ my: 0.5, '& td, & th': { border: '1px solid #ccc', px: 0.75, py: 0.25, fontSize: 12 } }}>
          <TableHead>
            <TableRow>
              {colunas.map((c) => (
                <TableCell key={c} sx={{ fontWeight: 'bold' }}>
                  {rotulo(c)}
                </TableCell>
              ))}
            </TableRow>
          </TableHead>
          <TableBody>
            {dados.map((item, i) => (
              <TableRow key={i}>
                {colunas.map((c) => (
                  <TableCell key={c}>{textoSimples(item[c])}</TableCell>
                ))}
              </TableRow>
            ))}
          </TableBody>
        </Table>
      )
    }
    return (
      <Box component="ul" sx={{ my: 0.5, pl: 3 }}>
        {dados.map((item, i) => (
          <li key={i}>
            {ehObjeto(item) || Array.isArray(item) ? <DadosLegiveis dados={item} nivel={nivel + 1} /> : <Typography variant="body2">{textoSimples(item)}</Typography>}
          </li>
        ))}
      </Box>
    )
  }

  if (ehObjeto(dados)) {
    return (
      <Box>
        {Object.entries(dados).map(([chave, valor]) =>
          // Valor simples: na mesma linha. Objeto ou lista: título e o conteúdo embaixo, com recuo.
          ehObjeto(valor) || Array.isArray(valor) ? (
            <Box key={chave} sx={{ mt: 1, breakInside: 'avoid-page' }}>
              <Typography sx={{ fontWeight: 'bold', fontSize: nivel === 1 ? 15 : 13 }}>{rotulo(chave)}</Typography>
              <Box sx={{ pl: 2 }}>
                <DadosLegiveis dados={valor} nivel={nivel + 1} />
              </Box>
            </Box>
          ) : (
            <Typography key={chave} variant="body2">
              <strong>{rotulo(chave)}:</strong> {textoSimples(valor)}
            </Typography>
          ),
        )}
      </Box>
    )
  }

  return <Typography variant="body2">{textoSimples(dados)}</Typography>
}

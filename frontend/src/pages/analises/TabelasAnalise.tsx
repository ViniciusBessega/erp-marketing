import { Table, TableBody, TableCell, TableHead, TableRow, Typography } from '@mui/material'
import type { DesempenhoLojaCanal, PercentualIdentificadas, RankingItem } from '../../types/analise'
import { ROTULO_CANAL } from '../../types/venda'
import { formatarMoeda, formatarNumero, formatarPercentual } from '../../utils/formato'

/** Mensagem no lugar da tabela quando não há linhas. */
function SemDados() {
  return (
    <Typography color="text.secondary" sx={{ py: 2 }}>
      Nenhuma venda no período.
    </Typography>
  )
}

/** Ranking de produtos ou categorias mais vendidos. */
export function TabelaRanking({ itens, rotuloItem }: { itens: RankingItem[]; rotuloItem: string }) {
  if (itens.length === 0) {
    return <SemDados />
  }
  return (
    <Table size="small">
      <TableHead>
        <TableRow>
          <TableCell>#</TableCell>
          <TableCell>{rotuloItem}</TableCell>
          <TableCell align="right">Unidades</TableCell>
          <TableCell align="right">Receita</TableCell>
        </TableRow>
      </TableHead>
      <TableBody>
        {itens.map((item, posicao) => (
          <TableRow key={item.id}>
            <TableCell>{posicao + 1}</TableCell>
            <TableCell>{item.nome}</TableCell>
            <TableCell align="right">{formatarNumero(item.quantidade)}</TableCell>
            <TableCell align="right">{formatarMoeda(item.receita)}</TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  )
}

/** Desempenho por loja e canal (RF37). */
export function TabelaLojasCanais({ linhas }: { linhas: DesempenhoLojaCanal[] }) {
  if (linhas.length === 0) {
    return <SemDados />
  }
  return (
    <Table size="small">
      <TableHead>
        <TableRow>
          <TableCell>Loja</TableCell>
          <TableCell>Canal</TableCell>
          <TableCell align="right">Vendas</TableCell>
          <TableCell align="right">Receita</TableCell>
          <TableCell align="right">Ticket médio</TableCell>
        </TableRow>
      </TableHead>
      <TableBody>
        {linhas.map((l) => (
          <TableRow key={`${l.lojaId}-${l.canal}`}>
            <TableCell>{l.lojaNome}</TableCell>
            <TableCell>{ROTULO_CANAL[l.canal]}</TableCell>
            <TableCell align="right">{formatarNumero(l.vendas)}</TableCell>
            <TableCell align="right">{formatarMoeda(l.receita)}</TableCell>
            <TableCell align="right">{formatarMoeda(l.ticketMedio)}</TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  )
}

/** RF39: percentual de vendas identificadas por loja e canal, nos dois recortes. */
export function TabelaIdentificacao({ linhas, geral }: { linhas: PercentualIdentificadas[]; geral: PercentualIdentificadas }) {
  if (linhas.length === 0) {
    return <SemDados />
  }
  // A linha "Todas as lojas" vai no fim, em negrito, só se houver mais de uma loja/canal
  const todas = linhas.length > 1 ? [...linhas, geral] : linhas
  return (
    <Table size="small">
      <TableHead>
        <TableRow>
          <TableCell>Loja</TableCell>
          <TableCell>Canal</TableCell>
          <TableCell align="right">Vendas</TableCell>
          <TableCell align="right">Identificadas para gênero e idade</TableCell>
          <TableCell align="right">Identificadas para cidade</TableCell>
        </TableRow>
      </TableHead>
      <TableBody>
        {todas.map((l) => (
          <TableRow key={`${l.lojaId}-${l.canal}`} sx={l.lojaId === null ? { '& td': { fontWeight: 600 } } : undefined}>
            <TableCell>{l.lojaNome}</TableCell>
            <TableCell>{l.canal ? ROTULO_CANAL[l.canal] : 'Todos'}</TableCell>
            <TableCell align="right">{formatarNumero(l.vendas)}</TableCell>
            <TableCell align="right">
              {formatarPercentual(l.percentualDemografico)} ({formatarNumero(l.identificadasDemografico)})
            </TableCell>
            <TableCell align="right">
              {formatarPercentual(l.percentualCidade)} ({formatarNumero(l.identificadasCidade)})
            </TableCell>
          </TableRow>
        ))}
      </TableBody>
    </Table>
  )
}

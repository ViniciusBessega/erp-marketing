import { useState } from 'react'
import { useNavigate } from 'react-router'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import {
  Alert,
  Box,
  Chip,
  Grid,
  LinearProgress,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import { buscarVendasProduto, listarHistoricoProduto } from '../../api/analises'
import { mensagemDeErro } from '../../api/erros'
import type { FiltroAnalise, ItemVendido } from '../../types/analise'
import { ROTULO_CANAL } from '../../types/venda'
import { formatarDataHora, formatarMoeda, formatarNumero } from '../../utils/formato'
import { CartaoIndicador } from '../analises/CartaoIndicador'
import { GraficoIndicadores } from '../analises/GraficoIndicadores'

interface Props {
  produtoId: number
  /** Período, loja e canal escolhidos na tela que usa este componente */
  filtro: FiltroAnalise
}

// Colunas da tabela do histórico. "field" é o nome do campo em ItemVendido; renderCell desenha a célula.
const colunas: GridColDef<ItemVendido>[] = [
  { field: 'dataHora', headerName: 'Data', width: 150, valueFormatter: (v: string) => formatarDataHora(v) },
  { field: 'lojaNome', headerName: 'Loja', flex: 1, minWidth: 140 },
  { field: 'canal', headerName: 'Canal', width: 100, valueFormatter: (v: ItemVendido['canal']) => ROTULO_CANAL[v] },
  { field: 'quantidade', headerName: 'Qtd.', width: 70, align: 'right', headerAlign: 'right' },
  {
    field: 'precoUnitario',
    headerName: 'Preço unit.',
    width: 110,
    align: 'right',
    headerAlign: 'right',
    valueFormatter: (v: number) => formatarMoeda(v),
  },
  {
    field: 'desconto',
    headerName: 'Desconto',
    width: 100,
    align: 'right',
    headerAlign: 'right',
    valueFormatter: (v: number) => (v > 0 ? formatarMoeda(v) : '—'),
  },
  {
    field: 'total',
    headerName: 'Total',
    width: 110,
    align: 'right',
    headerAlign: 'right',
    valueFormatter: (v: number) => formatarMoeda(v),
  },
  {
    field: 'status',
    headerName: 'Situação',
    width: 120,
    renderCell: ({ value }) =>
      value === 'CANCELADA' ? <Chip size="small" color="error" label="Cancelada" /> : <Chip size="small" label="Concluída" />,
  },
]

/**
 * Vendas de um produto por loja: totais, gráfico por mês, uma linha por loja e o histórico venda a venda.
 * Aparece na tela do produto e na aba "Por produto" das análises; quem usa decide o filtro e passa por props.
 */
export function HistoricoVendasProduto({ produtoId, filtro }: Props) {
  const navigate = useNavigate()
  // Página da tabela (começa na primeira). Fica aqui porque só a tabela usa.
  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })

  // Duas consultas independentes: o resumo e a página atual do histórico. A queryKey inclui tudo de que o
  // resultado depende, então trocar o filtro ou a página busca de novo sozinho.
  const resumo = useQuery({
    queryKey: ['vendas-produto', produtoId, filtro],
    queryFn: () => buscarVendasProduto(produtoId, filtro),
    placeholderData: keepPreviousData,
  })
  const historico = useQuery({
    queryKey: ['historico-produto', produtoId, filtro, paginacao],
    queryFn: () => listarHistoricoProduto(produtoId, filtro, paginacao.page, paginacao.pageSize),
    placeholderData: keepPreviousData,
  })

  const dados = resumo.data

  return (
    <Stack spacing={3}>
      <Box sx={{ height: 4 }}>{resumo.isFetching && <LinearProgress />}</Box>
      {resumo.error && <Alert severity="error">{mensagemDeErro(resumo.error)}</Alert>}

      {dados && (
        <>
          <Grid container spacing={2}>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Vendas" valor={formatarNumero(dados.resumo.vendas)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Unidades vendidas" valor={formatarNumero(dados.resumo.quantidade)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador titulo="Receita" valor={formatarMoeda(dados.resumo.receita)} />
            </Grid>
            <Grid size={{ xs: 12, sm: 6, md: 3 }}>
              <CartaoIndicador
                titulo="Preço médio praticado"
                valor={formatarMoeda(dados.resumo.precoMedio)}
                detalhe="Já com os descontos"
              />
            </Grid>
          </Grid>

          <GraficoIndicadores titulo="Unidades vendidas por mês" dados={dados.meses} medida="quantidade" altura={240} />

          <Box>
            <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
              Vendas por loja
            </Typography>
            {dados.lojas.length === 0 ? (
              <Typography color="text.secondary">Nenhuma venda deste produto no período.</Typography>
            ) : (
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Loja</TableCell>
                    <TableCell align="right">Vendas</TableCell>
                    <TableCell align="right">Unidades</TableCell>
                    <TableCell align="right">Receita</TableCell>
                    <TableCell>Última venda</TableCell>
                    <TableCell align="right">Saldo hoje</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {dados.lojas.map((l) => (
                    <TableRow key={l.lojaId}>
                      <TableCell>{l.lojaNome}</TableCell>
                      <TableCell align="right">{formatarNumero(l.vendas)}</TableCell>
                      <TableCell align="right">{formatarNumero(l.quantidade)}</TableCell>
                      <TableCell align="right">{formatarMoeda(l.receita)}</TableCell>
                      <TableCell>{formatarDataHora(l.ultimaVenda)}</TableCell>
                      <TableCell align="right">{l.saldo ?? '—'}</TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            )}
          </Box>
        </>
      )}

      <Box>
        <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
          Histórico de vendas
        </Typography>
        <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
          Da mais recente para a mais antiga. As canceladas aparecem aqui, mas não entram nos totais acima. Clique numa
          linha para abrir a venda.
        </Typography>
        {historico.error && <Alert severity="error">{mensagemDeErro(historico.error)}</Alert>}
        <Box sx={{ height: 430 }}>
          <DataGrid
            rows={historico.data?.content ?? []}
            columns={colunas}
            // Cada linha é um item de venda: o id dele identifica a linha para o DataGrid
            getRowId={(linha) => linha.itemId}
            rowCount={historico.data?.page.totalElements ?? 0}
            loading={historico.isFetching}
            paginationMode="server"
            paginationModel={paginacao}
            onPaginationModelChange={setPaginacao}
            pageSizeOptions={[10, 20, 50]}
            disableColumnFilter
            disableColumnSorting
            disableRowSelectionOnClick
            onRowClick={({ row }) => navigate(`/vendas/${row.vendaId}`)}
            sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
          />
        </Box>
      </Box>
    </Stack>
  )
}

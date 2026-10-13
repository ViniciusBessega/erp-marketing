import { useState } from 'react'
import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { Alert, Box, Grid, LinearProgress, MenuItem, Stack, TextField, Typography } from '@mui/material'
import { DataGrid, type GridColDef } from '@mui/x-data-grid'
import { buscarAnaliseClientes } from '../../api/analises'
import { mensagemDeErro } from '../../api/erros'
import type { AnaliseClientes, CruzamentoPerfil, FiltroAnalise } from '../../types/analise'
import { formatarMoeda, formatarNumero, formatarPercentual } from '../../utils/formato'
import { GraficoIndicadores } from './GraficoIndicadores'
import { TabelaIdentificacao } from './TabelasAnalise'

type Dimensao = 'genero' | 'faixa' | 'cidade'
type Alvo = 'Categoria' | 'Produto'

/** Escolhe, na resposta do back, a lista de cruzamento pedida (ex.: genero + Categoria → generoPorCategoria). */
function cruzamento(dados: AnaliseClientes, dimensao: Dimensao, alvo: Alvo): CruzamentoPerfil[] {
  const campo = `${dimensao}Por${alvo}` as keyof AnaliseClientes
  return dados[campo] as CruzamentoPerfil[]
}

/** RF38 e RF39 — "quem": só vendas de clientes identificados. */
export function AbaClientes({ filtro }: { filtro: FiltroAnalise }) {
  // Dois estados só desta aba: o que cruzar com o quê na tabela do fim
  const [dimensao, setDimensao] = useState<Dimensao>('faixa')
  const [alvo, setAlvo] = useState<Alvo>('Categoria')

  const { data, isFetching, error } = useQuery({
    queryKey: ['analises', 'clientes', filtro],
    queryFn: () => buscarAnaliseClientes(filtro),
    placeholderData: keepPreviousData,
  })

  const colunas: GridColDef<CruzamentoPerfil>[] = [
    { field: 'perfilRotulo', headerName: 'Perfil', width: 200 },
    { field: 'itemNome', headerName: alvo, flex: 1 },
    { field: 'quantidade', headerName: 'Unidades', width: 120, type: 'number' },
    { field: 'receita', headerName: 'Receita', width: 150, type: 'number', valueFormatter: (v: number) => formatarMoeda(v) },
  ]

  return (
    <Stack spacing={3}>
      <Box sx={{ height: 4 }}>{isFetching && <LinearProgress />}</Box>
      {error && <Alert severity="error">{mensagemDeErro(error)}</Alert>}

      <Alert severity="info">
        Aqui só entram vendas de clientes identificados. Gênero e faixa etária usam apenas pessoas físicas com
        consentimento LGPD ativo (clientes anonimizados ou que revogaram o consentimento ficam de fora). A análise
        por cidade inclui também as vendas para empresas. A idade é a que o cliente tinha no dia da compra.
      </Alert>

      {data && (
        <>
          <Box>
            <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
              Vendas identificadas por loja e canal
            </Typography>
            <Typography variant="body2" color="text.secondary" sx={{ mb: 1 }}>
              Quanto menor o percentual, menos o perfil abaixo representa os clientes reais. No período:{' '}
              {formatarPercentual(data.identificacaoGeral.percentualDemografico)} das vendas valem para gênero e idade
              e {formatarPercentual(data.identificacaoGeral.percentualCidade)} para cidade.
            </Typography>
            <TabelaIdentificacao linhas={data.identificacao} geral={data.identificacaoGeral} />
          </Box>

          <Grid container spacing={3}>
            <Grid size={{ xs: 12, md: 6 }}>
              <GraficoIndicadores
                titulo={`Vendas por gênero (${formatarNumero(data.vendasDemografico)} vendas)`}
                dados={data.generos}
                medida="vendas"
              />
            </Grid>
            <Grid size={{ xs: 12, md: 6 }}>
              <GraficoIndicadores titulo="Vendas por faixa etária" dados={data.faixasEtarias} medida="vendas" />
            </Grid>
          </Grid>

          <GraficoIndicadores
            titulo={`Cidades com mais vendas (${formatarNumero(data.vendasCidade)} vendas)`}
            dados={data.cidades}
            medida="vendas"
            horizontal
            altura={Math.max(160, data.cidades.length * 36)}
          />

          <Box>
            <Typography variant="subtitle1" sx={{ fontWeight: 600, mb: 1 }}>
              O que cada perfil compra
            </Typography>
            <Stack direction="row" spacing={2} sx={{ mb: 2 }}>
              <TextField
                select
                size="small"
                label="Perfil"
                sx={{ minWidth: 160 }}
                value={dimensao}
                onChange={(e) => setDimensao(e.target.value as Dimensao)}
              >
                <MenuItem value="genero">Gênero</MenuItem>
                <MenuItem value="faixa">Faixa etária</MenuItem>
                <MenuItem value="cidade">Cidade</MenuItem>
              </TextField>
              <TextField
                select
                size="small"
                label="Cruzar com"
                sx={{ minWidth: 160 }}
                value={alvo}
                onChange={(e) => setAlvo(e.target.value as Alvo)}
              >
                <MenuItem value="Categoria">Categoria</MenuItem>
                <MenuItem value="Produto">Produto</MenuItem>
              </TextField>
            </Stack>
            <Box sx={{ height: 420 }}>
              <DataGrid
                rows={cruzamento(data, dimensao, alvo)}
                columns={colunas}
                getRowId={(l) => `${l.perfil}-${l.itemId}`}
                initialState={{ pagination: { paginationModel: { pageSize: 25 } } }}
                pageSizeOptions={[25, 50, 100]}
                disableRowSelectionOnClick
              />
            </Box>
          </Box>
        </>
      )}
    </Stack>
  )
}

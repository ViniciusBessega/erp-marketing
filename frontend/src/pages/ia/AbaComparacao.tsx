import { useState } from 'react'
import { useNavigate } from 'react-router'
import { keepPreviousData, useMutation, useQuery } from '@tanstack/react-query'
import { useForm } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { DataGrid, type GridColDef, type GridPaginationModel } from '@mui/x-data-grid'
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Divider,
  FormControlLabel,
  FormGroup,
  Stack,
  TextField,
  Typography,
} from '@mui/material'
import CompareIcon from '@mui/icons-material/CompareArrows'
import { mensagemDeErro } from '../../api/erros'
import { buscarSituacaoSlm, iniciarComparacao, listarComparacoes } from '../../api/slm'
import { ROTULO_REDE } from '../../types/campanha'
import { MODELOS_CANDIDATOS, ROTULO_STATUS_COMPARACAO, type ComparacaoResumo } from '../../types/slm'
import { formatarDataHora, formatarNumero } from '../../utils/formato'
import { CamposPedido } from '../campanhas/CamposPedido'
import { esquemaPedido, paraEntrada, PEDIDO_INICIAL, type DadosPedido } from '../campanhas/pedidoCampanha'

/**
 * Comparação de modelos (metodologia do artigo): o mesmo pedido de briefing, com os mesmos dados e a mesma
 * temperatura, rodado em cada modelo escolhido, N vezes. Roda em segundo plano; o resultado abre em outra tela.
 */
export function AbaComparacao() {
  const navigate = useNavigate()
  const { data: situacao } = useQuery({ queryKey: ['slm', 'situacao'], queryFn: buscarSituacaoSlm })
  // Os candidatos do artigo mais qualquer outro modelo instalado no Ollama
  const opcoes = [...new Set([...MODELOS_CANDIDATOS, ...(situacao?.modelosInstalados ?? [])])]

  // Parâmetros da comparação: estado simples (useState); o pedido usa o mesmo formulário da campanha
  const [modelos, setModelos] = useState<string[]>(MODELOS_CANDIDATOS)
  const [repeticoes, setRepeticoes] = useState(3)
  const [temperatura, setTemperatura] = useState(0.7)
  const { control, handleSubmit, setValue } = useForm<DadosPedido>({
    resolver: zodResolver(esquemaPedido),
    defaultValues: PEDIDO_INICIAL,
  })

  const [paginacao, setPaginacao] = useState<GridPaginationModel>({ page: 0, pageSize: 10 })
  const historico = useQuery({
    queryKey: ['slm', 'comparacoes', paginacao],
    queryFn: () => listarComparacoes(paginacao.page, paginacao.pageSize),
    placeholderData: keepPreviousData,
  })

  const iniciar = useMutation({
    mutationFn: (d: DadosPedido) => iniciarComparacao({ modelos, repeticoes, temperatura, pedido: paraEntrada(d) }),
    onSuccess: (comparacao) => navigate(`/ia/comparacoes/${comparacao.comparacao.id}`),
  })

  /** Marca ou desmarca um modelo. Cria uma lista nova (o React só redesenha quando o estado é um novo objeto). */
  function alternar(modelo: string) {
    setModelos((atuais) => (atuais.includes(modelo) ? atuais.filter((m) => m !== modelo) : [...atuais, modelo]))
  }

  const parametrosValidos = modelos.length > 0 && repeticoes >= 1 && repeticoes <= 10 && temperatura >= 0 && temperatura <= 2

  const colunas: GridColDef<ComparacaoResumo>[] = [
    { field: 'id', headerName: 'Nº', width: 70, sortable: false },
    { field: 'criadaEm', headerName: 'Data', width: 150, sortable: false, valueFormatter: (v: string) => formatarDataHora(v) },
    { field: 'status', headerName: 'Situação', width: 130, sortable: false, valueFormatter: (v: ComparacaoResumo['status']) => ROTULO_STATUS_COMPARACAO[v] },
    { field: 'modelos', headerName: 'Modelos', flex: 1, sortable: false, valueFormatter: (v: string[]) => v.join(', ') },
    {
      field: 'pedido',
      headerName: 'Pedido',
      width: 260,
      sortable: false,
      valueGetter: (_, row) =>
        `${row.pedido.lojaNome} · ${ROTULO_REDE[row.pedido.redeSocial]} · ${row.pedido.produtoNome ?? row.pedido.categoriaNome ?? 'IA escolhe'}`,
    },
    {
      field: 'executadas',
      headerName: 'Execuções',
      width: 110,
      sortable: false,
      valueGetter: (_, row) => `${row.executadas}/${row.totalExecucoes}`,
    },
    { field: 'temperatura', headerName: 'Temp.', width: 80, sortable: false, valueFormatter: (v: number) => formatarNumero(v) },
  ]

  return (
    <Stack spacing={2} sx={{ mt: 2 }}>
      <Typography variant="body2" color="text.secondary">
        Roda o mesmo pedido de briefing em cada modelo, com os mesmos dados e a mesma temperatura. Cada repetição
        usa uma seed diferente (a mesma em todos os modelos) e uma única tentativa, para medir de verdade quantas
        respostas vêm no formato certo. Modelos não instalados aparecem como erro no resultado.
      </Typography>

      <form onSubmit={handleSubmit((d) => iniciar.mutate(d))}>
        <Stack spacing={2}>
          <Box>
            <Typography variant="subtitle2">Modelos</Typography>
            <FormGroup row>
              {opcoes.map((m) => (
                <FormControlLabel
                  key={m}
                  control={<Checkbox checked={modelos.includes(m)} onChange={() => alternar(m)} />}
                  label={m + (situacao && !situacao.modelosInstalados.includes(m) ? ' (não instalado)' : '')}
                />
              ))}
            </FormGroup>
          </Box>
          <Stack direction="row" spacing={2}>
            <TextField
              type="number"
              label="Repetições por modelo"
              sx={{ width: 200 }}
              value={repeticoes}
              onChange={(e) => setRepeticoes(Number(e.target.value))}
              slotProps={{ htmlInput: { min: 1, max: 10 } }}
              helperText="De 1 a 10"
            />
            <TextField
              type="number"
              label="Temperatura"
              sx={{ width: 200 }}
              value={temperatura}
              onChange={(e) => setTemperatura(Number(e.target.value))}
              slotProps={{ htmlInput: { min: 0, max: 2, step: 0.1 } }}
              helperText="A mesma para todos (0 a 2)"
            />
          </Stack>
          <Divider />
          <Typography variant="subtitle2">Pedido de briefing (igual ao da tela de campanha)</Typography>
          <CamposPedido control={control} setValue={setValue} desabilitado={iniciar.isPending} />
          {iniciar.error && <Alert severity="error">{mensagemDeErro(iniciar.error)}</Alert>}
          <Box>
            <Button type="submit" variant="contained" startIcon={<CompareIcon />} disabled={!parametrosValidos || iniciar.isPending}>
              Comparar {modelos.length} modelo(s) × {repeticoes} repetição(ões)
            </Button>
          </Box>
        </Stack>
      </form>

      <Divider />
      <Typography variant="h6">Comparações anteriores</Typography>
      {historico.error && <Alert severity="error">{mensagemDeErro(historico.error)}</Alert>}
      <Box sx={{ height: 420 }}>
        <DataGrid
          rows={historico.data?.content ?? []}
          columns={colunas}
          rowCount={historico.data?.page.totalElements ?? 0}
          paginationMode="server"
          paginationModel={paginacao}
          onPaginationModelChange={setPaginacao}
          pageSizeOptions={[10, 20]}
          loading={historico.isFetching}
          disableRowSelectionOnClick
          onRowClick={({ row }) => navigate(`/ia/comparacoes/${row.id}`)}
          sx={{ '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Box>
    </Stack>
  )
}

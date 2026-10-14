import { useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, CardActions, CardContent, Chip, CircularProgress, Stack, Typography } from '@mui/material'
import CampaignIcon from '@mui/icons-material/Campaign'
import { DatePicker } from '@mui/x-date-pickers/DatePicker'
import dayjs, { type Dayjs } from 'dayjs'
import { buscarOportunidades } from '../../api/calendario'
import { SeletorLoja } from '../../components/SeletorLoja'
import { formatarData } from '../../utils/formato'
import { ComparativoCategorias } from './ComparativoCategorias'

/**
 * RF44/RF45: datas comemorativas dentro da janela de antecedência, com o comparativo do ano anterior.
 * É o mesmo cálculo que a rotina diária faz; trocar a data de referência mostra o que ela encontraria naquele dia.
 */
export function AbaOportunidades() {
  const [referencia, setReferencia] = useState<Dayjs | null>(dayjs())
  const [lojaId, setLojaId] = useState<number | ''>('')

  // Sem data válida no campo, usa hoje
  const dataReferencia = (referencia?.isValid() ? referencia : dayjs()).format('YYYY-MM-DD')
  const { data: oportunidades = [], isLoading } = useQuery({
    queryKey: ['datas-comemorativas', 'oportunidades', dataReferencia, lojaId],
    queryFn: () => buscarOportunidades(dataReferencia, lojaId),
  })

  return (
    <>
      <Stack direction="row" spacing={2} sx={{ my: 2 }}>
        <DatePicker
          label="Data de referência"
          value={referencia}
          onChange={setReferencia}
          slotProps={{ textField: { size: 'small', sx: { width: 190 } } }}
        />
        <SeletorLoja
          label="Loja"
          size="small"
          sx={{ minWidth: 200 }}
          rotuloVazio="Todas"
          value={lojaId}
          onChange={setLojaId}
        />
      </Stack>

      {isLoading && <CircularProgress />}
      {!isLoading && oportunidades.length === 0 && (
        <Alert severity="info">
          Nenhuma data comemorativa dentro da antecedência em {formatarData(dataReferencia)}. Veja na aba "Calendário
          do ano" quando começa a próxima.
        </Alert>
      )}

      <Stack spacing={2}>
        {oportunidades.map(({ ocorrencia, comparativo }) => (
          <Card key={ocorrencia.dataComemorativaId} variant="outlined">
            <CardContent>
              <Stack direction="row" spacing={2} sx={{ alignItems: 'center', mb: 1 }}>
                <Typography variant="h6">{ocorrencia.nome}</Typography>
                <Chip label={formatarData(ocorrencia.data)} />
                <Chip
                  color={ocorrencia.diasAte <= 7 ? 'error' : 'warning'}
                  label={ocorrencia.diasAte === 0 ? 'É hoje' : `Faltam ${ocorrencia.diasAte} dias`}
                />
              </Stack>
              <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
                {ocorrencia.descricaoRegra} · campanha preparada com {ocorrencia.antecedenciaDias} dias de antecedência
              </Typography>
              <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                Como foi esta data no ano passado ({formatarData(comparativo.dataAnoAnterior)})
              </Typography>
              <ComparativoCategorias comparativo={comparativo} />
            </CardContent>
            <CardActions>
              {/* Abre a tela de nova campanha já com a data comemorativa (o ERP decide quando; a IA, o quê) */}
              <Button
                startIcon={<CampaignIcon />}
                component={RouterLink}
                to={`/campanhas/nova?dataComemorativaId=${ocorrencia.dataComemorativaId}&nome=${encodeURIComponent(ocorrencia.nome)}`}
              >
                Criar campanha para esta data
              </Button>
            </CardActions>
          </Card>
        ))}
      </Stack>
    </>
  )
}

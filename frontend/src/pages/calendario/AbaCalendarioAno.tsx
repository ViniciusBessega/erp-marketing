import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import {
  Alert,
  Chip,
  IconButton,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableHead,
  TableRow,
  Typography,
} from '@mui/material'
import ChevronLeftIcon from '@mui/icons-material/ChevronLeft'
import ChevronRightIcon from '@mui/icons-material/ChevronRight'
import dayjs from 'dayjs'
import { buscarCalendario } from '../../api/calendario'
import { formatarData } from '../../utils/formato'

/** RF43: as datas comemorativas ativas com o dia calculado no ano escolhido. */
export function AbaCalendarioAno() {
  const [ano, setAno] = useState(dayjs().year())
  // O ano faz parte da chave: ao trocar o ano, o TanStack Query busca de novo (e guarda cada ano em cache)
  const { data: ocorrencias = [], isLoading } = useQuery({
    queryKey: ['datas-comemorativas', 'calendario', ano],
    queryFn: () => buscarCalendario(ano),
  })
  const hoje = dayjs().format('YYYY-MM-DD')

  return (
    <>
      <Stack direction="row" spacing={1} sx={{ my: 2, alignItems: 'center' }}>
        <IconButton onClick={() => setAno(ano - 1)} aria-label="Ano anterior">
          <ChevronLeftIcon />
        </IconButton>
        <Typography variant="h6">{ano}</Typography>
        <IconButton onClick={() => setAno(ano + 1)} aria-label="Próximo ano">
          <ChevronRightIcon />
        </IconButton>
      </Stack>

      {!isLoading && ocorrencias.length === 0 && <Alert severity="info">Nenhuma data comemorativa ativa.</Alert>}

      {ocorrencias.length > 0 && (
        <Table size="small">
          <TableHead>
            <TableRow>
              <TableCell>Data</TableCell>
              <TableCell>Dia da semana</TableCell>
              <TableCell>Comemoração</TableCell>
              <TableCell>Regra</TableCell>
              <TableCell>Preparar campanha a partir de</TableCell>
              <TableCell />
            </TableRow>
          </TableHead>
          <TableBody>
            {ocorrencias.map((o) => {
              // Datas em "aaaa-mm-dd" podem ser comparadas como texto
              const passou = o.data < hoje
              const naJanela = !passou && o.inicioCampanha <= hoje
              return (
                <TableRow key={o.dataComemorativaId} sx={{ opacity: passou ? 0.5 : 1 }}>
                  <TableCell>{formatarData(o.data)}</TableCell>
                  <TableCell>{dayjs(o.data).locale('pt-br').format('dddd')}</TableCell>
                  <TableCell>{o.nome}</TableCell>
                  <TableCell>{o.descricaoRegra}</TableCell>
                  <TableCell>{formatarData(o.inicioCampanha)}</TableCell>
                  <TableCell>
                    {passou && <Chip size="small" label="Já passou" />}
                    {naJanela && <Chip size="small" color="warning" label="Hora de preparar" />}
                  </TableCell>
                </TableRow>
              )
            })}
          </TableBody>
        </Table>
      )}
    </>
  )
}

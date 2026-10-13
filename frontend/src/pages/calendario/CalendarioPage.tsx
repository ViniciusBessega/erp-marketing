import { useState } from 'react'
import { Box, Paper, Tab, Tabs, Typography } from '@mui/material'
import { AbaCalendarioAno } from './AbaCalendarioAno'
import { AbaDatas } from './AbaDatas'
import { AbaOportunidades } from './AbaOportunidades'

type Aba = 'oportunidades' | 'ano' | 'datas'

/**
 * Tela "Calendário comercial" (RF41–RF45). O ERP calcula QUANDO cada data acontece; na etapa das campanhas,
 * a IA decide O QUE fazer em cada uma (RN22).
 */
export function CalendarioPage() {
  const [aba, setAba] = useState<Aba>('oportunidades')

  return (
    <Paper sx={{ p: 3 }}>
      <Typography variant="h5" gutterBottom>
        Calendário comercial
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        Datas comemorativas que valem uma campanha. Todo dia o sistema verifica quais estão chegando, conforme a
        antecedência de cada uma.
      </Typography>

      <Box sx={{ borderBottom: 1, borderColor: 'divider' }}>
        <Tabs value={aba} onChange={(_, nova: Aba) => setAba(nova)}>
          <Tab value="oportunidades" label="Oportunidades" />
          <Tab value="ano" label="Calendário do ano" />
          <Tab value="datas" label="Datas comemorativas" />
        </Tabs>
      </Box>

      {/* Só a aba escolhida é desenhada (e só ela busca dados) */}
      {aba === 'oportunidades' && <AbaOportunidades />}
      {aba === 'ano' && <AbaCalendarioAno />}
      {aba === 'datas' && <AbaDatas />}
    </Paper>
  )
}

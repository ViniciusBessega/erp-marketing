import { useState } from 'react'
import { Box, Paper, Tab, Tabs, Typography } from '@mui/material'
import { FILTRO_VAZIO, type FiltroAnalise } from '../../types/analise'
import { AbaClientes } from './AbaClientes'
import { AbaProduto } from './AbaProduto'
import { AbaVendas } from './AbaVendas'
import { FiltrosAnalise } from './FiltrosAnalise'

type Aba = 'vendas' | 'clientes' | 'produto'

/**
 * Tela "Análises" (RF37–RF39). O filtro fica no estado DESTA tela (o componente pai) e desce para as abas
 * por props: assim, ao trocar de aba, o período e a loja escolhidos continuam valendo.
 */
export function AnalisesPage() {
  const [filtro, setFiltro] = useState<FiltroAnalise>(FILTRO_VAZIO)
  const [aba, setAba] = useState<Aba>('vendas')

  return (
    <Paper sx={{ p: 3 }}>
      <Typography variant="h5" gutterBottom>
        Análises de vendas
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        Sem período escolhido, mostra os últimos 12 meses. Vendas canceladas nunca entram nas análises.
      </Typography>

      <FiltrosAnalise valor={filtro} onChange={setFiltro} />

      <Box sx={{ borderBottom: 1, borderColor: 'divider', mt: 2 }}>
        <Tabs value={aba} onChange={(_, nova: Aba) => setAba(nova)}>
          <Tab value="vendas" label="O quê e quando" />
          <Tab value="clientes" label="Quem compra" />
          <Tab value="produto" label="Por produto" />
        </Tabs>
      </Box>

      {/* Só a aba visível é desenhada, então só ela busca dados no servidor */}
      <Box sx={{ pt: 1 }}>
        {aba === 'vendas' && <AbaVendas filtro={filtro} />}
        {aba === 'clientes' && <AbaClientes filtro={filtro} />}
        {aba === 'produto' && <AbaProduto filtro={filtro} />}
      </Box>
    </Paper>
  )
}

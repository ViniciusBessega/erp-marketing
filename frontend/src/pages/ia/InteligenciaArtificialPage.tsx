import { useSearchParams } from 'react-router'
import { Box, Paper, Tab, Tabs, Typography } from '@mui/material'
import { AbaComparacao } from './AbaComparacao'
import { AbaContextos } from './AbaContextos'
import { AbaSituacao } from './AbaSituacao'

type Aba = 'situacao' | 'envios' | 'comparacao'

/**
 * Tela "Inteligência artificial" (só Administrador): situação da IA interna e carga inicial (RF46), envios
 * registrados (rastreabilidade) e comparação de modelos (metodologia do artigo).
 * A aba fica na URL (?aba=comparacao), para o botão "voltar" da comparação cair na aba certa.
 */
export function InteligenciaArtificialPage() {
  const [parametros, setParametros] = useSearchParams()
  const aba = (parametros.get('aba') as Aba | null) ?? 'situacao'

  return (
    <Paper sx={{ p: 3 }}>
      <Typography variant="h5" gutterBottom>
        Inteligência artificial
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        A IA interna roda no próprio servidor da empresa e só recebe dados agregados de vendas, nunca dados
        pessoais de clientes.
      </Typography>
      <Box sx={{ borderBottom: 1, borderColor: 'divider' }}>
        <Tabs value={aba} onChange={(_, nova: Aba) => setParametros({ aba: nova })}>
          <Tab value="situacao" label="Situação e carga inicial" />
          <Tab value="envios" label="Envios à IA" />
          <Tab value="comparacao" label="Comparar modelos" />
        </Tabs>
      </Box>
      {aba === 'situacao' && <AbaSituacao />}
      {aba === 'envios' && <AbaContextos />}
      {aba === 'comparacao' && <AbaComparacao />}
    </Paper>
  )
}

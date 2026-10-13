import { Link as RouterLink } from 'react-router'
import { Alert, Link, Paper, Typography } from '@mui/material'
import { useAuth } from '../auth/useAuth'
import { useEmpresa } from '../hooks/useEmpresa'

/** Tela inicial. Na etapa 5 vira o painel (dashboard) com os indicadores. */
export function InicioPage() {
  const { usuario, ehAdministrador } = useAuth()
  const { data: empresa, isLoading } = useEmpresa()

  return (
    <Paper sx={{ p: 3 }}>
      <Typography variant="h5" gutterBottom>
        Olá, {usuario?.nome}!
      </Typography>
      <Typography color="text.secondary">
        Bem-vindo ao ERP de marketing. Use o menu ao lado para navegar.
      </Typography>

      {/* Renderização condicional: o aviso só aparece se as três condições forem verdadeiras */}
      {ehAdministrador && !isLoading && !empresa && (
        <Alert severity="info" sx={{ mt: 3 }}>
          Primeiro passo: cadastre os{' '}
          <Link component={RouterLink} to="/empresa">
            dados da empresa
          </Link>
          . Depois defina a identidade visual (logo, cores e tom de voz).
        </Alert>
      )}
    </Paper>
  )
}

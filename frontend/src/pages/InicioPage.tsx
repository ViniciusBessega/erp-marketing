import { Link as RouterLink } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Alert, Link, Paper, Typography } from '@mui/material'
import { buscarAlertasEstoque } from '../api/estoque'
import { useAuth } from '../auth/useAuth'
import { useEmpresa } from '../hooks/useEmpresa'

/** Tela inicial. Na etapa 5 vira o painel (dashboard) com os indicadores. */
export function InicioPage() {
  const { usuario, ehAdministrador } = useAuth()
  const { data: empresa, isLoading } = useEmpresa()
  // RF22: alerta de produtos abaixo do estoque mínimo nas lojas que o usuário vê
  const { data: alertas } = useQuery({ queryKey: ['alertas-estoque'], queryFn: buscarAlertasEstoque })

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

      {!!alertas?.abaixoDoMinimo && (
        <Alert severity="warning" sx={{ mt: 3 }}>
          {alertas.abaixoDoMinimo === 1
            ? '1 produto está abaixo do estoque mínimo. '
            : `${alertas.abaixoDoMinimo} produtos estão abaixo do estoque mínimo. `}
          <Link component={RouterLink} to="/estoque?situacao=ABAIXO_MINIMO">
            Ver no estoque
          </Link>
        </Alert>
      )}
    </Paper>
  )
}

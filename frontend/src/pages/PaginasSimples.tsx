import { Link as RouterLink } from 'react-router'
import { Button, Paper, Typography } from '@mui/material'

function Aviso({ titulo, texto }: { titulo: string; texto: string }) {
  return (
    <Paper sx={{ p: 3 }}>
      <Typography variant="h5" gutterBottom>
        {titulo}
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 2 }}>
        {texto}
      </Typography>
      <Button component={RouterLink} to="/" variant="outlined">
        Voltar ao início
      </Button>
    </Paper>
  )
}

export function SemPermissaoPage() {
  return <Aviso titulo="Sem permissão" texto="Esta tela é exclusiva do Administrador." />
}

export function NaoEncontradaPage() {
  return <Aviso titulo="Página não encontrada" texto="O endereço acessado não existe." />
}

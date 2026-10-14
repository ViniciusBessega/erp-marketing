import { Link as RouterLink, useLocation } from 'react-router'
import { useQuery } from '@tanstack/react-query'
import { Alert, Button } from '@mui/material'
import { buscarCargaInicial } from '../api/slm'

/**
 * Aviso no topo das telas do Administrador quando a última carga inicial da IA passou do prazo
 * (app.slm.dias-atualizar-carga). Não aparece na própria tela de Inteligência artificial, que já mostra o aviso.
 */
export function AvisoCargaIa() {
  const { pathname } = useLocation()
  // Mesma queryKey da tela da IA: o TanStack Query guarda uma cópia só e as duas telas enxergam o mesmo dado.
  // staleTime: por 10 min o dado guardado é considerado novo e não é buscado de novo a cada troca de tela.
  const carga = useQuery({
    queryKey: ['slm', 'carga-inicial'],
    queryFn: buscarCargaInicial,
    staleTime: 10 * 60 * 1000,
  })

  if (pathname.startsWith('/ia') || !carga.data?.atualizacaoRecomendada) return null
  if (carga.data.progresso.situacao === 'EM_ANDAMENTO') return null

  return (
    <Alert
      severity="warning"
      sx={{ mb: 2 }}
      action={
        <Button color="inherit" size="small" component={RouterLink} to="/ia">
          Abrir
        </Button>
      }
    >
      O diagnóstico da IA interna tem mais de {carga.data.diasParaAtualizar} dias. Quando o computador estiver livre,
      refaça a carga em Inteligência artificial.
    </Alert>
  )
}

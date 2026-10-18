import { useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router'
import { useQueryClient } from '@tanstack/react-query'
import {
  Alert,
  Badge,
  Box,
  Button,
  CircularProgress,
  IconButton,
  ListItemText,
  Menu,
  MenuItem,
  Snackbar,
  Tooltip,
  Typography,
} from '@mui/material'
import PsychologyIcon from '@mui/icons-material/Psychology'
import dayjs from 'dayjs'
import { useTarefasIa } from '../hooks/useTarefasIa'
import { ROTULO_SITUACAO_TAREFA, tarefaAtiva, type TarefaIa } from '../types/campanha'

/** Para onde levar o usuário ao clicar num pedido terminado (null = não há o que abrir). */
function destino(t: TarefaIa): string | null {
  if (t.tipo === 'SUGESTOES') return `/campanhas/nova?tarefa=${t.id}`
  if (t.campanhaId != null) return `/campanhas/${t.campanhaId}`
  return null
}

/** Texto do aviso que aparece quando um pedido termina. */
function textoAviso(t: TarefaIa) {
  if (t.situacao === 'ERRO') return `${t.descricao}: não deu certo. ${t.erro ?? ''}`
  return t.tipo === 'SUGESTOES' ? `${t.descricao}: prontas!` : `${t.descricao}: pronto!`
}

/**
 * Ícone na barra de cima com os pedidos à IA (interna e externa) que rodam em segundo plano. Mostra quantos estão na fila
 * ou rodando, lista os últimos ao clicar e avisa (no canto da tela) quando um termina, em qualquer tela.
 */
export function TarefasIa() {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { data: tarefas = [] } = useTarefasIa()
  // Elemento em que o menu se ancora; null = menu fechado
  const [ancora, setAncora] = useState<HTMLElement | null>(null)
  const [aviso, setAviso] = useState<TarefaIa | null>(null)

  // useRef guarda um valor entre um desenho e outro SEM redesenhar a tela quando muda (diferente do useState).
  // Aqui: a situação de cada tarefa na consulta anterior, para perceber quem acabou de terminar.
  // null = ainda não houve consulta (não avisa sobre o que já tinha terminado antes de abrir o sistema).
  const anteriores = useRef<Map<number, boolean> | null>(null)

  // Roda sempre que a lista de tarefas chega do servidor
  useEffect(() => {
    const antes = anteriores.current
    if (antes) {
      const terminadas = tarefas.filter((t) => antes.get(t.id) === true && !tarefaAtiva(t))
      for (const t of terminadas) {
        // A campanha mudou no servidor: as telas de campanha buscam de novo
        queryClient.invalidateQueries({ queryKey: ['campanhas'] })
        if (t.campanhaId != null) queryClient.invalidateQueries({ queryKey: ['campanha', t.campanhaId] })
      }
      if (terminadas.length > 0) setAviso(terminadas[0])
    }
    anteriores.current = new Map(tarefas.map((t) => [t.id, tarefaAtiva(t)]))
  }, [tarefas, queryClient])

  const ativas = tarefas.filter(tarefaAtiva).length

  function abrir(t: TarefaIa) {
    const caminho = destino(t)
    setAncora(null)
    setAviso(null)
    if (caminho) navigate(caminho)
  }

  return (
    <>
      <Tooltip title="Pedidos à IA">
        <IconButton color="inherit" onClick={(e) => setAncora(e.currentTarget)} sx={{ mr: 1 }}>
          {/* Badge: a bolinha com o número de pedidos em andamento (some quando é zero) */}
          <Badge badgeContent={ativas} color="warning">
            <PsychologyIcon />
          </Badge>
        </IconButton>
      </Tooltip>

      <Menu anchorEl={ancora} open={ancora !== null} onClose={() => setAncora(null)}>
        {tarefas.length === 0 && (
          <MenuItem disabled>
            <Typography variant="body2">Nenhum pedido à IA desde que o sistema foi ligado.</Typography>
          </MenuItem>
        )}
        {tarefas.slice(0, 10).map((t) => (
          <MenuItem key={t.id} onClick={() => abrir(t)} disabled={tarefaAtiva(t) && t.tipo !== 'NOVO_BRIEFING'}>
            <Box sx={{ mr: 2, display: 'flex' }}>
              {tarefaAtiva(t) && <CircularProgress size={18} />}
            </Box>
            <ListItemText
              primary={t.descricao}
              secondary={
                `${ROTULO_SITUACAO_TAREFA[t.situacao]} · pedido às ${dayjs(t.criadaEm).format('HH:mm')}` +
                (t.concluidaEm ? ` · levou ${dayjs(t.concluidaEm).diff(t.iniciadaEm ?? t.criadaEm, 'second')} s` : '') +
                (t.erro ? ` · ${t.erro}` : '')
              }
              slotProps={{ secondary: { sx: { whiteSpace: 'normal', maxWidth: 420 } } }}
            />
          </MenuItem>
        ))}
      </Menu>

      {/* Snackbar: aviso no canto da tela que some sozinho depois de alguns segundos */}
      <Snackbar
        open={aviso !== null}
        autoHideDuration={15000}
        onClose={() => setAviso(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }}
      >
        {aviso ? (
          <Alert
            severity={aviso.situacao === 'ERRO' ? 'error' : 'success'}
            variant="filled"
            onClose={() => setAviso(null)}
            action={
              destino(aviso) && aviso.situacao === 'CONCLUIDA' ? (
                <Button color="inherit" size="small" onClick={() => abrir(aviso)}>
                  Abrir
                </Button>
              ) : undefined
            }
          >
            {textoAviso(aviso)}
          </Alert>
        ) : undefined}
      </Snackbar>
    </>
  )
}

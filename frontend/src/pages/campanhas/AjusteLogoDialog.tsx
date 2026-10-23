import { useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { useMutation } from '@tanstack/react-query'
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Link,
  Slider,
  Stack,
  ToggleButton,
  ToggleButtonGroup,
  Tooltip,
  Typography,
} from '@mui/material'
import { ajustarLogo, buscarPreviaLogo, type AjusteLogo } from '../../api/campanhas'
import { mensagemDeErro } from '../../api/erros'
import { useBlobUrl } from '../../hooks/useBlobUrl'
import { useEmpresa } from '../../hooks/useEmpresa'
import { useValorAtrasado } from '../../hooks/useValorAtrasado'
import type { CampanhaDetalhe, GeracaoResumo } from '../../types/campanha'
import type { PosicaoLogo } from '../../types/configuracao'

// Os quatro cantos na ordem em que aparecem na grade 2 x 2 (linha de cima, depois a de baixo)
const CANTOS: { valor: PosicaoLogo; rotulo: string }[] = [
  { valor: 'SUP_ESQ', rotulo: '↖ Em cima, à esquerda' },
  { valor: 'SUP_DIR', rotulo: '↗ Em cima, à direita' },
  { valor: 'INF_ESQ', rotulo: '↙ Embaixo, à esquerda' },
  { valor: 'INF_DIR', rotulo: '↘ Embaixo, à direita' },
]

interface Props {
  campanhaId: number
  geracao: GeracaoResumo
  stories: boolean
  aberto: boolean
  aoFechar: () => void
  /** A resposta do servidor já traz a campanha com a imagem refeita */
  aoAtualizar: (nova: CampanhaDetalhe) => void
}

/**
 * RF11: trocar canto, tamanho e versão do logo na imagem da campanha, com prévia. O servidor refaz a imagem a
 * partir da versão sem logo que guardou na geração: a IA externa não é chamada de novo.
 */
export function AjusteLogoDialog({ campanhaId, geracao, stories, aberto, aoFechar, aoAtualizar }: Props) {
  const { data: empresa } = useEmpresa()
  // Estado do formulário: começa com o ajuste atual da versão
  const [ajuste, setAjuste] = useState<AjusteLogo>({
    posicao: geracao.logoPosicao ?? 'INF_DIR',
    tamanho: geracao.logoTamanho ?? 20,
    variante: geracao.logoVariante ?? 'PRINCIPAL',
  })

  // O controle deslizante muda o tamanho várias vezes por segundo: a prévia só é pedida quando ele para por
  // 300 ms (useValorAtrasado), e a imagem anterior fica na tela enquanto a nova chega (manterAnterior)
  const ajusteAtrasado = useValorAtrasado(ajuste)
  const previa = useBlobUrl(
    ['previa-logo', geracao.id, ajusteAtrasado],
    () => buscarPreviaLogo(campanhaId, geracao.id, ajusteAtrasado),
    aberto,
    true,
  )

  const salvar = useMutation({
    mutationFn: () => ajustarLogo(campanhaId, geracao.id, ajuste),
    onSuccess: (nova) => {
      aoAtualizar(nova)
      aoFechar()
    },
  })

  // Copia o ajuste trocando um campo só (o mesmo truque do filtro das análises)
  function alterar<K extends keyof AjusteLogo>(campo: K, valor: AjusteLogo[K]) {
    setAjuste({ ...ajuste, [campo]: valor })
  }

  const temAlternativo = empresa?.possuiLogoAlternativo ?? false
  const largura = stories ? 300 : 420

  return (
    <Dialog open={aberto} onClose={aoFechar} maxWidth="md" fullWidth>
      <DialogTitle>Ajustar o logo</DialogTitle>
      <DialogContent dividers>
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={3}>
          <Box sx={{ flexShrink: 0, width: largura, maxWidth: '100%' }}>
            {previa ? (
              <Box
                component="img"
                src={previa}
                alt="Prévia com o logo ajustado"
                sx={{ width: '100%', borderRadius: 1, border: 1, borderColor: 'divider' }}
              />
            ) : (
              <Box sx={{ width: '100%', aspectRatio: stories ? '9 / 16' : '1 / 1', bgcolor: 'grey.100' }} />
            )}
            <Typography variant="caption" color="text.secondary">
              Prévia: nada é gravado até você clicar em Aplicar.
            </Typography>
          </Box>

          <Stack spacing={3} sx={{ flexGrow: 1 }}>
            <Box>
              <Typography variant="subtitle2" gutterBottom>
                Canto
              </Typography>
              {/* Grade 2 x 2: cada botão fica no canto que representa */}
              <Box sx={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: 1 }}>
                {CANTOS.map((c) => {
                  const daEtiqueta = c.valor === geracao.etiquetaPosicao
                  const botao = (
                    <ToggleButton
                      value={c.valor}
                      selected={ajuste.posicao === c.valor}
                      disabled={daEtiqueta}
                      onChange={() => alterar('posicao', c.valor)}
                      size="small"
                      fullWidth
                    >
                      {c.rotulo}
                    </ToggleButton>
                  )
                  // Tooltip num botão desabilitado precisa de um elemento em volta (o botão não recebe o mouse)
                  return daEtiqueta ? (
                    <Tooltip key={c.valor} title="Este canto é da etiqueta de oferta">
                      <span>{botao}</span>
                    </Tooltip>
                  ) : (
                    <Box key={c.valor}>{botao}</Box>
                  )
                })}
              </Box>
            </Box>

            <Box>
              <Typography variant="subtitle2">Tamanho: {ajuste.tamanho}% da imagem</Typography>
              <Slider
                value={ajuste.tamanho}
                min={10}
                max={40}
                step={1}
                marks={[{ value: 20, label: 'padrão' }]}
                valueLabelDisplay="auto"
                // O Slider devolve number | number[] (o segundo caso é para intervalos, que não usamos)
                onChange={(_, valor) => alterar('tamanho', valor as number)}
              />
            </Box>

            <Box>
              <Typography variant="subtitle2" gutterBottom>
                Versão do logo
              </Typography>
              <ToggleButtonGroup
                exclusive
                size="small"
                value={ajuste.variante}
                // exclusive: clicar no botão já escolhido devolve null; nesse caso, mantém a escolha
                onChange={(_, valor) => valor && alterar('variante', valor)}
              >
                <ToggleButton value="PRINCIPAL">Principal</ToggleButton>
                <ToggleButton value="ALTERNATIVO" disabled={!temAlternativo}>
                  Outra cor
                </ToggleButton>
              </ToggleButtonGroup>
              {!temAlternativo && (
                <Typography variant="caption" color="text.secondary" component="div" sx={{ mt: 1 }}>
                  O logo some no fundo? Cadastre uma versão em outra cor em{' '}
                  <Link component={RouterLink} to="/identidade-visual">
                    Identidade visual
                  </Link>
                  .
                </Typography>
              )}
            </Box>

            {salvar.error && <Alert severity="error">{mensagemDeErro(salvar.error)}</Alert>}
          </Stack>
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={aoFechar} disabled={salvar.isPending}>
          Cancelar
        </Button>
        <Button variant="contained" onClick={() => salvar.mutate()} disabled={salvar.isPending}>
          {salvar.isPending ? 'Aplicando…' : 'Aplicar'}
        </Button>
      </DialogActions>
    </Dialog>
  )
}

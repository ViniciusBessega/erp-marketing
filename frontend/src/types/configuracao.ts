export type PosicaoLogo = 'SUP_ESQ' | 'SUP_DIR' | 'INF_ESQ' | 'INF_DIR'

export const POSICOES_LOGO: { valor: PosicaoLogo; rotulo: string }[] = [
  { valor: 'SUP_ESQ', rotulo: 'Superior esquerdo' },
  { valor: 'SUP_DIR', rotulo: 'Superior direito' },
  { valor: 'INF_ESQ', rotulo: 'Inferior esquerdo' },
  { valor: 'INF_DIR', rotulo: 'Inferior direito' },
]

export interface Configuracao {
  modeloSlm: string
  diasProdutoParado: number
  minimoVendasAnalise: number
  janelaResultadoDias: number
  posicaoLogo: PosicaoLogo
  atualizadoEm: string
  chaveIaExternaConfigurada: boolean
}

export type ConfiguracaoEntrada = Omit<Configuracao, 'atualizadoEm' | 'chaveIaExternaConfigurada'>

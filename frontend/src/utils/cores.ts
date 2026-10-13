import type { Empresa, PapelCor } from '../types/empresa'

/** Cor padrão do MUI, usada quando a empresa ainda não definiu as cores da marca. */
export const COR_PADRAO = '#1976d2'

/** Hex da cor da marca com o papel pedido, ou null se não foi cadastrada. */
export function corDaMarca(empresa: Empresa | null | undefined, papel: PapelCor) {
  return empresa?.cores.find((c) => c.papel === papel)?.hex ?? null
}

/** Texto legível sobre a cor de fundo: branco sobre cores escuras, quase preto sobre cores claras. */
export function corDoTextoSobre(hex: string) {
  const r = parseInt(hex.slice(1, 3), 16)
  const g = parseInt(hex.slice(3, 5), 16)
  const b = parseInt(hex.slice(5, 7), 16)
  const luminancia = (0.299 * r + 0.587 * g + 0.114 * b) / 255
  return luminancia > 0.6 ? '#212121' : '#ffffff'
}

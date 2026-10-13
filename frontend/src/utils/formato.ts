import dayjs from 'dayjs'

// Formatadores no padrão brasileiro. Intl é a API de internacionalização do próprio navegador.
const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export function formatarMoeda(valor: number | null | undefined) {
  return valor == null ? '' : moeda.format(valor)
}

/** "2026-10-12" → "12/10/2026" */
export function formatarData(data: string | null | undefined) {
  return data ? dayjs(data).format('DD/MM/YYYY') : ''
}

/** "2026-10-12T14:30:00" → "12/10/2026 14:30" */
export function formatarDataHora(dataHora: string | null | undefined) {
  return dataHora ? dayjs(dataHora).format('DD/MM/YYYY HH:mm') : ''
}

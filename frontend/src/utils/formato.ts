import dayjs from 'dayjs'

// Formatadores no padrão brasileiro. Intl é a API de internacionalização do próprio navegador.
const moeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export function formatarMoeda(valor: number | null | undefined) {
  return valor == null ? '' : moeda.format(valor)
}

const numero = new Intl.NumberFormat('pt-BR')

/** 12345 → "12.345"; 16.7 → "16,7" */
export function formatarNumero(valor: number | null | undefined) {
  return valor == null ? '' : numero.format(valor)
}

/** 16.7 (já de 0 a 100) → "16,7%" */
export function formatarPercentual(valor: number | null | undefined) {
  return valor == null ? '' : `${numero.format(valor)}%`
}

/** "2026-10-12" → "12/10/2026" */
export function formatarData(data: string | null | undefined) {
  return data ? dayjs(data).format('DD/MM/YYYY') : ''
}

/** "2026-10-12T14:30:00" → "12/10/2026 14:30" */
export function formatarDataHora(dataHora: string | null | undefined) {
  return dataHora ? dayjs(dataHora).format('DD/MM/YYYY HH:mm') : ''
}

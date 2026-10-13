import { useEffect, useState } from 'react'

/**
 * Devolve o valor só depois que ele parar de mudar por alguns milissegundos ("debounce").
 * Usado nos campos de busca: em vez de chamar o servidor a cada tecla, espera o usuário parar de digitar.
 */
export function useValorAtrasado<T>(valor: T, atrasoMs = 300) {
  const [atrasado, setAtrasado] = useState(valor)
  useEffect(() => {
    const temporizador = setTimeout(() => setAtrasado(valor), atrasoMs)
    // A função devolvida pelo efeito roda antes do próximo efeito: cancela o temporizador anterior
    return () => clearTimeout(temporizador)
  }, [valor, atrasoMs])
  return atrasado
}

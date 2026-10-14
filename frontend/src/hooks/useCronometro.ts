import { useEffect, useState } from 'react'

/**
 * Conta os segundos enquanto "ativo" for true (ex.: enquanto a IA interna pensa), para a tela mostrar
 * "Gerando briefing... 23 s". Volta a zero quando "ativo" vira true de novo.
 */
export function useCronometro(ativo: boolean) {
  const [segundos, setSegundos] = useState(0)

  // useEffect roda depois que o componente aparece na tela e sempre que "ativo" muda.
  // setInterval chama a função a cada 1000 ms; a função devolvida pelo efeito ("limpeza") para o relógio
  // quando "ativo" muda ou o componente sai da tela, para não ficar um relógio esquecido rodando.
  useEffect(() => {
    if (!ativo) return
    const inicio = Date.now()
    const relogio = setInterval(() => setSegundos(Math.floor((Date.now() - inicio) / 1000)), 1000)
    return () => {
      clearInterval(relogio)
      setSegundos(0)
    }
  }, [ativo])

  return segundos
}

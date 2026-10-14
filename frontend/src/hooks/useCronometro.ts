import { useEffect, useState } from 'react'
import dayjs from 'dayjs'

/**
 * Conta os segundos enquanto "ativo" for true (ex.: enquanto a IA interna pensa), para a tela mostrar
 * "Gerando briefing... 23 s". Com "desde" (data e hora de início), conta a partir dela; sem, a partir de agora.
 */
export function useCronometro(ativo: boolean, desde?: string) {
  const [segundos, setSegundos] = useState(0)

  // useEffect roda depois que o componente aparece na tela e sempre que "ativo" ou "desde" mudam.
  // setInterval chama a função a cada 1000 ms; a função devolvida pelo efeito ("limpeza") para o relógio
  // quando eles mudam ou o componente sai da tela, para não ficar um relógio esquecido rodando.
  useEffect(() => {
    if (!ativo) return
    const inicio = desde ? dayjs(desde).valueOf() : Date.now()
    const contar = () => setSegundos(Math.max(0, Math.floor((Date.now() - inicio) / 1000)))
    contar()
    const relogio = setInterval(contar, 1000)
    return () => {
      clearInterval(relogio)
      setSegundos(0)
    }
  }, [ativo, desde])

  return segundos
}

import axios from 'axios'

// Formato ProblemDetail (RFC 9457) devolvido pelo back-end em todos os erros
interface ProblemDetail {
  title?: string
  detail?: string
  errors?: { campo: string; mensagem: string }[]
}

/** Transforma qualquer erro de chamada à API numa mensagem em português para mostrar ao usuário. */
export function mensagemDeErro(erro: unknown): string {
  if (axios.isAxiosError<ProblemDetail>(erro)) {
    const problema = erro.response?.data
    if (problema?.errors?.length) {
      return problema.errors.map((e) => e.mensagem).join(' ')
    }
    if (problema?.detail) {
      return problema.detail
    }
    if (!erro.response) {
      return 'Não foi possível conectar ao servidor. Verifique se o back-end está rodando.'
    }
  }
  return 'Ocorreu um erro inesperado.'
}

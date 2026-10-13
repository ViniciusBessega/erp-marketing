// Espelho dos DTOs do pacote venda do back-end

export type CanalVenda = 'BALCAO' | 'ONLINE'
export type FormaPagamento = 'DINHEIRO' | 'PIX' | 'DEBITO' | 'CREDITO' | 'BOLETO' | 'OUTRO'
export type StatusVenda = 'CONCLUIDA' | 'CANCELADA'

export const ROTULO_CANAL: Record<CanalVenda, string> = {
  BALCAO: 'Balcão',
  ONLINE: 'Online',
}

export const FORMAS_PAGAMENTO: { valor: FormaPagamento; rotulo: string }[] = [
  { valor: 'DINHEIRO', rotulo: 'Dinheiro' },
  { valor: 'PIX', rotulo: 'Pix' },
  { valor: 'DEBITO', rotulo: 'Débito' },
  { valor: 'CREDITO', rotulo: 'Crédito' },
  { valor: 'BOLETO', rotulo: 'Boleto' },
  { valor: 'OUTRO', rotulo: 'Outro' },
]

export const ROTULO_FORMA_PAGAMENTO = Object.fromEntries(
  FORMAS_PAGAMENTO.map((f) => [f.valor, f.rotulo]),
) as Record<FormaPagamento, string>

export interface VendaResumo {
  id: number
  dataHora: string
  lojaId: number
  lojaNome: string
  canal: CanalVenda
  plataformaNome: string | null
  formaPagamento: FormaPagamento
  clienteId: number | null
  clienteNome: string | null
  total: number
  status: StatusVenda
  usuarioNome: string
}

export interface ItemVenda {
  id: number
  produtoId: number
  produtoNome: string
  quantidade: number
  precoUnitario: number
  desconto: number
  subtotal: number
}

export interface VendaDetalhe extends VendaResumo {
  plataformaOnlineId: number | null
  canceladaEm: string | null
  canceladaPorNome: string | null
  itens: ItemVenda[]
}

export interface VendaEntrada {
  lojaId: number
  canal: CanalVenda
  plataformaOnlineId: number | null
  formaPagamento: FormaPagamento
  clienteId: number | null
  /** AAAA-MM-DDTHH:mm:ss, horário local da loja */
  dataHora: string
  itens: { produtoId: number; quantidade: number; precoUnitario: number; desconto: number }[]
}

import { z } from 'zod'
import type { CampanhaEntrada, OrigemCampanha } from '../../types/campanha'
import type { ProdutoResumo } from '../../types/catalogo'

/**
 * Formulário do pedido de campanha (RF50), usado na tela "Nova campanha" e na comparação de modelos,
 * para que a comparação envie exatamente o mesmo tipo de pedido.
 * "escolha" diz o que o usuário quer: deixar a IA escolher, escolher um produto ou escolher uma categoria.
 */
export const esquemaPedido = z
  .object({
    lojaId: z.number({ error: 'Escolha a loja.' }),
    canalAlvo: z.enum(['BALCAO', 'ONLINE', 'AMBOS'], { error: 'Escolha o canal-alvo.' }),
    redeSocial: z.enum(['INSTAGRAM', 'FACEBOOK']),
    formato: z.enum(['FEED', 'STORIES']),
    escolha: z.enum(['IA', 'PRODUTO', 'CATEGORIA']),
    produto: z.custom<ProdutoResumo | null>(),
    categoriaId: z.number().optional(),
    // Opcional: só a tela "Nova campanha" mostra esta caixa (a comparação de modelos não usa)
    comPromocao: z.boolean().optional(),
  })
  // superRefine: validação que depende de mais de um campo
  .superRefine((d, ctx) => {
    if (d.escolha === 'PRODUTO' && !d.produto) {
      ctx.addIssue({ code: 'custom', path: ['produto'], message: 'Escolha o produto.' })
    }
    if (d.escolha === 'CATEGORIA' && d.categoriaId === undefined) {
      ctx.addIssue({ code: 'custom', path: ['categoriaId'], message: 'Escolha a categoria.' })
    }
  })

/** z.infer cria o tipo TypeScript a partir do esquema: o formulário e a validação nunca ficam diferentes. */
export type DadosPedido = z.infer<typeof esquemaPedido>

export const PEDIDO_INICIAL: Partial<DadosPedido> = {
  redeSocial: 'INSTAGRAM',
  formato: 'FEED',
  escolha: 'IA',
  produto: null,
  comPromocao: false,
}

/** Converte o formulário no JSON que o back espera. */
export function paraEntrada(d: DadosPedido, dataComemorativaId?: number, origem?: OrigemCampanha): CampanhaEntrada {
  return {
    lojaId: d.lojaId,
    canalAlvo: d.canalAlvo,
    redeSocial: d.redeSocial,
    formato: d.formato,
    produtoId: d.escolha === 'PRODUTO' ? d.produto?.id : undefined,
    categoriaId: d.escolha === 'CATEGORIA' ? d.categoriaId : undefined,
    dataComemorativaId,
    origem,
    comPromocao: d.comPromocao ?? false,
  }
}

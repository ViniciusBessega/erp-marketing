import { useState } from 'react'
import { Alert, Stack } from '@mui/material'
import { SeletorProduto } from '../../components/SeletorProduto'
import { chaveFiltro, type FiltroAnalise } from '../../types/analise'
import type { ProdutoResumo } from '../../types/catalogo'
import { HistoricoVendasProduto } from '../produtos/HistoricoVendasProduto'

/**
 * Aba "Por produto": escolhe um produto e mostra as vendas dele por loja e o histórico, com o mesmo filtro
 * (período, loja, canal) das outras abas. É o mesmo componente que aparece na tela do produto.
 */
export function AbaProduto({ filtro }: { filtro: FiltroAnalise }) {
  // O produto escolhido fica no estado desta aba; null = nenhum ainda
  const [produto, setProduto] = useState<ProdutoResumo | null>(null)

  return (
    <Stack spacing={2} sx={{ pt: 2 }}>
      <SeletorProduto value={produto} onChange={setProduto} label="Produto" size="small" sx={{ maxWidth: 420 }} />
      {produto ? (
        <HistoricoVendasProduto
          key={`${produto.id}-${chaveFiltro(filtro)}`}
          produtoId={produto.id}
          filtro={filtro}
        />
      ) : (
        <Alert severity="info">Escolha um produto para ver as vendas dele em cada loja e o histórico de vendas.</Alert>
      )}
    </Stack>
  )
}

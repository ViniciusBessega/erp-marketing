package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;

/**
 * Uma categoria (folha, com o caminho completo) no comparativo do RF45.
 * Esperado = média diária da base × dias da janela. Variação % = (janela − esperado) / esperado × 100;
 * nula quando o esperado é zero (a categoria não vendeu na base: não há com o que comparar).
 */
public record ComparativoCategoria(Long categoriaId, String categoria, long quantidadeJanela,
		BigDecimal receitaJanela, long quantidadeBase, BigDecimal receitaBase, BigDecimal quantidadeEsperada,
		BigDecimal receitaEsperada, BigDecimal variacaoQuantidade, BigDecimal variacaoReceita) {
}

package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Vendas de um produto no período: totais, uma linha por loja e um ponto por mês. Só vendas concluídas (RN07).
 *
 * @param resumo totais do produto no período
 * @param lojas  uma linha por loja que vendeu o produto, da maior receita para a menor
 * @param meses  unidades e receita por mês, com zero nos meses sem venda
 */
public record VendasProduto(Long produtoId, String produtoNome, LocalDate dataInicio, LocalDate dataFim,
		Resumo resumo, List<PorLoja> lojas, List<Indicador> meses) {

	/**
	 * @param vendas     número de vendas que tiveram o produto
	 * @param quantidade unidades vendidas
	 * @param receita    soma das linhas do produto (quantidade × preço − desconto)
	 * @param precoMedio receita ÷ unidades: o preço médio praticado, já com os descontos
	 */
	public record Resumo(long vendas, long quantidade, BigDecimal receita, BigDecimal precoMedio) {
	}

	/** @param saldo saldo atual do produto na loja (nulo se a loja nunca teve estoque dele) */
	public record PorLoja(Long lojaId, String lojaNome, long vendas, long quantidade, BigDecimal receita,
			LocalDateTime ultimaVenda, Integer saldo) {
	}

}

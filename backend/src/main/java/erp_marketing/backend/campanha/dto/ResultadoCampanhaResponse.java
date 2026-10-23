package erp_marketing.backend.campanha.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.venda.entity.CanalVenda;

/**
 * Resultado da campanha (RF60, RN27): vendas do produto principal na loja-alvo, de todos os canais, nos N dias
 * antes [inicioAntes, publicadaEm) e nos N dias depois [publicadaEm, fimDepois) da publicação. Indica
 * associação, não causalidade: os avisos apontam outros fatores do período.
 *
 * @param variacaoQuantidade variação % de depois sobre antes; nula quando não houve venda antes
 * @param porCanal           a mesma conta separada por canal da venda, calculada na hora (não é gravada)
 * @param avisos             fatores que podem explicar a variação além da campanha, calculados na hora
 * @param desatualizado      as vendas do período mudaram desde a medição (importação, cancelamento): medir de novo
 */
public record ResultadoCampanhaResponse(int janelaDias, LocalDateTime inicioAntes, LocalDateTime publicadaEm,
		LocalDateTime fimDepois, int qtdAntes, int qtdDepois, BigDecimal receitaAntes, BigDecimal receitaDepois,
		BigDecimal variacaoQuantidade, BigDecimal variacaoReceita, LocalDateTime calculadoEm,
		List<VendasCanal> porCanal, List<String> avisos, boolean desatualizado) {

	/** Vendas de um canal antes e depois da publicação. */
	public record VendasCanal(CanalVenda canal, int qtdAntes, int qtdDepois, BigDecimal receitaAntes,
			BigDecimal receitaDepois) {
	}

}

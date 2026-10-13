package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import erp_marketing.backend.venda.entity.CanalVenda;

/**
 * RF39: quanto das vendas de uma loja num canal tem cliente identificado, em dois recortes:
 * <ul>
 * <li>demográfico (gênero e faixa etária): só pessoa física com consentimento ativo e não anonimizada;</li>
 * <li>cidade: a mesma pessoa física ou cliente pessoa jurídica (empresa tem cidade, mas não gênero nem idade).</li>
 * </ul>
 * Separar os dois evita que vendas para empresas inflem a confiança no perfil de gênero e idade.
 * Percentuais de 0 a 100, com uma casa decimal. lojaId e canal nulos = soma de todas as lojas e canais.
 */
public record PercentualIdentificadas(Long lojaId, String lojaNome, CanalVenda canal, long vendas,
		long identificadasDemografico, long identificadasCidade, BigDecimal percentualDemografico,
		BigDecimal percentualCidade) {

	public static PercentualIdentificadas de(Long lojaId, String lojaNome, CanalVenda canal, long vendas,
			long demografico, long cidade) {
		return new PercentualIdentificadas(lojaId, lojaNome, canal, vendas, demografico, cidade,
				percentual(demografico, vendas), percentual(cidade, vendas));
	}

	/** Linha "Todas as lojas": soma as contagens e recalcula os percentuais. */
	public static PercentualIdentificadas total(List<PercentualIdentificadas> linhas) {
		long vendas = linhas.stream().mapToLong(PercentualIdentificadas::vendas).sum();
		long demografico = linhas.stream().mapToLong(PercentualIdentificadas::identificadasDemografico).sum();
		long cidade = linhas.stream().mapToLong(PercentualIdentificadas::identificadasCidade).sum();
		return de(null, "Todas as lojas", null, vendas, demografico, cidade);
	}

	private static BigDecimal percentual(long parte, long total) {
		if (total == 0) {
			return BigDecimal.ZERO;
		}
		return BigDecimal.valueOf(parte * 100).divide(BigDecimal.valueOf(total), 1, RoundingMode.HALF_UP);
	}

}

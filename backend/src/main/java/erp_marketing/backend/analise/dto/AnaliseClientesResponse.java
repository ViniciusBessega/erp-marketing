package erp_marketing.backend.analise.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * RF38 — "quem": só vendas identificadas (RN04, RN05, RN28).
 * Gênero e faixa etária usam as vendasDemografico (pessoa física com consentimento ativo, não anonimizada);
 * cidade usa as vendasCidade (essas mesmas mais as vendas para pessoa jurídica).
 * A faixa etária é a da idade do cliente na data da venda (RN06). Cidades: as 10 com mais vendas.
 * identificacao traz os percentuais por loja e canal (RF39) e identificacaoGeral a soma de todas.
 */
public record AnaliseClientesResponse(LocalDate dataInicio, LocalDate dataFim, long vendasDemografico,
		long vendasCidade, List<Indicador> generos, List<Indicador> faixasEtarias, List<Indicador> cidades,
		List<CruzamentoPerfil> generoPorCategoria, List<CruzamentoPerfil> generoPorProduto,
		List<CruzamentoPerfil> faixaPorCategoria, List<CruzamentoPerfil> faixaPorProduto,
		List<CruzamentoPerfil> cidadePorCategoria, List<CruzamentoPerfil> cidadePorProduto,
		List<PercentualIdentificadas> identificacao, PercentualIdentificadas identificacaoGeral) {
}

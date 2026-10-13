package erp_marketing.backend.analise.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * RF40 — painel com os principais indicadores do período.
 * produtosAbaixoDoMinimo conta todas as lojas; produtosParados respeita o filtro de loja.
 * baixaConfianca = o período tem menos vendas que configuracao.minimo_vendas_analise (RN15).
 */
public record DashboardResponse(LocalDate dataInicio, LocalDate dataFim, ResumoVendas resumo,
		PercentualIdentificadas identificacao, List<Indicador> meses, List<RankingItem> topProdutos,
		List<RankingItem> topCategorias, List<DesempenhoLojaCanal> lojasCanais, long produtosAbaixoDoMinimo,
		long produtosParados, int minimoVendasAnalise, boolean baixaConfianca) {
}

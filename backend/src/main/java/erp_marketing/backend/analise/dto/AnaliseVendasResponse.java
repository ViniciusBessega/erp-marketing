package erp_marketing.backend.analise.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * RF37 — "o quê e quando": todas as vendas válidas do período (inclusive as anônimas), sem as canceladas (RN07).
 * Meses, dias da semana e horas vêm completos, com zero onde não houve venda.
 */
public record AnaliseVendasResponse(LocalDate dataInicio, LocalDate dataFim, ResumoVendas resumo,
		List<RankingItem> produtos, List<RankingItem> categorias, List<Indicador> meses, List<Indicador> diasSemana,
		List<Indicador> horas, List<Indicador> formasPagamento, List<DesempenhoLojaCanal> lojasCanais) {
}

package erp_marketing.backend.analise.service;

import static erp_marketing.backend.analise.service.CondicaoVendas.CAMINHO_CATEGORIA;
import static erp_marketing.backend.analise.service.CondicaoVendas.JOIN_CATEGORIAS;
import static erp_marketing.backend.analise.service.CondicaoVendas.RECEITA_ITEM;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.analise.dto.ComparativoCategoria;
import erp_marketing.backend.analise.dto.ComparativoDataResponse;
import erp_marketing.backend.analise.dto.FiltroAnalise;

/**
 * RF45: compara as vendas por categoria na janela da data comemorativa no ano anterior com a média dos 12 meses
 * anteriores a essa janela. Consulta agregada sobre venda e item_venda; canceladas ficam de fora (RN07).
 */
@Service
public class ComparativoDataService {

	private final NamedParameterJdbcTemplate jdbc;

	public ComparativoDataService(NamedParameterJdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * @param dataAnoAnterior ocorrência da data comemorativa no ano anterior (último dia da janela)
	 * @param diasJanela      antecedência da data: quantos dias a janela tem
	 * @param lojaId          opcional; sem loja, todas
	 */
	@Transactional(readOnly = true)
	public ComparativoDataResponse comparar(LocalDate dataAnoAnterior, int diasJanela, Long lojaId) {
		LocalDate janelaInicio = dataAnoAnterior.minusDays(diasJanela - 1L);
		LocalDate baseInicio = janelaInicio.minusYears(1);
		LocalDate baseFim = janelaInicio.minusDays(1);
		long diasBase = ChronoUnit.DAYS.between(baseInicio, janelaInicio);

		// RN23: sem vendas registradas até o início da janela, a empresa não tinha dados naquela época
		LocalDate primeiraVenda = primeiraVenda(lojaId);
		boolean semHistorico = primeiraVenda == null || primeiraVenda.isAfter(janelaInicio);
		List<ComparativoCategoria> categorias = semHistorico ? List.of()
				: porCategoria(new FiltroAnalise(baseInicio, dataAnoAnterior, lojaId, null), janelaInicio, diasBase,
						diasJanela);

		return new ComparativoDataResponse(dataAnoAnterior, janelaInicio, dataAnoAnterior, baseInicio, baseFim,
				primeiraVenda, semHistorico, categorias);
	}

	/** Dia da primeira venda válida (da loja, se informada), ou null se não houver nenhuma. */
	private LocalDate primeiraVenda(Long lojaId) {
		String sql = "select min(v.data_hora) from venda v where v.status = 'CONCLUIDA'"
				+ (lojaId != null ? " and v.loja_id = :lojaId" : "");
		Timestamp primeira = jdbc.queryForObject(sql, new MapSqlParameterSource("lojaId", lojaId), Timestamp.class);
		return primeira == null ? null : primeira.toLocalDateTime().toLocalDate();
	}

	/**
	 * Uma consulta só, do início da base ao fim da janela: o "filter" separa o que é da janela e o que é da base.
	 * Só aparecem categorias com venda em pelo menos um dos dois períodos.
	 */
	private List<ComparativoCategoria> porCategoria(FiltroAnalise filtro, LocalDate janelaInicio, long diasBase,
			int diasJanela) {
		String sql = """
				select cat.id as id, %s as nome,
				       coalesce(sum(iv.quantidade) filter (where v.data_hora >= :janelaInicio), 0) as qtd_janela,
				       coalesce(sum(%s) filter (where v.data_hora >= :janelaInicio), 0) as receita_janela,
				       coalesce(sum(iv.quantidade) filter (where v.data_hora < :janelaInicio), 0) as qtd_base,
				       coalesce(sum(%s) filter (where v.data_hora < :janelaInicio), 0) as receita_base
				from item_venda iv
				join venda v on v.id = iv.venda_id
				join produto p on p.id = iv.produto_id
				%s
				where %s
				group by 1, 2
				order by receita_janela desc, receita_base desc, nome
				""".formatted(CAMINHO_CATEGORIA, RECEITA_ITEM, RECEITA_ITEM, JOIN_CATEGORIAS,
				CondicaoVendas.where(filtro));
		MapSqlParameterSource parametros = CondicaoVendas.parametros(filtro)
				.addValue("janelaInicio", Timestamp.valueOf(janelaInicio.atStartOfDay()));
		return jdbc.query(sql, parametros, (rs, linha) -> {
			long qtdJanela = rs.getLong("qtd_janela");
			long qtdBase = rs.getLong("qtd_base");
			BigDecimal receitaJanela = rs.getBigDecimal("receita_janela").setScale(2);
			BigDecimal receitaBase = rs.getBigDecimal("receita_base").setScale(2);
			BigDecimal qtdEsperada = esperado(BigDecimal.valueOf(qtdBase), diasBase, diasJanela, 1);
			BigDecimal receitaEsperada = esperado(receitaBase, diasBase, diasJanela, 2);
			return new ComparativoCategoria(rs.getLong("id"), rs.getString("nome"), qtdJanela, receitaJanela,
					qtdBase, receitaBase, qtdEsperada, receitaEsperada,
					variacao(BigDecimal.valueOf(qtdJanela), BigDecimal.valueOf(qtdBase), diasBase, diasJanela),
					variacao(receitaJanela, receitaBase, diasBase, diasJanela));
		});
	}

	/** Média diária da base × dias da janela. */
	static BigDecimal esperado(BigDecimal totalBase, long diasBase, int diasJanela, int casas) {
		return totalBase.multiply(BigDecimal.valueOf(diasJanela))
				.divide(BigDecimal.valueOf(diasBase), casas, RoundingMode.HALF_UP);
	}

	/**
	 * Variação percentual da janela sobre o esperado, com 1 casa; null quando o esperado é zero (a categoria não
	 * vendeu na base: sem base de comparação). Usa o esperado sem arredondar, multiplicando tudo por diasBase:
	 * (real − base × diasJanela / diasBase) / (base × diasJanela / diasBase)
	 * = (real × diasBase − base × diasJanela) / (base × diasJanela).
	 */
	static BigDecimal variacao(BigDecimal real, BigDecimal totalBase, long diasBase, int diasJanela) {
		if (totalBase.signum() == 0) {
			return null;
		}
		BigDecimal baseVezesJanela = totalBase.multiply(BigDecimal.valueOf(diasJanela));
		return real.multiply(BigDecimal.valueOf(diasBase)).subtract(baseVezesJanela)
				.multiply(BigDecimal.valueOf(100)).divide(baseVezesJanela, 1, RoundingMode.HALF_UP);
	}

}

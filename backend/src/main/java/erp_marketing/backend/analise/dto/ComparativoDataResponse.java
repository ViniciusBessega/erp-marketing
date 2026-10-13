package erp_marketing.backend.analise.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * RF45: vendas por categoria nas semanas da data comemorativa no ano anterior, comparadas com a média do período.
 * <ul>
 * <li>Janela: os "antecedência" dias que terminam na ocorrência do ano anterior (inclusive).</li>
 * <li>Base: os 12 meses que terminam no dia anterior ao início da janela.</li>
 * </ul>
 * semHistorico = true quando a empresa ainda não tinha vendas registradas no início da janela (RN23): a primeira
 * venda é posterior a ele, ou não há venda nenhuma. Nesse caso a lista de categorias vem vazia, porque os números
 * seriam incompletos. Se havia vendas antes e a categoria vendeu zero na janela, isso é um dado real (quantidade 0).
 */
public record ComparativoDataResponse(LocalDate dataAnoAnterior, LocalDate janelaInicio, LocalDate janelaFim,
		LocalDate baseInicio, LocalDate baseFim, LocalDate primeiraVenda, boolean semHistorico,
		List<ComparativoCategoria> categorias) {
}

package erp_marketing.backend.analise.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

/** RF45: contas do comparativo (esperado e variação percentual), sem banco. */
class ComparativoDataServiceTest {

	@Test
	void esperadoEAMediaDiariaDaBaseVezesOsDiasDaJanela() {
		// 730 unidades em 365 dias = 2 por dia; janela de 10 dias → 20
		assertThat(ComparativoDataService.esperado(BigDecimal.valueOf(730), 365, 10, 1)).isEqualByComparingTo("20.0");
	}

	@Test
	void variacaoComparaAJanelaComOEsperado() {
		// esperado 20: vendeu 30 → +50%; vendeu 0 → −100%
		assertThat(ComparativoDataService.variacao(BigDecimal.valueOf(30), BigDecimal.valueOf(730), 365, 10))
				.isEqualByComparingTo("50.0");
		assertThat(ComparativoDataService.variacao(BigDecimal.ZERO, BigDecimal.valueOf(730), 365, 10))
				.isEqualByComparingTo("-100.0");
	}

	@Test
	void variacaoENulaQuandoOEsperadoEZero() {
		// Categoria sem venda na base: sem base de comparação (e sem divisão por zero)
		assertThat(ComparativoDataService.variacao(BigDecimal.valueOf(5), BigDecimal.ZERO, 365, 10)).isNull();
		assertThat(ComparativoDataService.variacao(BigDecimal.ZERO, BigDecimal.ZERO, 365, 10)).isNull();
	}

	@Test
	void variacaoNaoArredondaOEsperadoAntesDaConta() {
		// 1 unidade em 365 dias, janela de 10: esperado 0,027 (arredondado daria 0,0), mas há base: variação existe
		assertThat(ComparativoDataService.esperado(BigDecimal.ONE, 365, 10, 1)).isEqualByComparingTo("0.0");
		assertThat(ComparativoDataService.variacao(BigDecimal.ONE, BigDecimal.ONE, 365, 10)).isEqualByComparingTo("3550.0");
	}

}

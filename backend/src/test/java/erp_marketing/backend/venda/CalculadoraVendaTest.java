package erp_marketing.backend.venda;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.venda.dto.ItemVendaRequest;
import erp_marketing.backend.venda.service.CalculadoraVenda;

/** RF32: total = Σ (quantidade × preço unitário − desconto), desconto em R$ sobre a linha. */
class CalculadoraVendaTest {

	@Test
	void somaAsLinhasDescontandoODescontoDeCadaUma() {
		List<ItemVendaRequest> itens = List.of(
				item(3, "10.00", "5.00"), // 30,00 − 5,00 = 25,00
				item(2, "19.90", null), // 39,80
				item(1, "0.99", "0.99")); // 0,00
		assertThat(CalculadoraVenda.total(itens)).isEqualByComparingTo("64.80");
	}

	@Test
	void totalTemSempreDuasCasasDecimais() {
		assertThat(CalculadoraVenda.total(List.of(item(1, "7", null))).scale()).isEqualTo(2);
		assertThat(CalculadoraVenda.total(List.of())).isEqualByComparingTo("0.00");
	}

	@Test
	void descontoNaoPodePassarDoValorDaLinha() {
		assertThat(CalculadoraVenda.descontoValido(2, new BigDecimal("10.00"), new BigDecimal("20.00"))).isTrue();
		assertThat(CalculadoraVenda.descontoValido(2, new BigDecimal("10.00"), new BigDecimal("20.01"))).isFalse();
		assertThat(CalculadoraVenda.descontoValido(2, new BigDecimal("10.00"), null)).isTrue();
	}

	private static ItemVendaRequest item(int quantidade, String preco, String desconto) {
		return new ItemVendaRequest(1L, quantidade, new BigDecimal(preco),
				desconto == null ? null : new BigDecimal(desconto));
	}

}

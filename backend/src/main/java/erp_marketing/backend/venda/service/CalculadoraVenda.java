package erp_marketing.backend.venda.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

import erp_marketing.backend.venda.dto.ItemVendaRequest;

/**
 * Cálculo do total da venda (RF32): Σ (quantidade × preço unitário − desconto).
 * O desconto é um valor em R$ sobre a linha inteira. Sem acesso ao banco, para ser testado isoladamente.
 */
public final class CalculadoraVenda {

	private CalculadoraVenda() {
	}

	/** Valor bruto da linha: quantidade × preço unitário. */
	public static BigDecimal bruto(int quantidade, BigDecimal precoUnitario) {
		return precoUnitario.multiply(BigDecimal.valueOf(quantidade)).setScale(2, RoundingMode.HALF_UP);
	}

	/** Subtotal da linha: bruto − desconto (desconto nulo = zero). */
	public static BigDecimal subtotal(int quantidade, BigDecimal precoUnitario, BigDecimal desconto) {
		return bruto(quantidade, precoUnitario).subtract(desconto == null ? BigDecimal.ZERO : desconto)
				.setScale(2, RoundingMode.HALF_UP);
	}

	/** O desconto não pode ser maior que o valor bruto da linha (mesma regra do CHECK ck_item_venda_desconto). */
	public static boolean descontoValido(int quantidade, BigDecimal precoUnitario, BigDecimal desconto) {
		return desconto == null || desconto.compareTo(bruto(quantidade, precoUnitario)) <= 0;
	}

	/** Total da venda: soma dos subtotais das linhas. */
	public static BigDecimal total(List<ItemVendaRequest> itens) {
		return itens.stream()
				.map(i -> subtotal(i.quantidade(), i.precoUnitario(), i.desconto()))
				.reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
	}

}

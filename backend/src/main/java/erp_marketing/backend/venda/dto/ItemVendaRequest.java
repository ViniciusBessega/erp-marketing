package erp_marketing.backend.venda.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * Item da venda (RF31). O preço unitário tem de ser o do produto na data da venda (promocional só dentro do período,
 * RN12); o desconto (opcional) é em R$ sobre a linha inteira.
 */
public record ItemVendaRequest(
		@NotNull(message = "Escolha o produto.") Long produtoId,
		@NotNull(message = "Informe a quantidade.") @Positive(message = "A quantidade deve ser maior que zero.") Integer quantidade,
		@NotNull(message = "Informe o preço unitário.") @PositiveOrZero(message = "O preço unitário não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais no preço.") BigDecimal precoUnitario,
		@PositiveOrZero(message = "O desconto não pode ser negativo.")
		@Digits(integer = 10, fraction = 2, message = "Use no máximo 2 casas decimais no desconto.") BigDecimal desconto) {
}

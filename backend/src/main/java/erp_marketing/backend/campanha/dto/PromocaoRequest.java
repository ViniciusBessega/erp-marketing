package erp_marketing.backend.campanha.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * A promoção que o Administrador grava no produto a partir da proposta da IA, já revisada por ele: preço e
 * período. O preço precisa ficar abaixo do preço normal (CHECK ck_produto_promocao).
 */
public record PromocaoRequest(
		@NotNull(message = "Informe o preço promocional.")
		@Positive(message = "O preço promocional deve ser maior que zero.")
		@Digits(integer = 10, fraction = 2, message = "O preço promocional pode ter até 2 casas decimais.")
		BigDecimal precoPromocional,
		@NotNull(message = "Informe o primeiro dia da promoção.") LocalDate inicio,
		@NotNull(message = "Informe o último dia da promoção.") LocalDate fim) {
}

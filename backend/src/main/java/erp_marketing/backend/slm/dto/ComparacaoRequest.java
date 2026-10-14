package erp_marketing.backend.slm.dto;

import java.math.BigDecimal;
import java.util.List;

import erp_marketing.backend.campanha.dto.CampanhaRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Pedido de comparação de modelos: o mesmo pedido de briefing (igual ao da tela de campanha), rodado em cada
 * modelo, "repeticoes" vezes, com a mesma temperatura.
 */
public record ComparacaoRequest(
		@NotEmpty(message = "Escolha ao menos um modelo.") @Size(max = 5, message = "Compare no máximo 5 modelos.")
		List<@NotBlank String> modelos,
		@NotNull(message = "Informe as repetições.") @Min(value = 1, message = "Mínimo de 1 repetição.")
		@Max(value = 10, message = "Máximo de 10 repetições.") Integer repeticoes,
		@NotNull(message = "Informe a temperatura.") @DecimalMin(value = "0", message = "A temperatura vai de 0 a 2.")
		@DecimalMax(value = "2", message = "A temperatura vai de 0 a 2.") BigDecimal temperatura,
		@NotNull(message = "Informe o pedido de briefing.") @Valid CampanhaRequest pedido) {
}

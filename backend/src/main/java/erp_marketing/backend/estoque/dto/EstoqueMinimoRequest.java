package erp_marketing.backend.estoque.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/** Estoque mínimo do produto na loja (RF22). Zero = sem alerta. */
public record EstoqueMinimoRequest(
		@NotNull(message = "Informe o estoque mínimo.") @PositiveOrZero(message = "O estoque mínimo não pode ser negativo.") Integer estoqueMinimo) {
}

package erp_marketing.backend.estoque.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Ajuste por contagem (RF23): o usuário informa o saldo contado; o sistema calcula a diferença. */
public record AjusteRequest(
		@NotNull(message = "Escolha o produto.") Long produtoId,
		@NotNull(message = "Escolha a loja.") Long lojaId,
		@NotNull(message = "Informe o saldo contado.") @PositiveOrZero(message = "O saldo contado não pode ser negativo.") Integer saldoContado,
		@NotBlank(message = "Informe o motivo do ajuste.") @Size(max = 255, message = "O motivo deve ter até 255 caracteres.") String motivo) {
}

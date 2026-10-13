package erp_marketing.backend.estoque.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Entrada de mercadoria (RF23). */
public record EntradaRequest(
		@NotNull(message = "Escolha o produto.") Long produtoId,
		@NotNull(message = "Escolha a loja.") Long lojaId,
		@NotNull(message = "Informe a quantidade.") @Positive(message = "A quantidade da entrada deve ser maior que zero.") Integer quantidade,
		@Size(max = 255, message = "A observação deve ter até 255 caracteres.") String observacao) {
}

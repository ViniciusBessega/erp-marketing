package erp_marketing.backend.catalogo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nova categoria. Sem pai = categoria raiz. O pai não muda depois da criação. */
public record CategoriaRequest(
		@NotBlank(message = "Informe o nome da categoria.") @Size(max = 100, message = "O nome deve ter até 100 caracteres.") String nome,
		Long categoriaPaiId) {
}

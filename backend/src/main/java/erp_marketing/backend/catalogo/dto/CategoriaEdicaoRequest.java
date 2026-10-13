package erp_marketing.backend.catalogo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Renomear categoria. */
public record CategoriaEdicaoRequest(
		@NotBlank(message = "Informe o nome da categoria.") @Size(max = 100, message = "O nome deve ter até 100 caracteres.") String nome) {
}

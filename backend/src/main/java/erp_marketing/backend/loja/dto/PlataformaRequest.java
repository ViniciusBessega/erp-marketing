package erp_marketing.backend.loja.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Plataforma ativa da loja. Com id = plataforma já existente; sem id = nova. */
public record PlataformaRequest(
		Long id,
		@NotBlank(message = "Informe o nome da plataforma.") @Size(max = 80, message = "O nome da plataforma deve ter até 80 caracteres.") String nome,
		@NotBlank(message = "Informe o link da plataforma.") @Size(max = 255, message = "O link deve ter até 255 caracteres.")
		@Pattern(regexp = "^https?://\\S+$", message = "O link da plataforma deve começar com https://") String link) {
}

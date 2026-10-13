package erp_marketing.backend.empresa.dto;

import java.util.List;

import erp_marketing.backend.empresa.entity.TomVoz;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/** Identidade visual (RF09, RF10): slogan, tom de voz e cores. A lista de cores substitui a anterior. */
public record IdentidadeVisualRequest(
		@Size(max = 150, message = "O slogan deve ter até 150 caracteres.") String slogan,
		TomVoz tomVoz,
		String tomVozDescricao,
		@Valid List<CorDto> cores) {
}

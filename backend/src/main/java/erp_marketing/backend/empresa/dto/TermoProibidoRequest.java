package erp_marketing.backend.empresa.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TermoProibidoRequest(
		@NotBlank(message = "Informe o termo.") @Size(max = 100, message = "O termo deve ter até 100 caracteres.") String termo) {
}

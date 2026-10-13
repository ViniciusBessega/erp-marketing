package erp_marketing.backend.acesso.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
		@NotBlank(message = "Informe o login.") String login,
		@NotBlank(message = "Informe a senha.") String senha) {
}

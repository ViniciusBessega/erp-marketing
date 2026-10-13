package erp_marketing.backend.acesso.dto;

import erp_marketing.backend.acesso.entity.Perfil;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UsuarioEdicaoRequest(
		@NotBlank(message = "Informe o nome.") @Size(max = 120, message = "O nome deve ter até 120 caracteres.") String nome,
		@NotBlank(message = "Informe o login.") @Size(max = 60, message = "O login deve ter até 60 caracteres.") String login,
		@NotNull(message = "Informe o perfil.") Perfil perfil) {
}

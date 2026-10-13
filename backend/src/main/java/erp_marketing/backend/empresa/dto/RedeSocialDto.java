package erp_marketing.backend.empresa.dto;

import erp_marketing.backend.empresa.entity.RedeSocialEmpresa;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Rede social enviada pela tela. Em Instagram, Facebook e TikTok, "endereco" é o perfil
 * (com ou sem @); em OUTRA, é o link completo. O formato é conferido no EmpresaService.
 */
public record RedeSocialDto(
		@NotNull(message = "Informe a rede social.") RedeSocialEmpresa rede,
		@NotBlank(message = "Informe o perfil ou link.") @Size(max = 255, message = "O perfil ou link deve ter até 255 caracteres.") String endereco) {
}

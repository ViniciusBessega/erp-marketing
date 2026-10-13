package erp_marketing.backend.empresa.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Dados da empresa (RF07). A lista de redes substitui a anterior. */
public record EmpresaDadosRequest(
		@NotBlank(message = "Informe o nome da empresa.") @Size(max = 150, message = "O nome deve ter até 150 caracteres.") String nome,
		@Size(max = 100, message = "O segmento deve ter até 100 caracteres.") String segmento,
		String descricao,
		String publicoAlvo,
		@Valid List<RedeSocialDto> redesSociais) {
}

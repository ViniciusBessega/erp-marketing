package erp_marketing.backend.empresa.dto;

import erp_marketing.backend.empresa.entity.CorMarca;
import erp_marketing.backend.empresa.entity.PapelCor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Cor da marca, usada tanto na entrada quanto na saída. */
public record CorDto(
		@NotNull(message = "Informe o papel da cor.") PapelCor papel,
		@NotBlank(message = "Informe a cor.") @Pattern(regexp = "^#[0-9A-Fa-f]{6}$", message = "A cor deve estar no formato #RRGGBB.") String hex) {

	public static CorDto de(CorMarca c) {
		return new CorDto(c.getPapel(), c.getHex());
	}

}

package erp_marketing.backend.campanha.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Legenda editada pelo usuário (RF54). 2.200 caracteres é o limite de legenda do Instagram. */
public record LegendaRequest(@NotBlank(message = "Informe a legenda.")
		@Size(max = 2200, message = "A legenda pode ter no máximo 2.200 caracteres.") String legenda) {
}

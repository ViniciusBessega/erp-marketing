package erp_marketing.backend.slm.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/** Avaliação humana de uma execução da comparação. Tudo opcional: nulo = ainda não avaliado. */
public record AvaliacaoRequest(
		@Min(value = 1, message = "As notas vão de 1 a 5.") @Max(value = 5, message = "As notas vão de 1 a 5.")
		Short notaAderenciaDados,
		@Min(value = 1, message = "As notas vão de 1 a 5.") @Max(value = 5, message = "As notas vão de 1 a 5.")
		Short notaCoerenciaCanal,
		@Min(value = 1, message = "As notas vão de 1 a 5.") @Max(value = 5, message = "As notas vão de 1 a 5.")
		Short notaQualidadeTexto,
		@Size(max = 2000, message = "A observação pode ter no máximo 2000 caracteres.") String observacao) {
}

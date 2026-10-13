package erp_marketing.backend.calendario.dto;

import erp_marketing.backend.calendario.entity.TipoRegra;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Cadastro de data comemorativa (RF41). Os campos da regra são opcionais aqui porque dependem do tipo:
 * FIXA usa dia e mês; N_ESIMO_DIA_SEMANA usa ordem, dia da semana e mês; as móveis não usam nenhum.
 * O serviço confere a combinação e descarta os campos que a regra não usa.
 */
public record DataComemorativaRequest(
		@NotBlank(message = "Informe o nome da data.") @Size(max = 100, message = "O nome deve ter até 100 caracteres.") String nome,
		@NotNull(message = "Informe o tipo de regra.") TipoRegra tipoRegra,
		@Min(value = 1, message = "O dia deve ser de 1 a 31.") @Max(value = 31, message = "O dia deve ser de 1 a 31.") Integer dia,
		@Min(value = 1, message = "O mês deve ser de 1 a 12.") @Max(value = 12, message = "O mês deve ser de 1 a 12.") Integer mes,
		@Min(value = 1, message = "A ordem deve ser de 1 a 5.") @Max(value = 5, message = "A ordem deve ser de 1 a 5.") Integer ordemSemana,
		@Min(value = 1, message = "O dia da semana deve ser de 1 (segunda) a 7 (domingo).") @Max(value = 7, message = "O dia da semana deve ser de 1 (segunda) a 7 (domingo).") Integer diaSemana,
		@NotNull(message = "Informe a antecedência em dias.") @Positive(message = "A antecedência deve ser maior que zero.") @Max(value = 365, message = "A antecedência deve ser de até 365 dias.") Integer antecedenciaDias) {
}

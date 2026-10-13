package erp_marketing.backend.calendario.dto;

import java.time.LocalDate;

import erp_marketing.backend.calendario.entity.TipoRegra;

/**
 * Uma data comemorativa num ano específico (RF43).
 * inicioCampanha = data − antecedência: a partir desse dia a data entra na janela da rotina (RF44).
 * diasAte = dias da data de referência até a ocorrência (negativo se já passou).
 */
public record OcorrenciaResponse(Long dataComemorativaId, String nome, TipoRegra tipoRegra, String descricaoRegra,
		LocalDate data, LocalDate inicioCampanha, int antecedenciaDias, long diasAte) {
}

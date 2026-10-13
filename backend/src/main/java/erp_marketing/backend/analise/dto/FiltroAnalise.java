package erp_marketing.backend.analise.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.venda.entity.CanalVenda;

/**
 * Filtros das análises. Todos opcionais: sem período, vale dos últimos 12 meses (do dia 1º do mês, 11 meses
 * atrás, até hoje). O construtor já devolve o filtro com as datas preenchidas e validadas.
 */
public record FiltroAnalise(LocalDate dataInicio, LocalDate dataFim, Long lojaId, CanalVenda canal) {

	public FiltroAnalise {
		if (dataFim == null) {
			dataFim = LocalDate.now();
		}
		if (dataInicio == null) {
			dataInicio = dataFim.minusMonths(11).withDayOfMonth(1);
		}
		if (dataFim.isBefore(dataInicio)) {
			throw new NegocioException("A data final do período não pode ser anterior à inicial.");
		}
	}

	/** Início do período: meia-noite do primeiro dia. */
	public LocalDateTime inicio() {
		return dataInicio.atStartOfDay();
	}

	/** Fim do período, exclusivo: meia-noite do dia seguinte à data final, para incluir o último dia inteiro. */
	public LocalDateTime fimExclusivo() {
		return dataFim.plusDays(1).atStartOfDay();
	}

}

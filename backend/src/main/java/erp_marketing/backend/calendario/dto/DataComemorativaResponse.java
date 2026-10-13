package erp_marketing.backend.calendario.dto;

import java.time.LocalDate;

import erp_marketing.backend.calendario.entity.DataComemorativa;
import erp_marketing.backend.calendario.entity.TipoRegra;
import erp_marketing.backend.calendario.service.CalculadoraDatas;
import erp_marketing.backend.calendario.service.DescricaoRegra;

/** Data comemorativa com a regra em texto e a próxima ocorrência já calculada (nunca gravada, RN22). */
public record DataComemorativaResponse(Long id, String nome, TipoRegra tipoRegra, Short dia, Short mes,
		Short ordemSemana, Short diaSemana, int antecedenciaDias, boolean padraoSistema, boolean ativo,
		String descricaoRegra, LocalDate proximaOcorrencia) {

	public static DataComemorativaResponse de(DataComemorativa d, LocalDate hoje) {
		return new DataComemorativaResponse(d.getId(), d.getNome(), d.getTipoRegra(), d.getDia(), d.getMes(),
				d.getOrdemSemana(), d.getDiaSemana(), d.getAntecedenciaDias(), d.isPadraoSistema(), d.isAtivo(),
				DescricaoRegra.de(d), CalculadoraDatas.proximaOcorrencia(d, hoje));
	}

}

package erp_marketing.backend.calendario.service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.analise.dto.ComparativoDataResponse;
import erp_marketing.backend.analise.service.ComparativoDataService;
import erp_marketing.backend.calendario.dto.OcorrenciaResponse;
import erp_marketing.backend.calendario.dto.OportunidadeResponse;
import erp_marketing.backend.calendario.entity.DataComemorativa;
import erp_marketing.backend.calendario.repository.DataComemorativaRepository;

/**
 * RF44 e RF45: quais datas comemorativas estão dentro da janela de antecedência numa data de referência e como
 * foram as vendas por categoria na mesma data do ano anterior.
 */
@Service
public class OportunidadeService {

	private final DataComemorativaRepository repository;
	private final DataComemorativaService dataComemorativaService;
	private final ComparativoDataService comparativoDataService;

	public OportunidadeService(DataComemorativaRepository repository,
			DataComemorativaService dataComemorativaService, ComparativoDataService comparativoDataService) {
		this.repository = repository;
		this.dataComemorativaService = dataComemorativaService;
		this.comparativoDataService = comparativoDataService;
	}

	/**
	 * Datas ativas cuja próxima ocorrência cai entre a referência e referência + antecedência (inclusive),
	 * da mais próxima para a mais distante.
	 */
	@Transactional(readOnly = true)
	public List<OportunidadeResponse> oportunidades(LocalDate referencia, Long lojaId) {
		return repository.findByAtivoTrue().stream()
				.filter(d -> dentroDaJanela(d, referencia))
				.map(d -> {
					LocalDate data = CalculadoraDatas.proximaOcorrencia(d, referencia);
					return new OportunidadeResponse(DataComemorativaService.ocorrencia(d, data, referencia),
							comparativo(d, data.getYear(), lojaId));
				})
				.sorted(Comparator.comparing(o -> o.ocorrencia().data()))
				.toList();
	}

	/** RF45 de uma data específica: a ocorrência no ano informado comparada com a do ano anterior. */
	@Transactional(readOnly = true)
	public OportunidadeResponse comparativo(Long dataComemorativaId, int ano, Long lojaId) {
		DataComemorativa d = dataComemorativaService.obter(dataComemorativaId);
		LocalDate data = CalculadoraDatas.ocorrencia(d, ano);
		OcorrenciaResponse ocorrencia = DataComemorativaService.ocorrencia(d, data, LocalDate.now());
		return new OportunidadeResponse(ocorrencia, comparativo(d, ano, lojaId));
	}

	static boolean dentroDaJanela(DataComemorativa d, LocalDate referencia) {
		LocalDate proxima = CalculadoraDatas.proximaOcorrencia(d, referencia);
		return !proxima.isAfter(referencia.plusDays(d.getAntecedenciaDias()));
	}

	private ComparativoDataResponse comparativo(DataComemorativa d, int ano, Long lojaId) {
		LocalDate anoAnterior = CalculadoraDatas.ocorrencia(d, ano - 1);
		return comparativoDataService.comparar(anoAnterior, d.getAntecedenciaDias(), lojaId);
	}

}

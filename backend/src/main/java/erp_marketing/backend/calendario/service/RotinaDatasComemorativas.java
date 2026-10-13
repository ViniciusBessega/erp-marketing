package erp_marketing.backend.calendario.service;

import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import erp_marketing.backend.calendario.dto.OportunidadeResponse;

/**
 * RF44: rotina diária que identifica as datas comemorativas dentro da janela de antecedência.
 * Nesta etapa só registra no log o que encontrou (a tela consulta as oportunidades ao vivo). Na etapa 7 é aqui
 * que cada oportunidade vira uma sugestão de campanha da SLM (origem DATA_COMEMORATIVA), sem duplicar a da mesma
 * ocorrência. O horário vem de app.calendario.cron (padrão: todo dia às 6h).
 */
@Component
public class RotinaDatasComemorativas {

	private static final Logger log = LoggerFactory.getLogger(RotinaDatasComemorativas.class);

	private final OportunidadeService oportunidadeService;

	public RotinaDatasComemorativas(OportunidadeService oportunidadeService) {
		this.oportunidadeService = oportunidadeService;
	}

	@Scheduled(cron = "${app.calendario.cron:0 0 6 * * *}")
	public void executar() {
		LocalDate hoje = LocalDate.now();
		List<OportunidadeResponse> oportunidades = oportunidadeService.oportunidades(hoje, null);
		if (oportunidades.isEmpty()) {
			log.info("Calendário comercial: nenhuma data comemorativa na janela de antecedência em {}.", hoje);
			return;
		}
		for (OportunidadeResponse o : oportunidades) {
			log.info("Calendário comercial: {} em {} (faltam {} dias){}.", o.ocorrencia().nome(),
					o.ocorrencia().data(), o.ocorrencia().diasAte(),
					o.comparativo().semHistorico() ? ", sem histórico de vendas na mesma data do ano anterior" : "");
		}
	}

}

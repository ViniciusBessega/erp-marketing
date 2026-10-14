package erp_marketing.backend.calendario.service;

import java.time.LocalDate;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import erp_marketing.backend.campanha.dto.ResultadoRotina;
import erp_marketing.backend.campanha.service.CampanhaService;

/**
 * RF44: rotina diária que identifica as datas comemorativas dentro da janela de antecedência e, para cada uma e
 * cada loja ativa, deixa pronta uma campanha em rascunho com o briefing da SLM (origem DATA_COMEMORATIVA), sem
 * duplicar a da mesma ocorrência. O horário vem de app.calendario.cron (padrão: todo dia às 6h).
 * O ERP decide QUANDO; a SLM decide O QUÊ (RN22).
 */
@Component
public class RotinaDatasComemorativas {

	private static final Logger log = LoggerFactory.getLogger(RotinaDatasComemorativas.class);

	private final CampanhaService campanhaService;

	public RotinaDatasComemorativas(CampanhaService campanhaService) {
		this.campanhaService = campanhaService;
	}

	@Scheduled(cron = "${app.calendario.cron:0 0 6 * * *}")
	public void executar() {
		LocalDate hoje = LocalDate.now();
		List<ResultadoRotina> resultados = campanhaService.executarRotinaDatas(hoje);
		if (resultados.isEmpty()) {
			log.info("Calendário comercial: nenhuma data comemorativa na janela de antecedência em {}.", hoje);
			return;
		}
		for (ResultadoRotina r : resultados) {
			log.info("Calendário comercial: {} ({}) na loja {}: {}{}.", r.dataComemorativa(), r.data(), r.lojaNome(),
					r.situacao(), r.mensagem() != null ? " – " + r.mensagem() : "");
		}
	}

}

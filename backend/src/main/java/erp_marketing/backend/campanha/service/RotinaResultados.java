package erp_marketing.backend.campanha.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * RF60: rotina diária que mede o resultado das campanhas publicadas cuja janela de N dias depois da publicação
 * terminou. O horário vem de app.resultados.cron (padrão: todo dia às 6h30, depois da rotina do calendário).
 */
@Component
public class RotinaResultados {

	private static final Logger log = LoggerFactory.getLogger(RotinaResultados.class);

	private final ResultadoCampanhaService resultadoService;

	public RotinaResultados(ResultadoCampanhaService resultadoService) {
		this.resultadoService = resultadoService;
	}

	@Scheduled(cron = "${app.resultados.cron:0 30 6 * * *}")
	public void executar() {
		ResultadoCampanhaService.Medicao medicao = resultadoService.medirPendentes();
		log.info("Resultados das campanhas: {} medida(s) agora, {} ainda dentro da janela.", medicao.medidas(),
				medicao.aguardando());
	}

}

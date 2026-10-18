package erp_marketing.backend.iaexterna;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propriedades app.ia-externa.* do application.properties (valores vindos do .env).
 *
 * @param provedor                "falso" (padrão) ou "gemini"
 * @param modelo                  modelo do Gemini, que vai na URL
 * @param apiKey                  chave da API; nunca vai para log, banco ou resposta (RNF05)
 * @param url                     endereço base da API do Gemini
 * @param timeoutSegundos         tempo limite de cada chamada
 * @param novasTentativas         quantas vezes repetir uma falha passageira (RNF10)
 * @param esperaNovaTentativaMs   espera antes da primeira nova tentativa (dobra a cada uma)
 * @param falso                   opções do provedor falso
 */
@ConfigurationProperties("app.ia-externa")
public record PropriedadesIaExterna(String provedor, String modelo, String apiKey, String url, int timeoutSegundos,
		int novasTentativas, long esperaNovaTentativaMs, Falso falso) {

	/** @param simular qual comportamento do Gemini o gerador falso imita */
	public record Falso(SimulacaoFalso simular) {
	}

	public Duration timeout() {
		return Duration.ofSeconds(timeoutSegundos);
	}

	public SimulacaoFalso simulacao() {
		return falso == null || falso.simular() == null ? SimulacaoFalso.NENHUM : falso.simular();
	}

}

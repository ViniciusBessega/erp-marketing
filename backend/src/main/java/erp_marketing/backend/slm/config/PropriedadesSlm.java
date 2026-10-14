package erp_marketing.backend.slm.config;

import java.math.BigDecimal;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Parâmetros técnicos da SLM (application.properties, prefixo app.slm). O nome do modelo NÃO fica aqui:
 * ele vem de configuracao.modelo_slm, que o Administrador troca na tela de configurações.
 *
 * @param url                    endereço do Ollama (variável OLLAMA_URL)
 * @param timeoutSegundos        tempo máximo de uma resposta de sugestão ou briefing (trava contra travamento; o RNF07 é medido em contexto_slm.duracao_ms)
 * @param timeoutLongoSegundos   tempo máximo na carga inicial e na comparação, que incluem carregar o modelo
 * @param numCtx                 tamanho da janela de contexto pedida ao Ollama, em tokens
 * @param temperatura            temperatura dos envios normais (a comparação define a dela)
 * @param keepAlive              quanto tempo o Ollama mantém o modelo carregado na memória depois de responder
 * @param cargaInicialAutomatica se a carga inicial (RF46) roda sozinha ao ligar o sistema
 * @param diasAtualizarCarga     depois de quantos dias a tela sugere refazer a carga inicial
 */
@ConfigurationProperties("app.slm")
public record PropriedadesSlm(String url, int timeoutSegundos, int timeoutLongoSegundos, int numCtx,
		BigDecimal temperatura, String keepAlive, boolean cargaInicialAutomatica, int diasAtualizarCarga) {

	public Duration timeout() {
		return Duration.ofSeconds(timeoutSegundos);
	}

	public Duration timeoutLongo() {
		return Duration.ofSeconds(timeoutLongoSegundos);
	}

}

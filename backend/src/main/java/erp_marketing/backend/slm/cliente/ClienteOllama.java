package erp_marketing.backend.slm.cliente;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import erp_marketing.backend.slm.config.PropriedadesSlm;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cliente HTTP do Ollama (sem Spring AI): POST /api/chat para conversar e GET /api/tags para listar os modelos.
 * O corpo é montado e lido como texto JSON pelo próprio JsonMapper, para gravar exatamente o que foi enviado.
 */
@Component
public class ClienteOllama implements ModeloLinguagem {

	private static final Logger log = LoggerFactory.getLogger(ClienteOllama.class);
	private static final long NANOS_POR_MS = 1_000_000L;

	private final PropriedadesSlm propriedades;
	private final JsonMapper jsonMapper;
	/** Um RestClient por tempo limite (o de briefing é curto; o da carga inicial e da comparação, longo). */
	private final Map<Duration, RestClient> clientes = new ConcurrentHashMap<>();

	public ClienteOllama(PropriedadesSlm propriedades, JsonMapper jsonMapper) {
		this.propriedades = propriedades;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public RespostaModelo conversar(PedidoModelo pedido) {
		Map<String, Object> corpo = pedido.corpoOllama();
		long inicio = System.nanoTime();
		String texto;
		try {
			texto = postarChat(pedido, corpo);
		} catch (HttpClientErrorException e) {
			// Modelos sem modo de raciocínio (gemma3, llama3.2) podem recusar o campo "think": reenvia sem ele
			if (e.getStatusCode().value() == 400 && e.getResponseBodyAsString().contains("think")) {
				log.info("O modelo {} não aceita o parâmetro think; reenviando sem ele.", pedido.modelo());
				corpo.remove("think");
				texto = postarChat(pedido, corpo);
			} else {
				throw traduzir(e, pedido);
			}
		}
		long duracaoMs = (System.nanoTime() - inicio) / NANOS_POR_MS;
		return ler(texto, duracaoMs);
	}

	@Override
	public List<String> modelosInstalados() {
		try {
			String texto = cliente(Duration.ofSeconds(5)).get().uri("/api/tags").retrieve().body(String.class);
			List<String> nomes = new ArrayList<>();
			for (JsonNode modelo : jsonMapper.readTree(texto).path("models")) {
				nomes.add(modelo.path("name").asString());
			}
			return nomes;
		} catch (ResourceAccessException e) {
			throw foraDoAr();
		}
	}

	private String postarChat(PedidoModelo pedido, Map<String, Object> corpo) {
		try {
			return cliente(pedido.timeout()).post().uri("/api/chat")
					.contentType(MediaType.APPLICATION_JSON)
					.body(jsonMapper.writeValueAsString(corpo))
					.retrieve()
					.body(String.class);
		} catch (ResourceAccessException e) {
			// Erro de rede: ou o Ollama não está no ar, ou a resposta passou do tempo limite
			if (ehTempoEsgotado(e)) {
				throw new FalhaSlmException(HttpStatus.GATEWAY_TIMEOUT, "A IA interna não respondeu em "
						+ pedido.timeout().toSeconds() + " segundos. Se foi a primeira chamada depois de ligar o "
						+ "sistema, o modelo pode estar sendo carregado na memória: tente de novo em instantes.");
			}
			throw foraDoAr();
		}
	}

	/** Lê a resposta do /api/chat: o texto gerado fica em message.content; as durações vêm em nanossegundos. */
	private RespostaModelo ler(String texto, long duracaoMs) {
		JsonNode json = jsonMapper.readTree(texto);
		JsonNode cargaNs = json.path("load_duration");
		JsonNode tokensEntrada = json.path("prompt_eval_count");
		JsonNode tokensSaida = json.path("eval_count");
		long geracaoNs = json.path("eval_duration").asLong(0);
		BigDecimal tokensPorSegundo = null;
		if (!tokensSaida.isMissingNode() && geracaoNs > 0) {
			tokensPorSegundo = BigDecimal.valueOf(tokensSaida.asLong() * 1_000_000_000L)
					.divide(BigDecimal.valueOf(geracaoNs), 2, RoundingMode.HALF_UP);
		}
		return new RespostaModelo(json.path("message").path("content").asString(""), duracaoMs,
				cargaNs.isMissingNode() ? null : cargaNs.asLong() / NANOS_POR_MS,
				tokensEntrada.isMissingNode() ? null : tokensEntrada.asInt(),
				tokensSaida.isMissingNode() ? null : tokensSaida.asInt(), tokensPorSegundo);
	}

	private FalhaSlmException traduzir(RestClientResponseException e, PedidoModelo pedido) {
		String corpo = e.getResponseBodyAsString();
		if (e.getStatusCode().value() == 404 && corpo.contains("not found")) {
			return new FalhaSlmException(HttpStatus.UNPROCESSABLE_CONTENT, "O modelo \"" + pedido.modelo()
					+ "\" não está instalado no Ollama. Instale com: docker compose exec slm ollama pull "
					+ pedido.modelo());
		}
		log.warn("Ollama respondeu {}: {}", e.getStatusCode(), corpo);
		return new FalhaSlmException(HttpStatus.BAD_GATEWAY,
				"A IA interna recusou o pedido (HTTP " + e.getStatusCode().value() + "): " + corpo);
	}

	private FalhaSlmException foraDoAr() {
		return new FalhaSlmException(HttpStatus.SERVICE_UNAVAILABLE, "Não foi possível falar com a IA interna "
				+ "(Ollama) em " + propriedades.url() + ". Verifique se o container \"slm\" está rodando.");
	}

	private static boolean ehTempoEsgotado(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof java.net.http.HttpTimeoutException || t instanceof java.net.SocketTimeoutException) {
				return true;
			}
		}
		return false;
	}

	private RestClient cliente(Duration timeout) {
		return clientes.computeIfAbsent(timeout, t -> {
			HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
			JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
			fabrica.setReadTimeout(t);
			return RestClient.builder().baseUrl(propriedades.url()).requestFactory(fabrica).build();
		});
	}

}

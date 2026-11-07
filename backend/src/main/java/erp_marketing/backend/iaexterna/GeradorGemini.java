package erp_marketing.backend.iaexterna;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import erp_marketing.backend.comum.erro.NegocioException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * IA externa real: Google Gemini, API generateContent (provedor "gemini").
 * <p>
 * POST {url}/models/{modelo}:generateContent com a chave no header x-goog-api-key (nunca na URL, nunca em log).
 * O corpo tem uma parte de texto (o prompt) e, se o produto tem foto, uma parte inlineData com a foto em base64;
 * generationConfig pede texto e imagem na proporção do formato (RN30). A legenda volta na parte "text" e a imagem
 * na parte "inlineData".
 */
@Component
@ConditionalOnProperty(name = "app.ia-externa.provedor", havingValue = "gemini")
public class GeradorGemini implements GeradorConteudoExterno {

	private static final Logger log = LoggerFactory.getLogger(GeradorGemini.class);
	private static final String HEADER_CHAVE = "x-goog-api-key";

	private final PropriedadesIaExterna propriedades;
	private final JsonMapper jsonMapper;
	private final RestClient restClient;

	public GeradorGemini(PropriedadesIaExterna propriedades, JsonMapper jsonMapper) {
		this.propriedades = propriedades;
		this.jsonMapper = jsonMapper;
		HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
		JdkClientHttpRequestFactory fabrica = new JdkClientHttpRequestFactory(http);
		fabrica.setReadTimeout(propriedades.timeout());
		this.restClient = RestClient.builder().baseUrl(propriedades.url()).requestFactory(fabrica).build();
	}

	@Override
	public String provedor() {
		String nome = "gemini:" + propriedades.modelo();
		return nome.length() > 50 ? nome.substring(0, 50) : nome;
	}

	@Override
	public void verificarConfiguracao() {
		if (!StringUtils.hasText(propriedades.apiKey())) {
			throw new NegocioException("A IA externa está configurada para o Gemini, mas a chave não foi informada. "
					+ "Coloque a chave em IA_EXTERNA_API_KEY no arquivo .env e reinicie o sistema (ou volte "
					+ "IA_EXTERNA_PROVEDOR para falso).");
		}
	}

	@Override
	public ConteudoGerado gerar(PedidoConteudo pedido) {
		verificarConfiguracao();
		String resposta = postar(corpo(pedido));
		return ler(resposta, pedido.comImagem());
	}

	/**
	 * O JSON do pedido. Fica num método próprio para o teste conferir exatamente o que é enviado. Cada imagem vai
	 * logo depois de uma parte de texto com o rótulo dela ("[FOTO DO PRODUTO]", "[LOGO DA EMPRESA]"), que é como o
	 * prompt se refere a ela.
	 */
	Map<String, Object> corpo(PedidoConteudo pedido) {
		List<Map<String, Object>> partes = new ArrayList<>();
		partes.add(Map.of("text", pedido.prompt()));
		Map<String, Object> configuracao = new LinkedHashMap<>();
		if (pedido.comImagem()) {
			imagem(partes, PedidoConteudo.ROTULO_PRODUTO, pedido.imagemReferencia(), pedido.mimeReferencia());
			if (pedido.logo() != null) {
				imagem(partes, PedidoConteudo.ROTULO_LOGO, pedido.logo(), "image/png");
			}
			if (pedido.logoAlternativo() != null) {
				imagem(partes, PedidoConteudo.ROTULO_LOGO_ALTERNATIVO, pedido.logoAlternativo(), "image/png");
			}
			configuracao.put("responseModalities", List.of("TEXT", "IMAGE"));
			configuracao.put("imageConfig", Map.of("aspectRatio", pedido.proporcao()));
		} else {
			// RN11: produto sem foto gera só a legenda
			configuracao.put("responseModalities", List.of("TEXT"));
		}
		return Map.of("contents", List.of(Map.of("role", "user", "parts", partes)),
				"generationConfig", configuracao);
	}

	/** Acrescenta o rótulo e a imagem em base64. */
	private static void imagem(List<Map<String, Object>> partes, String rotulo, byte[] bytes, String mime) {
		partes.add(Map.of("text", "[" + rotulo + "]"));
		partes.add(Map.of("inlineData", Map.of("mimeType", mime, "data", Base64.getEncoder().encodeToString(bytes))));
	}

	private String postar(Map<String, Object> corpo) {
		try {
			return restClient.post()
					.uri("/models/{modelo}:generateContent", propriedades.modelo())
					.header(HEADER_CHAVE, propriedades.apiKey())
					.contentType(MediaType.APPLICATION_JSON)
					.body(jsonMapper.writeValueAsString(corpo))
					.retrieve()
					.body(String.class);
		} catch (RestClientResponseException e) {
			throw traduzir(e);
		} catch (ResourceAccessException e) {
			if (ehTempoEsgotado(e)) {
				throw FalhaIaExternaException.tempoEsgotado(propriedades.timeoutSegundos());
			}
			log.warn("Falha de rede ao chamar o Gemini: {}", e.getMessage());
			throw FalhaIaExternaException.semConexao();
		}
	}

	/** Lê candidates[0].content.parts: textos viram a legenda; a parte inlineData é a imagem. */
	private ConteudoGerado ler(String texto, boolean pediuImagem) {
		JsonNode json = jsonMapper.readTree(texto);
		JsonNode candidato = json.path("candidates").path(0);
		if (candidato.isMissingNode()) {
			// Sem candidato: o pedido foi bloqueado pelos filtros de segurança do Google
			throw FalhaIaExternaException.recusado(
					"bloqueio de conteúdo (" + json.path("promptFeedback").path("blockReason").asString("sem motivo") + ")");
		}
		StringBuilder legenda = new StringBuilder();
		byte[] imagem = null;
		String mime = null;
		for (JsonNode parte : candidato.path("content").path("parts")) {
			if (parte.path("thought").asBoolean(false)) {
				continue; // raciocínio interno do modelo, não faz parte da resposta
			}
			if (parte.has("text")) {
				legenda.append(parte.path("text").asString(""));
			}
			JsonNode dados = parte.path("inlineData");
			if (!dados.isMissingNode() && imagem == null) {
				try {
					imagem = Base64.getDecoder().decode(dados.path("data").asString(""));
				} catch (IllegalArgumentException e) {
					throw FalhaIaExternaException.imagemIlegivel();
				}
				mime = dados.path("mimeType").asString("image/png");
			}
		}
		String finishReason = candidato.path("finishReason").asString("");
		if (pediuImagem && imagem == null) {
			throw FalhaIaExternaException.semImagem(finishReason);
		}
		if (imagem != null && !legivel(imagem)) {
			throw FalhaIaExternaException.imagemIlegivel();
		}
		if (legenda.toString().isBlank()) {
			throw FalhaIaExternaException.semLegenda();
		}
		return new ConteudoGerado(legenda.toString().strip(), imagem, pediuImagem ? mime : null);
	}

	/** Traduz o erro HTTP do Google numa mensagem que diz ao usuário o que fazer. */
	private FalhaIaExternaException traduzir(RestClientResponseException e) {
		int status = e.getStatusCode().value();
		String corpo = e.getResponseBodyAsString();
		String mensagem = mensagemDoGoogle(corpo);
		// O corpo de erro do Google não contém a chave; mesmo assim, só a mensagem resumida vai para o log
		log.warn("Gemini respondeu HTTP {}: {}", status, mensagem);
		if (status == 401 || status == 403 || corpo.contains("API_KEY_INVALID") || corpo.contains("API key not valid")) {
			return FalhaIaExternaException.chaveInvalida();
		}
		if (status == 429) {
			return FalhaIaExternaException.cotaEsgotada(corpo.contains("limit: 0"));
		}
		if (status == 404) {
			return FalhaIaExternaException.modeloInexistente(propriedades.modelo());
		}
		if (status >= 500) {
			return FalhaIaExternaException.indisponivel(status);
		}
		return FalhaIaExternaException.recusado(mensagem);
	}

	private String mensagemDoGoogle(String corpo) {
		try {
			return jsonMapper.readTree(corpo).path("error").path("message").asString(corpo);
		} catch (RuntimeException e) {
			return corpo;
		}
	}

	private static boolean legivel(byte[] imagem) {
		try {
			return ImageIO.read(new ByteArrayInputStream(imagem)) != null;
		} catch (IOException e) {
			return false;
		}
	}

	private static boolean ehTempoEsgotado(Throwable e) {
		for (Throwable t = e; t != null; t = t.getCause()) {
			if (t instanceof java.net.http.HttpTimeoutException || t instanceof java.net.SocketTimeoutException) {
				return true;
			}
		}
		return false;
	}

}

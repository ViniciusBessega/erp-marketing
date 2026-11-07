package erp_marketing.backend.iaexterna;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import erp_marketing.backend.comum.erro.NegocioException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * O GeradorGemini contra um servidor HTTP falso, local (o HttpServer do próprio JDK): confere o pedido enviado
 * e a tradução de cada resposta do Google. Nenhum teste chama a internet.
 */
class GeradorGeminiTest {

	private static final String CHAVE = "chave-de-teste-123";
	private static final String MODELO = "gemini-3.1-flash-image-preview";

	private final JsonMapper json = JsonMapper.builder().build();
	private HttpServer servidor;
	/** O que o servidor falso vai responder: status e corpo. */
	private volatile int statusResposta;
	private volatile String corpoResposta;
	private volatile long esperaMs;
	/** O último pedido recebido. */
	private final AtomicReference<Recebido> recebido = new AtomicReference<>();

	record Recebido(String metodo, String caminho, String query, String chave, String corpo) {
	}

	@BeforeEach
	void subirServidor() throws IOException {
		servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
		servidor.createContext("/", this::responder);
		servidor.start();
		statusResposta = 200;
		esperaMs = 0;
	}

	@AfterEach
	void derrubarServidor() {
		servidor.stop(0);
	}

	@Test
	void enviaPromptFotoELogosComAProporcaoEAChaveSoNoHeader() throws Exception {
		corpoResposta = sucesso("Legenda do Gemini", png());
		byte[] foto = png();
		byte[] logo = png();
		byte[] logoAlternativo = png();

		ConteudoGerado conteudo = gerador(CHAVE, 5).gerar(
				new PedidoConteudo("Crie o post", "9:16", foto, "image/png", logo, logoAlternativo));

		Recebido r = recebido.get();
		assertThat(r.metodo()).isEqualTo("POST");
		assertThat(r.caminho()).isEqualTo("/v1beta/models/" + MODELO + ":generateContent");
		assertThat(r.query()).isNull(); // a chave nunca vai na URL
		assertThat(r.chave()).isEqualTo(CHAVE);
		JsonNode corpo = json.readTree(r.corpo());
		JsonNode partes = corpo.path("contents").path(0).path("parts");
		assertThat(partes.path(0).path("text").asString()).isEqualTo("Crie o post");
		// Cada imagem vai depois do seu rótulo, que é como o prompt se refere a ela
		assertThat(partes.size()).isEqualTo(7);
		assertThat(partes.path(1).path("text").asString()).isEqualTo("[FOTO DO PRODUTO]");
		assertThat(partes.path(2).path("inlineData").path("mimeType").asString()).isEqualTo("image/png");
		assertThat(Base64.getDecoder().decode(partes.path(2).path("inlineData").path("data").asString())).isEqualTo(foto);
		assertThat(partes.path(3).path("text").asString()).isEqualTo("[LOGO DA EMPRESA]");
		assertThat(Base64.getDecoder().decode(partes.path(4).path("inlineData").path("data").asString())).isEqualTo(logo);
		assertThat(partes.path(5).path("text").asString()).isEqualTo("[LOGO DA EMPRESA, VERSÃO ALTERNATIVA]");
		assertThat(Base64.getDecoder().decode(partes.path(6).path("inlineData").path("data").asString()))
				.isEqualTo(logoAlternativo);
		assertThat(corpo.path("generationConfig").path("responseModalities").toString()).isEqualTo("[\"TEXT\",\"IMAGE\"]");
		assertThat(corpo.path("generationConfig").path("imageConfig").path("aspectRatio").asString()).isEqualTo("9:16");

		assertThat(conteudo.legenda()).isEqualTo("Legenda do Gemini");
		assertThat(conteudo.imagem()).isNotEmpty();
		assertThat(conteudo.imagemMime()).isEqualTo("image/png");
	}

	@Test
	void produtoSemFotoPedeSoTexto() throws Exception {
		corpoResposta = """
				{"candidates": [{"content": {"parts": [{"text": "Só a legenda"}]}, "finishReason": "STOP"}]}""";

		ConteudoGerado conteudo = gerador(CHAVE, 5).gerar(new PedidoConteudo("Crie o post", "4:5", null, null));

		JsonNode corpo = json.readTree(recebido.get().corpo());
		assertThat(corpo.path("contents").path(0).path("parts").size()).isEqualTo(1);
		assertThat(corpo.path("generationConfig").path("responseModalities").toString()).isEqualTo("[\"TEXT\"]");
		assertThat(corpo.path("generationConfig").has("imageConfig")).isFalse();
		assertThat(conteudo.legenda()).isEqualTo("Só a legenda");
		assertThat(conteudo.imagem()).isNull();
	}

	@Test
	void sucessoSemImagemEhFalhaPassageira() {
		corpoResposta = """
				{"candidates": [{"content": {"parts": [{"text": "Não consegui"}]}, "finishReason": "IMAGE_SAFETY"}]}""";

		assertThatThrownBy(() -> gerador(CHAVE, 5).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class, f -> {
					assertThat(f.isTransitoria()).isTrue();
					assertThat(f.getMessage()).contains("não devolveu a imagem", "IMAGE_SAFETY", "briefing");
				});
	}

	@Test
	void chaveInvalidaNaoEhRepetidaEDizOQueFazer() {
		statusResposta = 400;
		corpoResposta = """
				{"error": {"code": 400, "message": "API key not valid. Please pass a valid API key.",
				 "status": "INVALID_ARGUMENT", "details": [{"reason": "API_KEY_INVALID"}]}}""";

		assertThatThrownBy(() -> gerador(CHAVE, 5).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class, f -> {
					assertThat(f.isTransitoria()).isFalse();
					assertThat(f.getMessage()).contains("chave", "IA_EXTERNA_API_KEY").doesNotContain(CHAVE);
				});
	}

	@Test
	void permissaoNegadaTambemEhChaveInvalida() {
		statusResposta = 403;
		corpoResposta = "{\"error\": {\"code\": 403, \"message\": \"Permission denied\", \"status\": \"PERMISSION_DENIED\"}}";

		assertThatThrownBy(() -> gerador(CHAVE, 5).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class,
						f -> assertThat(f.getMessage()).contains("chave da IA externa foi recusada"));
	}

	@Test
	void cotaZeroDoPlanoGratuitoTemMensagemPropria() {
		statusResposta = 429;
		corpoResposta = """
				{"error": {"code": 429, "message": "You exceeded your current quota. Quota exceeded for metric: \
				generate_content_free_tier_requests, limit: 0, model: gemini-3.1-flash-image", "status": "RESOURCE_EXHAUSTED"}}""";

		assertThatThrownBy(() -> gerador(CHAVE, 5).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class, f -> {
					assertThat(f.isTransitoria()).isFalse();
					assertThat(f.getMessage()).contains("429", "plano gratuito", "faturamento");
				});
	}

	@Test
	void cotaPassageiraPedeParaEsperar() {
		statusResposta = 429;
		corpoResposta = "{\"error\": {\"code\": 429, \"message\": \"Resource exhausted\", \"status\": \"RESOURCE_EXHAUSTED\"}}";

		assertThatThrownBy(() -> gerador(CHAVE, 5).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class,
						f -> assertThat(f.getMessage()).contains("Espere alguns minutos"));
	}

	@Test
	void erroDoServidorEhPassageiro() {
		statusResposta = 503;
		corpoResposta = "{\"error\": {\"code\": 503, \"message\": \"The model is overloaded.\", \"status\": \"UNAVAILABLE\"}}";

		assertThatThrownBy(() -> gerador(CHAVE, 5).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class, f -> {
					assertThat(f.isTransitoria()).isTrue();
					assertThat(f.getMessage()).contains("HTTP 503");
				});
	}

	@Test
	void tempoEsgotadoEhPassageiro() {
		esperaMs = 3000;
		corpoResposta = sucesso("tarde demais", null);

		assertThatThrownBy(() -> gerador(CHAVE, 1).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class, f -> {
					assertThat(f.isTransitoria()).isTrue();
					assertThat(f.getMessage()).contains("não respondeu em 1 segundos");
				});
	}

	@Test
	void imagemCorrompidaEhRecusada() {
		corpoResposta = """
				{"candidates": [{"content": {"parts": [{"text": "Legenda"},
				 {"inlineData": {"mimeType": "image/png", "data": "%s"}}]}}]}"""
				.formatted(Base64.getEncoder().encodeToString("não é imagem".getBytes(StandardCharsets.UTF_8)));

		assertThatThrownBy(() -> gerador(CHAVE, 5).gerar(comFoto()))
				.isInstanceOfSatisfying(FalhaIaExternaException.class,
						f -> assertThat(f.getMessage()).contains("não pôde ser lida"));
	}

	@Test
	void semChaveRecusaAntesDeChamar() {
		GeradorGemini gerador = gerador("", 5);

		assertThatThrownBy(gerador::verificarConfiguracao)
				.isInstanceOf(NegocioException.class)
				.hasMessageContaining("IA_EXTERNA_API_KEY");
		assertThatThrownBy(() -> gerador.gerar(comFoto())).isInstanceOf(NegocioException.class);
		assertThat(recebido.get()).isNull();
	}

	@Test
	void provedorGravadoTemOModelo() {
		assertThat(gerador(CHAVE, 5).provedor()).isEqualTo("gemini:" + MODELO);
	}

	// ------------------------------------------------------------------ auxiliares

	private GeradorGemini gerador(String chave, int timeoutSegundos) {
		String url = "http://localhost:" + servidor.getAddress().getPort() + "/v1beta";
		PropriedadesIaExterna propriedades = new PropriedadesIaExterna("gemini", MODELO, chave, url, timeoutSegundos,
				2, 10, null);
		return new GeradorGemini(propriedades, json);
	}

	private void responder(HttpExchange troca) throws IOException {
		String corpo = new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
		recebido.set(new Recebido(troca.getRequestMethod(), troca.getRequestURI().getPath(),
				troca.getRequestURI().getQuery(), troca.getRequestHeaders().getFirst("x-goog-api-key"), corpo));
		if (esperaMs > 0) {
			try {
				Thread.sleep(esperaMs);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		}
		byte[] resposta = corpoResposta.getBytes(StandardCharsets.UTF_8);
		troca.getResponseHeaders().add("Content-Type", "application/json");
		troca.sendResponseHeaders(statusResposta, resposta.length);
		try (OutputStream saida = troca.getResponseBody()) {
			saida.write(resposta);
		} catch (IOException e) {
			// o cliente desistiu (teste de tempo esgotado)
		}
	}

	private static PedidoConteudo comFoto() throws IOException {
		return new PedidoConteudo("Crie o post", "4:5", png(), "image/png");
	}

	/** Resposta de sucesso do generateContent, com um pensamento interno que deve ser ignorado. */
	private static String sucesso(String legenda, byte[] imagem) {
		String parteImagem = imagem == null ? ""
				: ", {\"inlineData\": {\"mimeType\": \"image/png\", \"data\": \"%s\"}}"
						.formatted(Base64.getEncoder().encodeToString(imagem));
		return """
				{"candidates": [{"content": {"role": "model", "parts": [
				  {"text": "pensando...", "thought": true}, {"text": "%s"}%s]}, "finishReason": "STOP"}]}"""
				.formatted(legenda, parteImagem);
	}

	private static byte[] png() throws IOException {
		BufferedImage imagem = new BufferedImage(20, 20, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = imagem.createGraphics();
		g.setColor(Color.ORANGE);
		g.fillRect(0, 0, 20, 20);
		g.dispose();
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(imagem, "png", saida);
		return saida.toByteArray();
	}

}

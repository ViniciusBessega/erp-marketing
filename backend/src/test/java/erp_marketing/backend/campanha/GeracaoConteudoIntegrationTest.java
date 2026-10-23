package erp_marketing.backend.campanha;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.iaexterna.GeradorFalso;
import erp_marketing.backend.iaexterna.SimulacaoFalso;
import erp_marketing.backend.slm.ModeloLinguagemFalso;

/**
 * Etapa 8 com a IA externa falsa (GeradorFalso): gerar, logo, revisar, aprovar, baixar e o registro das chamadas
 * (RF52–RF58). As falhas do Gemini são imitadas pela simulação do próprio gerador falso.
 */
class GeracaoConteudoIntegrationTest extends TesteIntegracaoBase {

	private static final String URL = "/api/campanhas";

	@Autowired
	ModeloLinguagemFalso modelo;

	@Autowired
	GeradorFalso gerador;

	String admin;
	long loja;
	long produto;

	@BeforeEach
	void preparar() throws Exception {
		modelo.reiniciar();
		gerador.simular(SimulacaoFalso.NENHUM);
		admin = tokenAdmin();
		mvc.perform(put("/api/empresa").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Loja Exemplo\", \"redesSociais\": []}"))
				.andExpect(status().isOk());
		loja = criarLojaFisica(admin);
		long raiz = criarCategoria(admin, unico("Roupas"), null);
		long folha = criarCategoria(admin, unico("Vestidos"), raiz);
		produto = criarProduto(admin, folha, unico("Vestido"));
		darEntrada(admin, produto, loja, 10);
	}

	@AfterEach
	void voltarAoNormal() {
		gerador.simular(SimulacaoFalso.NENHUM);
	}

	@Test
	void geraImagemComOLogoAprovaEBaixa() throws Exception {
		enviarFotoDoProduto(Color.BLUE);
		enviarLogo(Color.RED);
		long campanha = rascunho();

		String tarefa = tarefaTerminada(gerar(campanha));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).as(tarefa).isEqualTo("CONCLUIDA");
		assertThat((String) JsonPath.read(tarefa, "$.tipo")).isEqualTo("GERACAO");

		String detalhe = detalhe(campanha)
				.andExpect(jsonPath("$.status").value("GERADA"))
				.andExpect(jsonPath("$.legenda").value(GeradorFalso.LEGENDA))
				.andExpect(jsonPath("$.legendaEditada").value(false))
				.andExpect(jsonPath("$.produtoTemImagem").value(true))
				.andExpect(jsonPath("$.empresaTemLogo").value(true))
				.andExpect(jsonPath("$.geracoes.length()").value(1))
				.andExpect(jsonPath("$.geracoes[0].selecionada").value(true))
				.andExpect(jsonPath("$.geracoes[0].imagemMime").value("image/png"))
				// As instruções fixas vão no prompt gravado
				.andExpect(jsonPath("$.geracoes[0].promptEnviado").value(containsString("Use exatamente o produto da foto")))
				// O letreiro do briefing vai para a imagem
				.andExpect(jsonPath("$.geracoes[0].promptEnviado").value(containsString("exatamente este letreiro em português: \"Novidade que faz diferença\"")))
				.andReturn().getResponse().getContentAsString();
		long geracao = ((Number) JsonPath.read(detalhe, "$.geracoes[0].id")).longValue();

		// A imagem gravada já tem o logo (vermelho) no canto configurado, sobre o placeholder 1080 x 1080
		byte[] bytes = mvc.perform(get(URL + "/" + campanha + "/geracoes/" + geracao + "/imagem")
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.IMAGE_PNG))
				.andReturn().getResponse().getContentAsByteArray();
		BufferedImage imagem = ImageIO.read(new ByteArrayInputStream(bytes));
		assertThat(imagem.getWidth()).isEqualTo(1080);
		assertThat(imagem.getHeight()).isEqualTo(1080);
		assertThat(new Color(imagem.getRGB(xLogo(), yLogo()))).isEqualTo(Color.RED);

		// RF58: a chamada ficou registrada
		mvc.perform(get(URL + "/" + campanha + "/chamadas-api").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].sucesso").value(true))
				.andExpect(jsonPath("$[0].provedor").value("falso"))
				.andExpect(jsonPath("$[0].duracaoMs").isNumber());

		// RF56 antes de aprovar: não baixa
		mvc.perform(get(URL + "/" + campanha + "/imagem").header("Authorization", bearer(admin)))
				.andExpect(status().isUnprocessableContent());

		mvc.perform(patch(URL + "/" + campanha + "/aprovar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("APROVADA"))
				.andExpect(jsonPath("$.aprovadaEm").isNotEmpty())
				.andExpect(jsonPath("$.aprovadaPorNome").isNotEmpty())
				.andExpect(jsonPath("$.legenda").value(GeradorFalso.LEGENDA));

		mvc.perform(get(URL + "/" + campanha + "/imagem").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.IMAGE_PNG))
				.andExpect(header().string("Content-Disposition", containsString("attachment")))
				.andExpect(header().string("Content-Disposition", containsString("campanha-" + campanha + ".png")));

		// Aprovada não gera de novo
		gerar(campanha).andExpect(status().isUnprocessableContent());
	}

	@Test
	void storiesSaiNaProporcao9Por16() throws Exception {
		enviarFotoDoProduto(Color.BLUE);
		long campanha = rascunho("STORIES");
		tarefaTerminada(gerar(campanha));
		String detalhe = detalhe(campanha).andReturn().getResponse().getContentAsString();
		long geracao = ((Number) JsonPath.read(detalhe, "$.geracoes[0].id")).longValue();

		byte[] bytes = mvc.perform(get(URL + "/" + campanha + "/geracoes/" + geracao + "/imagem")
				.header("Authorization", bearer(admin))).andReturn().getResponse().getContentAsByteArray();
		BufferedImage imagem = ImageIO.read(new ByteArrayInputStream(bytes));
		assertThat(imagem.getHeight() * 9).isEqualTo(imagem.getWidth() * 16);
	}

	@Test
	void produtoSemFotoGeraSoALegenda() throws Exception {
		long campanha = rascunho();

		tarefaTerminada(gerar(campanha));

		String detalhe = detalhe(campanha)
				.andExpect(jsonPath("$.status").value("GERADA"))
				.andExpect(jsonPath("$.produtoTemImagem").value(false))
				.andExpect(jsonPath("$.legenda").value(GeradorFalso.LEGENDA))
				.andExpect(jsonPath("$.geracoes[0].imagemMime").doesNotExist())
				.andExpect(jsonPath("$.geracoes[0].promptEnviado").value(containsString("NÃO gere imagem")))
				.andReturn().getResponse().getContentAsString();
		long geracao = ((Number) JsonPath.read(detalhe, "$.geracoes[0].id")).longValue();
		mvc.perform(get(URL + "/" + campanha + "/geracoes/" + geracao + "/imagem").header("Authorization", bearer(admin)))
				.andExpect(status().isNotFound());
	}

	@Test
	void gerarDeNovoTrocaAVersaoEVoltarParaAAnteriorDescartaAEdicao() throws Exception {
		enviarFotoDoProduto(Color.BLUE);
		long campanha = rascunho();
		tarefaTerminada(gerar(campanha));
		tarefaTerminada(gerar(campanha));

		String detalhe = detalhe(campanha)
				.andExpect(jsonPath("$.geracoes.length()").value(2))
				.andExpect(jsonPath("$.geracoes[0].selecionada").value(true))
				.andExpect(jsonPath("$.geracoes[1].selecionada").value(false))
				.andReturn().getResponse().getContentAsString();
		long anterior = ((Number) JsonPath.read(detalhe, "$.geracoes[1].id")).longValue();

		salvarLegenda(campanha, "Minha legenda editada")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.legenda").value("Minha legenda editada"))
				.andExpect(jsonPath("$.legendaEditada").value(true));

		mvc.perform(patch(URL + "/" + campanha + "/geracoes/" + anterior + "/selecionar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.geracoes[1].selecionada").value(true))
				.andExpect(jsonPath("$.geracoes[0].selecionada").value(false))
				.andExpect(jsonPath("$.legendaEditada").value(false))
				.andExpect(jsonPath("$.legenda").value(GeradorFalso.LEGENDA));

		// Duas chamadas, as duas com sucesso: cada uma virou uma geração
		mvc.perform(get(URL + "/" + campanha + "/chamadas-api").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(2));
	}

	@Test
	void falhaPassageiraFazDuasNovasTentativasENaoPerdeOBriefing() throws Exception {
		enviarFotoDoProduto(Color.BLUE);
		long campanha = rascunho();
		gerador.simular(SimulacaoFalso.ERRO_TRANSITORIO);

		String tarefa = tarefaTerminada(gerar(campanha));

		assertThat((String) JsonPath.read(tarefa, "$.situacao")).isEqualTo("ERRO");
		assertThat((String) JsonPath.read(tarefa, "$.erro")).contains("instável", "briefing da campanha continua salvo");
		// RNF10: a primeira tentativa e mais duas, cada uma registrada com o erro (RF58)
		mvc.perform(get(URL + "/" + campanha + "/chamadas-api").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(3))
				.andExpect(jsonPath("$[*].sucesso", everyItem(org.hamcrest.Matchers.is(false))))
				.andExpect(jsonPath("$[0].mensagemErro").value(containsString("HTTP 503")));
		detalhe(campanha)
				.andExpect(jsonPath("$.status").value("RASCUNHO"))
				.andExpect(jsonPath("$.briefing.mensagemPrincipal").isNotEmpty())
				.andExpect(jsonPath("$.geracoes.length()").value(0));
	}

	@Test
	void respostaSemImagemTambemGanhaNovasTentativas() throws Exception {
		enviarFotoDoProduto(Color.BLUE);
		long campanha = rascunho();
		gerador.simular(SimulacaoFalso.SEM_IMAGEM);

		String tarefa = tarefaTerminada(gerar(campanha));

		assertThat((String) JsonPath.read(tarefa, "$.erro")).contains("não devolveu a imagem");
		mvc.perform(get(URL + "/" + campanha + "/chamadas-api").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(3));
	}

	@Test
	void cotaEsgotadaNaoEhRepetida() throws Exception {
		long campanha = rascunho();
		gerador.simular(SimulacaoFalso.COTA_ESGOTADA);

		String tarefa = tarefaTerminada(gerar(campanha));

		assertThat((String) JsonPath.read(tarefa, "$.erro")).contains("429", "faturamento");
		mvc.perform(get(URL + "/" + campanha + "/chamadas-api").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].sucesso").value(false));
	}

	@Test
	void legendaComTermoProibidoOuPromocaoForaDoPeriodoNaoAprova() throws Exception {
		long campanha = rascunho();
		tarefaTerminada(gerar(campanha));
		String termo = unico("baratinho");
		mvc.perform(post("/api/empresa/termos-proibidos").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"termo\": \"%s\"}".formatted(termo)))
				.andExpect(status().isCreated());

		// Salvar com termo proibido é permitido; a tela avisa e a aprovação é bloqueada (RN21)
		salvarLegenda(campanha, "Tudo " + termo.toUpperCase() + " hoje!")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.termosNaLegenda", hasItem(termo)));
		mvc.perform(patch(URL + "/" + campanha + "/aprovar").header("Authorization", bearer(admin)))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString(termo)));

		// RN12: o produto não está em promoção
		salvarLegenda(campanha, "Aproveite a promoção desta semana!")
				.andExpect(jsonPath("$.promocaoForaDoPeriodo").value(true));
		mvc.perform(patch(URL + "/" + campanha + "/aprovar").header("Authorization", bearer(admin)))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("RN12")));

		salvarLegenda(campanha, "Vestido novo na vitrine. Venha conhecer!");
		mvc.perform(patch(URL + "/" + campanha + "/aprovar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.legenda").value("Vestido novo na vitrine. Venha conhecer!"));
	}

	@Test
	void campanhaDescartadaNaoGera() throws Exception {
		long campanha = rascunho();
		mvc.perform(patch(URL + "/" + campanha + "/descartar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk());

		gerar(campanha)
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("rascunho ou gerada")));
	}

	@Test
	void operadorNaoGeraNemAprova() throws Exception {
		long campanha = rascunho();
		String login = unico("operador");
		criarUsuario(admin, login, "OPERADOR", loja);
		String operador = token(login, "senha12345");

		gerar(campanha, operador).andExpect(status().isForbidden());
		mvc.perform(patch(URL + "/" + campanha + "/aprovar").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
	}

	// ------------------------------------------------------------------ auxiliares

	private long rascunho() throws Exception {
		return rascunho("FEED");
	}

	/** Cria a campanha do produto e espera o briefing (modelo falso) ficar pronto: a campanha nasce RASCUNHO. */
	private long rascunho(String formato) throws Exception {
		String tarefa = tarefaTerminada(mvc.perform(post(URL).header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("""
						{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "%s", "produtoId": %d}
						""".formatted(loja, formato, produto))));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).as(tarefa).isEqualTo("CONCLUIDA");
		return ((Number) JsonPath.read(tarefa, "$.campanhaId")).longValue();
	}

	private ResultActions gerar(long campanha) throws Exception {
		return gerar(campanha, admin);
	}

	private ResultActions gerar(long campanha, String token) throws Exception {
		return mvc.perform(post(URL + "/" + campanha + "/geracoes").header("Authorization", bearer(token)));
	}

	private ResultActions detalhe(long campanha) throws Exception {
		return mvc.perform(get(URL + "/" + campanha).header("Authorization", bearer(admin))).andExpect(status().isOk());
	}

	private ResultActions salvarLegenda(long campanha, String legenda) throws Exception {
		return mvc.perform(patch(URL + "/" + campanha + "/legenda").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"legenda\": \"%s\"}".formatted(legenda)));
	}

	/** RF11: o Administrador troca posição, tamanho e versão do logo sem chamar a IA de novo. */
	@Test
	void ajustaOLogoSemChamarAIaDeNovo() throws Exception {
		enviarFotoDoProduto(Color.BLUE);
		enviarLogo(Color.RED);
		mvc.perform(delete("/api/empresa/logo-alternativo").header("Authorization", bearer(admin)));
		long campanha = rascunho();
		tarefaTerminada(gerar(campanha));
		String detalhe = detalhe(campanha)
				.andExpect(jsonPath("$.geracoes[0].logoAjustavel").value(true))
				.andExpect(jsonPath("$.geracoes[0].logoPosicao").value(posicaoLogo()))
				.andExpect(jsonPath("$.geracoes[0].logoTamanho").value(20))
				.andExpect(jsonPath("$.geracoes[0].logoVariante").value("PRINCIPAL"))
				.andReturn().getResponse().getContentAsString();
		long geracao = ((Number) JsonPath.read(detalhe, "$.geracoes[0].id")).longValue();
		String base = URL + "/" + campanha + "/geracoes/" + geracao;
		// Um canto de cima diferente do configurado
		String novaPosicao = posicaoLogo().equals("SUP_ESQ") ? "SUP_DIR" : "SUP_ESQ";
		int xNovo = novaPosicao.equals("SUP_ESQ") ? 43 + 162 : 1080 - 43 - 162; // logo de 324 px (30%)

		// Sem logo alternativo cadastrado: mensagem clara
		mvc.perform(get(base + "/previa-logo").param("posicao", novaPosicao).param("tamanho", "30")
				.param("variante", "ALTERNATIVO").header("Authorization", bearer(admin)))
				.andExpect(status().isUnprocessableContent());

		mvc.perform(multipart(HttpMethod.PUT, "/api/empresa/logo-alternativo")
				.file(new MockMultipartFile("arquivo", "logo.png", "image/png", png(100, 100, Color.GREEN)))
				.header("Authorization", bearer(admin)))
				.andExpect(status().is2xxSuccessful());

		// Prévia: não grava nada
		byte[] previa = mvc.perform(get(base + "/previa-logo").param("posicao", novaPosicao).param("tamanho", "30")
				.param("variante", "ALTERNATIVO").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.IMAGE_PNG))
				.andReturn().getResponse().getContentAsByteArray();
		assertThat(new Color(ImageIO.read(new ByteArrayInputStream(previa)).getRGB(xNovo, 205))).isEqualTo(Color.GREEN);
		assertThat(new Color(imagemDa(base).getRGB(xLogo(), yLogo()))).isEqualTo(Color.RED);

		// Tamanho fora do intervalo é recusado
		mvc.perform(patch(base + "/logo").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"posicao\": \"%s\", \"tamanho\": 60, \"variante\": \"PRINCIPAL\"}".formatted(novaPosicao)))
				.andExpect(status().isUnprocessableContent());

		mvc.perform(patch(base + "/logo").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"posicao\": \"%s\", \"tamanho\": 30, \"variante\": \"ALTERNATIVO\"}".formatted(novaPosicao)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.geracoes[0].logoPosicao").value(novaPosicao))
				.andExpect(jsonPath("$.geracoes[0].logoTamanho").value(30))
				.andExpect(jsonPath("$.geracoes[0].logoVariante").value("ALTERNATIVO"));
		// A imagem gravada mudou: logo verde no canto novo e nada do vermelho no canto antigo
		BufferedImage ajustada = imagemDa(base);
		assertThat(new Color(ajustada.getRGB(xNovo, 205))).isEqualTo(Color.GREEN);
		assertThat(new Color(ajustada.getRGB(xLogo(), yLogo()))).isNotEqualTo(Color.RED);

		// Continua uma chamada só à IA externa
		mvc.perform(get(URL + "/" + campanha + "/chamadas-api").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(1));

		// Depois de aprovada, a imagem fica fixa
		mvc.perform(patch(URL + "/" + campanha + "/aprovar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk());
		mvc.perform(patch(base + "/logo").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"posicao\": \"%s\", \"tamanho\": 20, \"variante\": \"PRINCIPAL\"}".formatted(novaPosicao)))
				.andExpect(status().isUnprocessableContent());
	}

	private BufferedImage imagemDa(String urlGeracao) throws Exception {
		byte[] bytes = mvc.perform(get(urlGeracao + "/imagem").header("Authorization", bearer(admin)))
				.andReturn().getResponse().getContentAsByteArray();
		return ImageIO.read(new ByteArrayInputStream(bytes));
	}

	private void enviarFotoDoProduto(Color cor) throws Exception {
		mvc.perform(multipart("/api/produtos/" + produto + "/imagens")
				.file(new MockMultipartFile("arquivo", "foto.png", "image/png", png(400, 300, cor)))
				.header("Authorization", bearer(admin)))
				.andExpect(status().isCreated());
	}

	private void enviarLogo(Color cor) throws Exception {
		mvc.perform(multipart(HttpMethod.PUT, "/api/empresa/logo")
				.file(new MockMultipartFile("arquivo", "logo.png", "image/png", png(100, 100, cor)))
				.header("Authorization", bearer(admin)))
				.andExpect(status().is2xxSuccessful());
	}

	/** Centro do logo na imagem 1080 x 1080: logo de 216 px a 43 px das bordas, no canto configurado. */
	private int xLogo() throws Exception {
		String posicao = posicaoLogo();
		return posicao.endsWith("ESQ") ? 43 + 108 : 1080 - 43 - 108;
	}

	private int yLogo() throws Exception {
		String posicao = posicaoLogo();
		return posicao.startsWith("SUP") ? 43 + 108 : 1080 - 43 - 108;
	}

	private String posicaoLogo() throws Exception {
		String json = mvc.perform(get("/api/configuracoes").header("Authorization", bearer(admin)))
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(json, "$.posicaoLogo");
	}

	private static byte[] png(int largura, int altura, Color cor) throws Exception {
		BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = imagem.createGraphics();
		g.setColor(cor);
		g.fillRect(0, 0, largura, altura);
		g.dispose();
		ByteArrayOutputStream saida = new ByteArrayOutputStream();
		ImageIO.write(imagem, "png", saida);
		return saida.toByteArray();
	}

	/** O pedido responde 202 com a tarefa; consulta até ela terminar e devolve o JSON da tarefa terminada. */
	private String tarefaTerminada(ResultActions pedido) throws Exception {
		String criada = pedido.andExpect(status().isAccepted()).andReturn().getResponse().getContentAsString();
		long tarefa = ((Number) JsonPath.read(criada, "$.id")).longValue();
		for (int i = 0; i < 150; i++) {
			String json = mvc.perform(get(URL + "/tarefas-ia/" + tarefa).header("Authorization", bearer(admin)))
					.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
			String situacao = JsonPath.read(json, "$.situacao");
			if (!situacao.equals("NA_FILA") && !situacao.equals("EM_ANDAMENTO")) {
				return json;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("O pedido à IA não terminou a tempo: tarefa " + tarefa);
	}

}

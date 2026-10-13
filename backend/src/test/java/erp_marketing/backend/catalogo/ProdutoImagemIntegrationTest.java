package erp_marketing.backend.catalogo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import erp_marketing.backend.TesteIntegracaoBase;

/** RF19, RNF08, RNF09. */
class ProdutoImagemIntegrationTest extends TesteIntegracaoBase {

	String admin;
	long produto;

	@BeforeEach
	void criarProduto() throws Exception {
		admin = tokenAdmin();
		long cat = criarCategoria(admin, unico("Decoração"), null);
		produto = criarProduto(admin, cat, "Vaso");
	}

	@Test
	void primeiraImagemViraPrincipalETrocaDePrincipalDesmarcaAAnterior() throws Exception {
		long primeira = enviar("png");
		long segunda = enviar("jpg");

		mvc.perform(get(url()).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[0].principal").value(true))
				.andExpect(jsonPath("$[1].principal").value(false))
				.andExpect(jsonPath("$[1].mimeType").value("image/jpeg"));

		mvc.perform(patch(url() + "/" + segunda + "/principal").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.principal").value(true));
		mvc.perform(get(url()).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[?(@.id == %d)].principal".formatted(primeira)).value(false))
				.andExpect(jsonPath("$[?(@.id == %d)].principal".formatted(segunda)).value(true));
	}

	@Test
	void excluirAPrincipalPromoveAMaisAntigaQueSobrou() throws Exception {
		long primeira = enviar("png");
		long segunda = enviar("png");

		mvc.perform(delete(url() + "/" + primeira).header("Authorization", bearer(admin)))
				.andExpect(status().isNoContent());
		mvc.perform(get(url()).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value((int) segunda))
				.andExpect(jsonPath("$[0].principal").value(true));
	}

	@Test
	void bytesVoltamComOContentTypeEODetalheDoProdutoNaoTrazBytes() throws Exception {
		long imagem = enviar("png");
		mvc.perform(get(url() + "/" + imagem).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"));
		mvc.perform(get("/api/produtos/" + produto).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.imagens[0].id").value((int) imagem))
				.andExpect(jsonPath("$.imagens[0].conteudo").doesNotExist());
	}

	@Test
	void listagemTrazOIdDaPrincipalEAMiniaturaVemEmPngPequeno() throws Exception {
		long principal = enviar("jpg");
		mvc.perform(get("/api/produtos").param("nome", "Vaso").param("size", "100")
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[?(@.id == %d)].imagemPrincipalId".formatted(produto))
						.value((int) principal));

		mvc.perform(get(url() + "/" + principal + "/miniatura").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"));
	}

	@Test
	void decimaPrimeiraImagemEhRecusada() throws Exception {
		for (int i = 0; i < 10; i++) {
			enviar("png");
		}
		mvc.perform(multipart(url()).file(arquivo("png")).header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value(
						"Este produto já tem 10 imagens, o máximo permitido. Exclua uma imagem antes de enviar outra."));
	}

	private String url() {
		return "/api/produtos/" + produto + "/imagens";
	}

	private long enviar(String formato) throws Exception {
		String resposta = mvc.perform(multipart(url()).file(arquivo(formato)).header("Authorization", bearer(admin)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return id(resposta);
	}

	private static MockMultipartFile arquivo(String formato) throws Exception {
		BufferedImage imagem = new BufferedImage(8, 8, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageIO.write(imagem, formato, bytes);
		return new MockMultipartFile("arquivo", "foto." + formato, "application/octet-stream", bytes.toByteArray());
	}

}

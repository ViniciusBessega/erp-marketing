package erp_marketing.backend.empresa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import erp_marketing.backend.TesteIntegracaoBase;

/** Ícones do site e manifest: rotas públicas, sem token. */
class IconeIntegrationTest extends TesteIntegracaoBase {

	@Test
	void iconesSaoPublicosEComOTamanhoPedido() throws Exception {
		byte[] favicon = mvc.perform(get("/api/publico/icone-32.png"))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.IMAGE_PNG))
				.andReturn().getResponse().getContentAsByteArray();
		assertThat(ImageIO.read(new ByteArrayInputStream(favicon)).getWidth()).isEqualTo(32);

		byte[] apple = mvc.perform(get("/api/publico/apple-touch-icon.png"))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsByteArray();
		BufferedImage iconeApple = ImageIO.read(new ByteArrayInputStream(apple));
		assertThat(iconeApple.getWidth()).isEqualTo(180);
		assertThat(iconeApple.getRGB(0, 0) >>> 24).isEqualTo(255); // opaco

		mvc.perform(get("/api/publico/icone-33.png")).andExpect(status().isNotFound());
	}

	@Test
	void navegadorQueJaTemAVersaoRecebe304() throws Exception {
		String etag = mvc.perform(get("/api/publico/icone-192.png"))
				.andExpect(header().exists("ETag"))
				.andReturn().getResponse().getHeader("ETag");
		mvc.perform(get("/api/publico/icone-192.png").header("If-None-Match", etag))
				.andExpect(status().isNotModified());
	}

	@Test
	void manifestTrazNomeEIconesDoAndroid() throws Exception {
		mvc.perform(get("/api/publico/manifest.webmanifest"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name").isNotEmpty())
				.andExpect(jsonPath("$.short_name").isNotEmpty())
				.andExpect(jsonPath("$.start_url").value("/"))
				.andExpect(jsonPath("$.theme_color").value(org.hamcrest.Matchers.startsWith("#")))
				.andExpect(jsonPath("$.icons[0].sizes").value("192x192"))
				.andExpect(jsonPath("$.icons[1].src").value("/api/publico/icone-512.png"));
	}

}

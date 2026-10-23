package erp_marketing.backend.comum.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.TesteIntegracaoBase;

/**
 * Encaminhamento das rotas do SPA para o index.html (etapa 10).
 * Usa o index.html de src/test/resources/static, que faz o papel do build do React.
 */
class SpaIntegrationTest extends TesteIntegracaoBase {

	@Test
	void raizEncaminhaParaOIndex() throws Exception {
		// A raiz é atendida pela "welcome page" do Spring Boot, que faz forward (o MockMvc não segue forwards)
		mvc.perform(get("/"))
				.andExpect(status().isOk())
				.andExpect(forwardedUrl("index.html"));
	}

	@Test
	void rotaDoReactEntregaOIndex() throws Exception {
		mvc.perform(get("/vendas/nova")).andExpect(status().isOk())
				.andExpect(content().string(containsString("spa-de-teste")));
		mvc.perform(get("/campanhas/123")).andExpect(status().isOk())
				.andExpect(content().string(containsString("spa-de-teste")));
	}

	@Test
	void arquivoInexistenteDa404() throws Exception {
		mvc.perform(get("/assets/nao-existe.js")).andExpect(status().isNotFound());
	}

	@Test
	void apiNaoCaiNoSpa() throws Exception {
		// Sem token: a segurança responde antes, em JSON
		mvc.perform(get("/api/nao-existe")).andExpect(status().isUnauthorized());
		// Com token: rota da API inexistente é 404, não o index.html
		mvc.perform(get("/api/nao-existe").header("Authorization", bearer(tokenAdmin())))
				.andExpect(status().isNotFound());
	}

}

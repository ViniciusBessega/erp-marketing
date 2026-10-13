package erp_marketing.backend.configuracao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import erp_marketing.backend.TesteIntegracaoBase;

class ConfiguracaoIntegrationTest extends TesteIntegracaoBase {

	@Test
	void administradorConsultaEAtualizaOsParametros() throws Exception {
		String admin = tokenAdmin();
		mvc.perform(get("/api/configuracoes").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.modeloSlm").isString())
				.andExpect(jsonPath("$.chaveIaExternaConfigurada").isBoolean());

		mvc.perform(put("/api/configuracoes")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"modeloSlm": "gemma3:4b", "diasProdutoParado": 45, "minimoVendasAnalise": 20,
						 "janelaResultadoDias": 14, "posicaoLogo": "SUP_ESQ"}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.modeloSlm").value("gemma3:4b"))
				.andExpect(jsonPath("$.diasProdutoParado").value(45))
				.andExpect(jsonPath("$.posicaoLogo").value("SUP_ESQ"));
	}

	@Test
	void valorZeroEhRecusadoComMensagemDoCampo() throws Exception {
		mvc.perform(put("/api/configuracoes")
				.header("Authorization", bearer(tokenAdmin()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"modeloSlm": "qwen3:4b", "diasProdutoParado": 0, "minimoVendasAnalise": 30,
						 "janelaResultadoDias": 7, "posicaoLogo": "INF_DIR"}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].campo").value("diasProdutoParado"))
				.andExpect(jsonPath("$.errors[0].mensagem").value("Os dias sem venda devem ser maiores que zero."));
	}

	@Test
	void posicaoDoLogoInvalidaEhRecusada() throws Exception {
		mvc.perform(put("/api/configuracoes")
				.header("Authorization", bearer(tokenAdmin()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"modeloSlm": "qwen3:4b", "diasProdutoParado": 60, "minimoVendasAnalise": 30,
						 "janelaResultadoDias": 7, "posicaoLogo": "CENTRO"}
						"""))
				.andExpect(status().isBadRequest());
	}

	@Test
	void operadorNaoAcessaConfiguracoes() throws Exception {
		String login = unico("op");
		criarUsuario(tokenAdmin(), login, "OPERADOR");
		mvc.perform(get("/api/configuracoes").header("Authorization", bearer(token(login, "senha12345"))))
				.andExpect(status().isForbidden());
	}

}

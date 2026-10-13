package erp_marketing.backend.loja;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.comum.erro.TradutorConstraint;

class LojaIntegrationTest extends TesteIntegracaoBase {

	@Test
	void lojaFisicaGravaCepSoComDigitosEUfMaiuscula() throws Exception {
		String admin = tokenAdmin();
		long id = criarLojaFisica(admin);
		mvc.perform(get("/api/lojas/" + id).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.cep").value("90010000"))
				.andExpect(jsonPath("$.uf").value("RS"));
	}

	@Test
	void lojaFisicaSemEnderecoViolaOCheckDoBanco() throws Exception {
		mvc.perform(post("/api/lojas")
				.header("Authorization", bearer(tokenAdmin()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Sem endereço", "tipo": "FISICA"}
						"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(TradutorConstraint.mensagemPara("ck_loja_endereco")));
	}

	@Test
	void lojaOnlineSemPlataformaEhRecusada() throws Exception {
		mvc.perform(post("/api/lojas")
				.header("Authorization", bearer(tokenAdmin()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Só online", "tipo": "ONLINE", "plataformas": []}
						"""))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value(
						"Loja online ou mista precisa de ao menos uma plataforma de venda online com link."));
	}

	@Test
	void plataformaRetiradaDaListaFicaInativaENaoEhApagada() throws Exception {
		String admin = tokenAdmin();
		String criada = mvc.perform(post("/api/lojas")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Loja virtual", "tipo": "ONLINE", "plataformas": [
						  {"nome": "Mercado Livre", "link": "https://mercadolivre.com.br/loja"},
						  {"nome": "Site", "link": "https://loja.com.br"}]}
						"""))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long id = id(criada);
		Number siteId = JsonPath.read(criada, "$.plataformas[1].id");

		mvc.perform(put("/api/lojas/" + id)
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Loja virtual", "tipo": "ONLINE", "plataformas": [
						  {"id": %d, "nome": "Site próprio", "link": "https://loja.com.br"}]}
						""".formatted(siteId.longValue())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.plataformas.length()").value(2))
				.andExpect(jsonPath("$.plataformas[0].ativo").value(false))
				.andExpect(jsonPath("$.plataformas[1].nome").value("Site próprio"))
				.andExpect(jsonPath("$.plataformas[1].ativo").value(true));
	}

	@Test
	void operadorSoEnxergaAsLojasVinculadas() throws Exception {
		String admin = tokenAdmin();
		long minha = criarLojaFisica(admin);
		long outra = criarLojaFisica(admin);
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR", minha);
		String operador = token(login, "senha12345");

		mvc.perform(get("/api/lojas").param("size", "100").header("Authorization", bearer(operador)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[*].id", everyItem(is((int) minha))));
		mvc.perform(get("/api/lojas/opcoes").header("Authorization", bearer(operador)))
				.andExpect(jsonPath("$.length()").value(1));
		mvc.perform(get("/api/lojas/" + outra).header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/lojas")
				.header("Authorization", bearer(operador))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\": \"x\", \"tipo\": \"FISICA\"}"))
				.andExpect(status().isForbidden());
	}

}

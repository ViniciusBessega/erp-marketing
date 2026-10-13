package erp_marketing.backend.calendario;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;

/** RF41–RF43: cadastro das datas comemorativas e calendário do ano. */
class DataComemorativaIntegrationTest extends TesteIntegracaoBase {

	private static final String URL = "/api/datas-comemorativas";

	String admin;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
	}

	@Test
	void calendarioPadraoCalculaAsDatasDoAno() throws Exception {
		mvc.perform(get(URL + "/calendario").param("ano", "2026").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.nome == 'Carnaval')].data").value(contains("2026-02-17")))
				.andExpect(jsonPath("$[?(@.nome == 'Páscoa')].data").value(contains("2026-04-05")))
				.andExpect(jsonPath("$[?(@.nome == 'Dia das Mães')].data").value(contains("2026-05-10")))
				.andExpect(jsonPath("$[?(@.nome == 'Dia dos Pais')].data").value(contains("2026-08-09")))
				.andExpect(jsonPath("$[?(@.nome == 'Black Friday')].data").value(contains("2026-11-27")))
				.andExpect(jsonPath("$[?(@.nome == 'Natal')].data").value(contains("2026-12-25")))
				.andExpect(jsonPath("$[?(@.nome == 'Natal')].inicioCampanha").value(contains("2026-11-25")));
	}

	@Test
	void anoForaDaFaixaERecusado() throws Exception {
		mvc.perform(get(URL + "/calendario").param("ano", "1500").header("Authorization", bearer(admin)))
				.andExpect(status().is(422));
	}

	@Test
	void criaEditaEDesativaDataPropria() throws Exception {
		String nome = unico("Aniversário da loja");
		long id = criar(admin, URL, """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 20, "mes": 9, "ordemSemana": 3, "antecedenciaDias": 15}
				""".formatted(nome));

		// Campo que a regra não usa (ordemSemana) é descartado
		mvc.perform(get(URL + "/" + id).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.padraoSistema").value(false))
				.andExpect(jsonPath("$.ordemSemana").doesNotExist())
				.andExpect(jsonPath("$.descricaoRegra").value("Todo dia 20 de setembro"));

		// Data própria pode trocar a regra inteira: 3º sábado de setembro
		enviar(put(URL + "/" + id), """
				{"nome": "%s", "tipoRegra": "N_ESIMO_DIA_SEMANA", "dia": 20, "mes": 9, "ordemSemana": 3,
				 "diaSemana": 6, "antecedenciaDias": 15}
				""".formatted(nome))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.dia").doesNotExist())
				.andExpect(jsonPath("$.descricaoRegra").value("3º sábado de setembro"));

		mvc.perform(get(URL + "/calendario").param("ano", "2026").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[?(@.nome == '%s')].data".formatted(nome)).value(contains("2026-09-19")));

		mvc.perform(patch(URL + "/" + id + "/desativar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ativo").value(false));
		// Desativada some do calendário
		mvc.perform(get(URL + "/calendario").param("ano", "2026").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[?(@.nome == '%s')]".formatted(nome)).isEmpty());
	}

	@Test
	void dataPadraoSoAceitaMudarAAntecedencia() throws Exception {
		String lista = mvc.perform(get(URL).param("nome", "Natal").header("Authorization", bearer(admin)))
				.andReturn().getResponse().getContentAsString();
		long natal = ((Number) JsonPath.read(lista, "$.content[0].id")).longValue();

		enviar(put(URL + "/" + natal), """
				{"nome": "Natal da loja", "tipoRegra": "FIXA", "dia": 25, "mes": 12, "antecedenciaDias": 30}
				""").andExpect(status().is(422));
		enviar(put(URL + "/" + natal), """
				{"nome": "Natal", "tipoRegra": "FIXA", "dia": 24, "mes": 12, "antecedenciaDias": 30}
				""").andExpect(status().is(422));

		enviar(put(URL + "/" + natal), """
				{"nome": "Natal", "tipoRegra": "FIXA", "dia": 25, "mes": 12, "antecedenciaDias": 45}
				""").andExpect(status().isOk())
				.andExpect(jsonPath("$.antecedenciaDias").value(45))
				.andExpect(jsonPath("$.padraoSistema").value(true));
		// devolve o valor do V2 (o banco é compartilhado entre os testes)
		enviar(put(URL + "/" + natal), """
				{"nome": "Natal", "tipoRegra": "FIXA", "dia": 25, "mes": 12, "antecedenciaDias": 30}
				""").andExpect(status().isOk());
	}

	@Test
	void validaOsCamposDeCadaRegra() throws Exception {
		// 31 de abril não existe
		enviar(post(URL), """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 31, "mes": 4, "antecedenciaDias": 10}
				""".formatted(unico("Data"))).andExpect(status().is(422));
		// FIXA sem mês
		enviar(post(URL), """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 10, "antecedenciaDias": 10}
				""".formatted(unico("Data"))).andExpect(status().is(422));
		// n-ésimo dia sem a ordem
		enviar(post(URL), """
				{"nome": "%s", "tipoRegra": "N_ESIMO_DIA_SEMANA", "mes": 5, "diaSemana": 7, "antecedenciaDias": 10}
				""".formatted(unico("Data"))).andExpect(status().is(422));
		// antecedência zero e dia da semana 8: Bean Validation
		enviar(post(URL), """
				{"nome": "%s", "tipoRegra": "N_ESIMO_DIA_SEMANA", "mes": 5, "ordemSemana": 2, "diaSemana": 8,
				 "antecedenciaDias": 0}
				""".formatted(unico("Data"))).andExpect(status().isBadRequest());
		// 29/02 é aceito (nos anos comuns cai em 28/02)
		String nome = unico("Bissexto");
		enviar(post(URL), """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 29, "mes": 2, "antecedenciaDias": 5}
				""".formatted(nome)).andExpect(status().isCreated());
		mvc.perform(get(URL + "/calendario").param("ano", "2026").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[?(@.nome == '%s')].data".formatted(nome)).value(contains("2026-02-28")));
	}

	@Test
	void dataMovelIgnoraDiaEMes() throws Exception {
		long id = criar(admin, URL, """
				{"nome": "%s", "tipoRegra": "PASCOA", "dia": 1, "mes": 1, "antecedenciaDias": 7}
				""".formatted(unico("Páscoa da loja")));
		mvc.perform(get(URL + "/" + id).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.dia").doesNotExist())
				.andExpect(jsonPath("$.mes").doesNotExist());
	}

	@Test
	void operadorNaoAcessaOCalendario() throws Exception {
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR");
		String operador = token(login, "senha12345");
		for (String rota : new String[] { "", "/calendario", "/oportunidades" }) {
			mvc.perform(get(URL + rota).header("Authorization", bearer(operador)))
					.andExpect(status().isForbidden());
		}
		mvc.perform(post(URL).header("Authorization", bearer(operador)).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "X", "tipoRegra": "PASCOA", "antecedenciaDias": 7}
						""")).andExpect(status().isForbidden());
	}

	private ResultActions enviar(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder requisicao,
			String json) throws Exception {
		return mvc.perform(requisicao.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

}

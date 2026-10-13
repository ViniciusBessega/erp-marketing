package erp_marketing.backend.estoque;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import erp_marketing.backend.TesteIntegracaoBase;

/** RF26: produto com saldo e sem venda há N dias (nunca vendido = conta da primeira movimentação na loja). */
class ProdutoParadoIntegrationTest extends TesteIntegracaoBase {

	@Autowired
	JdbcTemplate jdbc;

	@Test
	void produtoComPrimeiraEntradaAntigaApareceERecemChegadoNao() throws Exception {
		String admin = tokenAdmin();
		long loja = criarLojaFisica(admin);
		long cat = criarCategoria(admin, unico("Brinquedos"), null);
		long antigo = criarProduto(admin, cat, "Pião");
		long novo = criarProduto(admin, cat, "Ioiô");
		entrada(admin, antigo, loja);
		entrada(admin, novo, loja);

		// Simula que o "Pião" chegou há 400 dias e nunca vendeu
		jdbc.update("update movimentacao_estoque set data_hora = now() - interval '400 days' "
				+ "where produto_id = ? and loja_id = ?", antigo, loja);

		mvc.perform(get("/api/estoque/produtos-parados").param("lojaId", String.valueOf(loja))
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].produtoId").value((int) antigo))
				.andExpect(jsonPath("$[0].ultimaVenda").doesNotExist())
				.andExpect(jsonPath("$[0].diasParado", greaterThanOrEqualTo(399)));
	}

	@Test
	void operadorNaoAcessaProdutosParados() throws Exception {
		String login = unico("op");
		criarUsuario(tokenAdmin(), login, "OPERADOR");
		mvc.perform(get("/api/estoque/produtos-parados").header("Authorization", bearer(token(login, "senha12345"))))
				.andExpect(status().isForbidden());
	}

	private void entrada(String admin, long produto, long loja) throws Exception {
		mvc.perform(post("/api/estoque/entradas")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"produtoId\": %d, \"lojaId\": %d, \"quantidade\": 5}".formatted(produto, loja)))
				.andExpect(status().isCreated());
	}

}

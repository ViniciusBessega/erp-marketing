package erp_marketing.backend.catalogo;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.comum.erro.TradutorConstraint;

/** RF18, RF20, RN08, RN12. */
class ProdutoIntegrationTest extends TesteIntegracaoBase {

	@Test
	void produtoEmCategoriaComSubcategoriasEhRecusado() throws Exception {
		String admin = tokenAdmin();
		long pai = criarCategoria(admin, unico("Casa"), null);
		criarCategoria(admin, "Cozinha", pai);

		mvc.perform(post("/api/produtos")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"categoriaId\": %d, \"nome\": \"Panela\", \"preco\": 50}".formatted(pai)))
				.andExpect(status().is(422));
	}

	@Test
	void promocaoIncompletaOuMaiorQueOPrecoViolaOCheck() throws Exception {
		String admin = tokenAdmin();
		long cat = criarCategoria(admin, unico("Bebidas"), null);
		String mensagem = TradutorConstraint.mensagemPara("ck_produto_promocao");

		mvc.perform(post("/api/produtos")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"categoriaId\": %d, \"nome\": \"Suco\", \"preco\": 10, \"precoPromocional\": 8}"
						.formatted(cat)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(mensagem));

		mvc.perform(post("/api/produtos")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"categoriaId": %d, "nome": "Suco", "preco": 10, "precoPromocional": 12,
						 "promocaoInicio": "2026-01-01", "promocaoFim": "2026-01-31"}
						""".formatted(cat)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(mensagem));
	}

	@Test
	void filtroPorCategoriaPaiIncluiSubcategoriasEFiltroDePromocaoUsaADataDeHoje() throws Exception {
		String admin = tokenAdmin();
		long raiz = criarCategoria(admin, unico("Esporte"), null);
		long sub = criarCategoria(admin, "Bolas", raiz);
		long bola = criarProduto(admin, sub, "Bola");

		LocalDate hoje = LocalDate.now();
		long emPromo = criar(admin, "/api/produtos", """
				{"categoriaId": %d, "nome": "Rede", "preco": 100, "precoPromocional": 80,
				 "promocaoInicio": "%s", "promocaoFim": "%s"}
				""".formatted(sub, hoje.minusDays(1), hoje.plusDays(1)));
		long promoVencida = criar(admin, "/api/produtos", """
				{"categoriaId": %d, "nome": "Luva", "preco": 100, "precoPromocional": 80,
				 "promocaoInicio": "%s", "promocaoFim": "%s"}
				""".formatted(sub, hoje.minusDays(10), hoje.minusDays(2)));

		mvc.perform(get("/api/produtos").param("categoriaId", String.valueOf(raiz))
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(3));

		mvc.perform(get("/api/produtos").param("categoriaId", String.valueOf(raiz)).param("promocao", "EM_PROMOCAO")
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[*].id", hasItem((int) emPromo)))
				.andExpect(jsonPath("$.content[*].id", not(hasItem((int) promoVencida))))
				.andExpect(jsonPath("$.content[*].id", not(hasItem((int) bola))))
				.andExpect(jsonPath("$.content[0].emPromocao").value(true));
	}

	@Test
	void filtroDeEstoqueExigeLoja() throws Exception {
		mvc.perform(get("/api/produtos").param("estoque", "SEM_SALDO").header("Authorization", bearer(tokenAdmin())))
				.andExpect(status().is(422));
	}

	@Test
	void operadorConsultaMasNaoCadastraProduto() throws Exception {
		String admin = tokenAdmin();
		long cat = criarCategoria(admin, unico("Livros"), null);
		long id = criarProduto(admin, cat, "Romance");
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR");
		String operador = token(login, "senha12345");

		mvc.perform(get("/api/produtos/" + id).header("Authorization", bearer(operador)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Romance"));
		mvc.perform(post("/api/produtos")
				.header("Authorization", bearer(operador))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"categoriaId\": %d, \"nome\": \"x\", \"preco\": 1}".formatted(cat)))
				.andExpect(status().isForbidden());
	}

}

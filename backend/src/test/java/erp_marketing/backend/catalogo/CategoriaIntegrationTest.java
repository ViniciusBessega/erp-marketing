package erp_marketing.backend.catalogo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import erp_marketing.backend.TesteIntegracaoBase;

/** RF16, RF17, RN08, RN09. */
class CategoriaIntegrationTest extends TesteIntegracaoBase {

	@Test
	void arvoreDeTresNiveisComCaminhoENivelCalculado() throws Exception {
		String admin = tokenAdmin();
		String raiz = unico("Roupas");
		long r = criarCategoria(admin, raiz, null);
		long f = criarCategoria(admin, "Feminino", r);
		long v = criarCategoria(admin, "Vestidos", f);

		mvc.perform(get("/api/categorias/arvore").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.id == %d)].nivel".formatted(r)).value(1))
				.andExpect(jsonPath("$[?(@.id == %d)].folha".formatted(r)).value(false))
				.andExpect(jsonPath("$[?(@.id == %d)].filhos[0].filhos[0].id".formatted(r)).value((int) v))
				.andExpect(jsonPath("$[?(@.id == %d)].filhos[0].filhos[0].caminho".formatted(r))
						.value(raiz + " › Feminino › Vestidos"));
	}

	@Test
	void quartoNivelEhRecusado() throws Exception {
		String admin = tokenAdmin();
		long n1 = criarCategoria(admin, unico("N1"), null);
		long n2 = criarCategoria(admin, "N2", n1);
		long n3 = criarCategoria(admin, "N3", n2);

		mvc.perform(post("/api/categorias")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\": \"N4\", \"categoriaPaiId\": %d}".formatted(n3)))
				.andExpect(status().is(422));
	}

	@Test
	void categoriaComProdutoNaoGanhaSubcategoria() throws Exception {
		String admin = tokenAdmin();
		long folha = criarCategoria(admin, unico("Calçados"), null);
		criarProduto(admin, folha, "Tênis");

		mvc.perform(post("/api/categorias")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\": \"Esportivos\", \"categoriaPaiId\": %d}".formatted(folha)))
				.andExpect(status().is(422));
	}

	@Test
	void soExcluiCategoriaVazia() throws Exception {
		String admin = tokenAdmin();
		long pai = criarCategoria(admin, unico("Acessórios"), null);
		long filha = criarCategoria(admin, "Bolsas", pai);

		mvc.perform(delete("/api/categorias/" + pai).header("Authorization", bearer(admin)))
				.andExpect(status().is(422));
		mvc.perform(delete("/api/categorias/" + filha).header("Authorization", bearer(admin)))
				.andExpect(status().isNoContent());
		mvc.perform(delete("/api/categorias/" + pai).header("Authorization", bearer(admin)))
				.andExpect(status().isNoContent());
	}

}

package erp_marketing.backend.analise;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import erp_marketing.backend.TesteIntegracaoBase;

/** Histórico de vendas de um produto por loja: totais sem as canceladas (RN07) e escopo do Operador (RN25). */
class VendasProdutoIntegrationTest extends TesteIntegracaoBase {

	String admin;
	long lojaA;
	long lojaB;
	long produto;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
		lojaA = criarLojaFisica(admin);
		lojaB = criarLojaFisica(admin);
		long categoria = criarCategoria(admin, unico("Papelaria"), null);
		produto = criarProduto(admin, categoria, unico("Caderno"), "10.00");
		darEntrada(admin, produto, lojaA, 50);
		darEntrada(admin, produto, lojaB, 50);

		LocalDateTime base = LocalDate.now().minusDays(20).atTime(10, 0);
		vender(lojaA, 2, "0.00", base);
		long cancelada = vender(lojaA, 1, "0.00", base.plusDays(1));
		mvc.perform(post("/api/vendas/%d/cancelar".formatted(cancelada)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk());
		vender(lojaB, 3, "3.00", base.plusDays(2)); // 3 × 10,00 − 3,00 = 27,00
	}

	@Test
	void resumoPorLojaSemAsCanceladas() throws Exception {
		mvc.perform(get("/api/produtos/%d/vendas/resumo".formatted(produto)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resumo.vendas").value(2))
				.andExpect(jsonPath("$.resumo.quantidade").value(5))
				.andExpect(jsonPath("$.resumo.receita").value(47.00))
				.andExpect(jsonPath("$.resumo.precoMedio").value(9.40))
				// Maior receita primeiro; o saldo é o atual (a venda cancelada devolveu 1 unidade)
				.andExpect(jsonPath("$.lojas.length()").value(2))
				.andExpect(jsonPath("$.lojas[0].lojaId").value(lojaB))
				.andExpect(jsonPath("$.lojas[0].quantidade").value(3))
				.andExpect(jsonPath("$.lojas[0].saldo").value(47))
				.andExpect(jsonPath("$.lojas[1].lojaId").value(lojaA))
				.andExpect(jsonPath("$.lojas[1].quantidade").value(2))
				.andExpect(jsonPath("$.lojas[1].saldo").value(48))
				.andExpect(jsonPath("$.meses.length()").value(12));
	}

	@Test
	void historicoMostraTodasAsVendasDaMaisRecenteParaAMaisAntiga() throws Exception {
		mvc.perform(get("/api/produtos/%d/vendas".formatted(produto)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(3))
				.andExpect(jsonPath("$.content[0].lojaId").value(lojaB))
				.andExpect(jsonPath("$.content[0].total").value(27.00))
				.andExpect(jsonPath("$.content[1].status").value("CANCELADA"))
				.andExpect(jsonPath("$.content[2].quantidade").value(2));

		mvc.perform(get("/api/produtos/%d/vendas".formatted(produto)).param("lojaId", String.valueOf(lojaA))
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.page.totalElements").value(2));
	}

	@Test
	void operadorSoVeAsLojasDele() throws Exception {
		String login = unico("op").toLowerCase();
		criarUsuario(admin, login, "OPERADOR", lojaA);
		String operador = token(login, "senha12345");

		mvc.perform(get("/api/produtos/%d/vendas/resumo".formatted(produto)).header("Authorization", bearer(operador)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resumo.quantidade").value(2))
				.andExpect(jsonPath("$.lojas.length()").value(1))
				.andExpect(jsonPath("$.lojas[0].lojaId").value(lojaA));
		mvc.perform(get("/api/produtos/%d/vendas".formatted(produto)).header("Authorization", bearer(operador)))
				.andExpect(jsonPath("$.page.totalElements").value(2));
		mvc.perform(get("/api/produtos/%d/vendas".formatted(produto)).param("lojaId", String.valueOf(lojaB))
				.header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
	}

	@Test
	void produtoInexistenteDa404() throws Exception {
		mvc.perform(get("/api/produtos/999999/vendas/resumo").header("Authorization", bearer(admin)))
				.andExpect(status().isNotFound());
	}

	/** Venda de balcão de um item do produto a R$ 10,00; devolve o id. */
	private long vender(long loja, int quantidade, String desconto, LocalDateTime quando) throws Exception {
		return criar(admin, "/api/vendas", """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX", "dataHora": "%s",
				 "itens": [{"produtoId": %d, "quantidade": %d, "precoUnitario": 10.00, "desconto": %s}]}
				""".formatted(loja, quando, produto, quantidade, desconto));
	}

}

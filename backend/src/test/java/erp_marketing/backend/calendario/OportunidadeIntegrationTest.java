package erp_marketing.backend.calendario;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import erp_marketing.backend.TesteIntegracaoBase;

/**
 * RF44 e RF45: datas dentro da janela de antecedência e comparativo de vendas por categoria na mesma data do ano
 * anterior. Cada teste cria a própria loja e filtra por ela, porque o banco é compartilhado.
 * <p>
 * A data usada nos comparativos é fixa em 15/06 com 10 dias de antecedência. Para o ano atual, a janela fica de
 * 06/06 a 15/06 do ano passado, e a base, os 12 meses antes disso: tudo no passado, em qualquer dia em que o
 * teste rodar.
 */
class OportunidadeIntegrationTest extends TesteIntegracaoBase {

	private static final String URL = "/api/datas-comemorativas";

	String admin;
	long loja;
	int ano;
	long data;
	LocalDate janelaInicio;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
		loja = criarLojaFisica(admin);
		ano = LocalDate.now().getYear();
		data = criar(admin, URL, """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 15, "mes": 6, "antecedenciaDias": 10}
				""".formatted(unico("Festa")));
		janelaInicio = LocalDate.of(ano - 1, 6, 6);
	}

	@Test
	void oportunidadesSaoAsDatasDentroDaAntecedencia() throws Exception {
		long dentro = criar(admin, URL, """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 10, "mes": 3, "antecedenciaDias": 10}
				""".formatted(unico("Dentro")));
		long fora = criar(admin, URL, """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 20, "mes": 3, "antecedenciaDias": 10}
				""".formatted(unico("Fora")));

		// Em 01/03: a de 10/03 está a 9 dias (≤ 10), a de 20/03 está a 19 dias
		mvc.perform(get(URL + "/oportunidades").param("data", "2026-03-01").param("lojaId", String.valueOf(loja))
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$[?(@.ocorrencia.dataComemorativaId == %d)].ocorrencia.diasAte".formatted(dentro))
						.value(contains(9)))
				.andExpect(jsonPath("$[?(@.ocorrencia.dataComemorativaId == %d)]".formatted(fora)).isEmpty())
				// a loja não tem venda nenhuma: sem histórico (RN23)
				.andExpect(jsonPath("$[?(@.ocorrencia.dataComemorativaId == %d)].comparativo.semHistorico"
						.formatted(dentro)).value(contains(true)));
	}

	@Test
	void semVendaNenhumaNaoHaHistorico() throws Exception {
		comparativo()
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ocorrencia.data").value(ano + "-06-15"))
				.andExpect(jsonPath("$.comparativo.dataAnoAnterior").value((ano - 1) + "-06-15"))
				.andExpect(jsonPath("$.comparativo.janelaInicio").value(janelaInicio.toString()))
				.andExpect(jsonPath("$.comparativo.baseInicio").value(janelaInicio.minusYears(1).toString()))
				.andExpect(jsonPath("$.comparativo.baseFim").value(janelaInicio.minusDays(1).toString()))
				.andExpect(jsonPath("$.comparativo.primeiraVenda").doesNotExist())
				.andExpect(jsonPath("$.comparativo.semHistorico").value(true))
				.andExpect(jsonPath("$.comparativo.categorias").isEmpty());
	}

	@Test
	void primeiraVendaDepoisDoInicioDaJanelaNaoEHistorico() throws Exception {
		// A empresa começou a registrar vendas no meio da janela do ano anterior: não tinha dados naquela época
		long produto = produtoComEstoque(unico("Doces"));
		vender(produto, 3, janelaInicio.plusDays(2).atTime(10, 0));

		comparativo()
				.andExpect(jsonPath("$.comparativo.primeiraVenda").value(janelaInicio.plusDays(2).toString()))
				.andExpect(jsonPath("$.comparativo.semHistorico").value(true))
				.andExpect(jsonPath("$.comparativo.categorias").isEmpty());
	}

	@Test
	void comHistoricoEZeroNaJanelaAQuantidadeEZero() throws Exception {
		// Havia vendas antes da janela, mas a categoria não vendeu nada na data: é um dado real
		String categoria = unico("Fantasias");
		long produto = produtoComEstoque(categoria);
		vender(produto, 5, janelaInicio.minusDays(30).atTime(15, 0));
		// venda cancelada dentro da janela não conta (RN07)
		long cancelada = vender(produto, 4, janelaInicio.plusDays(1).atTime(11, 0));
		mvc.perform(post("/api/vendas/%d/cancelar".formatted(cancelada)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk());

		comparativo()
				.andExpect(jsonPath("$.comparativo.semHistorico").value(false))
				.andExpect(jsonPath("$.comparativo.categorias.length()").value(1))
				.andExpect(jsonPath("$.comparativo.categorias[0].categoria").value(categoria))
				.andExpect(jsonPath("$.comparativo.categorias[0].quantidadeJanela").value(0))
				.andExpect(jsonPath("$.comparativo.categorias[0].receitaJanela").value(0.0))
				.andExpect(jsonPath("$.comparativo.categorias[0].quantidadeBase").value(5))
				.andExpect(jsonPath("$.comparativo.categorias[0].variacaoQuantidade").value(-100.0))
				.andExpect(jsonPath("$.comparativo.categorias[0].variacaoReceita").value(-100.0));
	}

	@Test
	void semVendaNaBaseAVariacaoENula() throws Exception {
		String antiga = unico("Antiga");
		String nova = unico("Nova");
		long produtoAntigo = produtoComEstoque(antiga);
		long produtoNovo = produtoComEstoque(nova);
		// A categoria antiga vendeu na base (há histórico); a nova só vendeu na janela
		vender(produtoAntigo, 2, janelaInicio.minusDays(60).atTime(9, 0));
		vender(produtoNovo, 3, janelaInicio.plusDays(5).atTime(16, 0));

		comparativo()
				.andExpect(jsonPath("$.comparativo.semHistorico").value(false))
				.andExpect(jsonPath("$.comparativo.categorias.length()").value(2))
				.andExpect(jsonPath("$.comparativo.categorias[?(@.categoria == '%s')].quantidadeJanela".formatted(nova))
						.value(contains(3)))
				.andExpect(jsonPath("$.comparativo.categorias[?(@.categoria == '%s')].quantidadeEsperada".formatted(nova))
						.value(contains(0.0)))
				.andExpect(jsonPath("$.comparativo.categorias[?(@.categoria == '%s')].variacaoQuantidade".formatted(nova))
						.value(contains((Object) null)))
				.andExpect(jsonPath("$.comparativo.categorias[?(@.categoria == '%s')].variacaoReceita".formatted(nova))
						.value(contains((Object) null)))
				.andExpect(jsonPath("$.comparativo.categorias[?(@.categoria == '%s')].variacaoQuantidade".formatted(antiga))
						.value(contains(-100.0)));
	}

	// ----- auxiliares -----

	private ResultActions comparativo() throws Exception {
		return mvc.perform(get(URL + "/%d/comparativo".formatted(data)).param("ano", String.valueOf(ano))
				.param("lojaId", String.valueOf(loja)).header("Authorization", bearer(admin)));
	}

	/** Produto numa categoria raiz nova (folha), com estoque na loja do teste. */
	private long produtoComEstoque(String categoria) throws Exception {
		long produto = criarProduto(admin, criarCategoria(admin, categoria, null), unico("Produto"), "10.00");
		darEntrada(admin, produto, loja, 100);
		return produto;
	}

	/** Venda no balcão de um item a R$ 10,00; devolve o id. */
	private long vender(long produto, int quantidade, LocalDateTime quando) throws Exception {
		return criar(admin, "/api/vendas", """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX", "dataHora": "%s",
				 "itens": [{"produtoId": %d, "quantidade": %d, "precoUnitario": 10.00}]}
				""".formatted(loja, quando, produto, quantidade));
	}

}

package erp_marketing.backend.venda;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;

/** RF24, RF31–RF34, RN16, RN18, RN25: fluxo venda → estoque → cancelamento. */
class VendaIntegrationTest extends TesteIntegracaoBase {

	String admin;
	long loja;
	long categoria;
	long produto;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
		loja = criarLojaFisica(admin);
		categoria = criarCategoria(admin, unico("Bazar"), null);
		produto = criarProduto(admin, categoria, unico("Caneca"), "10.00");
		darEntrada(admin, produto, loja, 10);
	}

	@Test
	void vendaCalculaOTotalBaixaOEstoqueEGravaAMovimentacao() throws Exception {
		String resposta = vender(admin, """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX",
				 "itens": [{"produtoId": %d, "quantidade": 3, "precoUnitario": 10.00, "desconto": 5.00}]}
				""".formatted(loja, produto))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.total").value(25.00))
				.andExpect(jsonPath("$.status").value("CONCLUIDA"))
				.andExpect(jsonPath("$.itens[0].subtotal").value(25.00))
				.andExpect(jsonPath("$.usuarioNome").value("Administrador"))
				.andReturn().getResponse().getContentAsString();
		long venda = id(resposta);

		assertSaldo(produto, loja, 7);
		mvc.perform(get("/api/estoque/lojas/%d/produtos/%d/movimentacoes".formatted(loja, produto))
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[0].tipo").value("SAIDA_VENDA"))
				.andExpect(jsonPath("$.content[0].quantidade").value(-3))
				.andExpect(jsonPath("$.content[0].vendaId").value(venda));
	}

	@Test
	void saldoInsuficienteEmUmItemRecusaAVendaInteiraSemGravarNada() throws Exception {
		long outro = criarProduto(admin, categoria, unico("Prato"), "10.00");
		darEntrada(admin, outro, loja, 1);

		vender(admin, """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "DINHEIRO",
				 "itens": [{"produtoId": %d, "quantidade": 2, "precoUnitario": 10},
				           {"produtoId": %d, "quantidade": 3, "precoUnitario": 10}]}
				""".formatted(loja, produto, outro))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("disponível 1, solicitado 3")));

		// A baixa do primeiro item foi desfeita junto (mesma transação) e a venda não existe
		assertSaldo(produto, loja, 10);
		assertSaldo(outro, loja, 1);
		mvc.perform(get("/api/vendas").param("lojaId", String.valueOf(loja)).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(0));
	}

	@Test
	void cancelamentoDevolveOEstoqueECancelarDeNovoEhRecusadoSemDevolverDeNovo() throws Exception {
		long venda = venderUm(4);
		assertSaldo(produto, loja, 6);

		cancelar(admin, venda)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("CANCELADA"))
				.andExpect(jsonPath("$.canceladaEm").isNotEmpty())
				.andExpect(jsonPath("$.canceladaPorNome").value("Administrador"));
		assertSaldo(produto, loja, 10);

		cancelar(admin, venda)
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("já foi cancelada")));
		assertSaldo(produto, loja, 10);

		// Entrada + saída + uma única devolução
		mvc.perform(get("/api/estoque/lojas/%d/produtos/%d/movimentacoes".formatted(loja, produto))
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(3))
				.andExpect(jsonPath("$.content[0].tipo").value("DEVOLUCAO_CANCELAMENTO"))
				.andExpect(jsonPath("$.content[0].quantidade").value(4));
	}

	@Test
	void cancelamentoDevolveOEstoqueMesmoComProdutoELojaDesativados() throws Exception {
		long venda = venderUm(2);
		mvc.perform(patch("/api/produtos/%d/desativar".formatted(produto)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk());
		mvc.perform(patch("/api/lojas/%d/desativar".formatted(loja)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk());

		cancelar(admin, venda).andExpect(status().isOk());
		assertSaldo(produto, loja, 10);
	}

	@Test
	void produtoInativoNaoEntraEmVendaNova() throws Exception {
		mvc.perform(patch("/api/produtos/%d/desativar".formatted(produto)).header("Authorization", bearer(admin)));
		vender(admin, umItem(loja, "BALCAO", null, 1))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("está inativo")));
	}

	@Test
	void canalIncompativelComOTipoDaLojaEhRecusado() throws Exception {
		vender(admin, umItem(loja, "ONLINE", null, 1))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("é só física")));
	}

	@Test
	void vendaOnlineExigePlataformaAtivaDaPropriaLoja() throws Exception {
		long[] mista = criarLojaMista();
		long[] outraMista = criarLojaMista();
		darEntrada(admin, produto, mista[0], 5);

		vender(admin, umItem(mista[0], "ONLINE", null, 1))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Escolha a plataforma da venda online."));
		vender(admin, umItem(mista[0], "ONLINE", outraMista[1], 1))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("não é uma plataforma ativa da loja")));
		vender(admin, umItem(mista[0], "ONLINE", mista[1], 1))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.plataformaNome").value("Site próprio"));
		vender(admin, umItem(mista[0], "BALCAO", null, 1)).andExpect(status().isCreated());
	}

	/** RN12: o preço unitário é o do produto na data da venda; o promocional só vale dentro do período. */
	@Test
	void precoUnitarioSegueAPromocaoNaDataDaVenda() throws Exception {
		LocalDate hoje = LocalDate.now();
		long promocional = criar(admin, "/api/produtos", """
				{"categoriaId": %d, "nome": "%s", "preco": 100.00, "precoPromocional": 80.00,
				 "promocaoInicio": "%s", "promocaoFim": "%s"}
				""".formatted(categoria, unico("Garrafa"), hoje.minusDays(5), hoje.plusDays(5)));
		darEntrada(admin, promocional, loja, 10);
		String dentro = LocalDateTime.now().minusMinutes(1).truncatedTo(ChronoUnit.SECONDS).toString();
		String antes = hoje.minusDays(10).atTime(10, 0).toString();

		// Dentro do período vale o promocional; o normal é recusado
		vender(admin, itemComData(promocional, dentro, "80.00")).andExpect(status().isCreated());
		vender(admin, itemComData(promocional, dentro, "100.00"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("80,00 (o preço promocional, válido até")))
				.andExpect(jsonPath("$.detail", containsString("use o campo desconto")));

		// Antes da promoção começar, o promocional é recusado e vale o normal
		vender(admin, itemComData(promocional, antes, "80.00"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("100,00 (o preço normal: a promoção vale só de")));
		vender(admin, itemComData(promocional, antes, "100.00")).andExpect(status().isCreated());

		// Produto sem promoção: só o preço do cadastro
		vender(admin, itemComData(produto, dentro, "9.99"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("o produto não está em promoção")));
	}

	@Test
	void dataFuturaEhRecusada() throws Exception {
		vender(admin, """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX", "dataHora": "%s",
				 "itens": [{"produtoId": %d, "quantidade": 1, "precoUnitario": 10}]}
				""".formatted(loja, LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.SECONDS), produto))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("A data e hora da venda não pode ser futura."));
	}

	@Test
	void operadorSoRegistraEConsultaNasSuasLojasENaoCancela() throws Exception {
		long outraLoja = criarLojaFisica(admin);
		darEntrada(admin, produto, outraLoja, 5);
		long vendaOutraLoja = id(vender(admin, umItem(outraLoja, "BALCAO", null, 1))
				.andReturn().getResponse().getContentAsString());

		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR", loja);
		String operador = token(login, "senha12345");

		long venda = id(vender(operador, umItem(loja, "BALCAO", null, 1))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.usuarioNome").value("Usuário " + login))
				.andReturn().getResponse().getContentAsString());

		vender(operador, umItem(outraLoja, "BALCAO", null, 1)).andExpect(status().isForbidden());
		mvc.perform(get("/api/vendas/%d".formatted(vendaOutraLoja)).header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/vendas").param("lojaId", String.valueOf(outraLoja))
				.header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		// Sem filtro de loja, só aparecem as vendas das lojas dele
		mvc.perform(get("/api/vendas").param("produtoId", String.valueOf(produto))
				.header("Authorization", bearer(operador)))
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(venda));

		cancelar(operador, venda).andExpect(status().isForbidden());
	}

	@Test
	void filtraPorPeriodoClienteProdutoEStatus() throws Exception {
		long cliente = criarCliente(admin, unico("Cliente"));
		long outro = criarProduto(admin, categoria, unico("Bule"), "10.00");
		darEntrada(admin, outro, loja, 5);

		long antiga = id(vender(admin, """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "CREDITO", "clienteId": %d,
				 "dataHora": "2025-03-10T14:30:00",
				 "itens": [{"produtoId": %d, "quantidade": 1, "precoUnitario": 10}]}
				""".formatted(loja, cliente, produto)).andReturn().getResponse().getContentAsString());
		long recente = id(vender(admin, umItem(loja, "BALCAO", null, 1).replace(
				"\"produtoId\": %d".formatted(produto), "\"produtoId\": %d".formatted(outro)))
				.andReturn().getResponse().getContentAsString());

		listar("dataInicio", "2025-03-10", "dataFim", "2025-03-10")
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(antiga))
				.andExpect(jsonPath("$.content[0].clienteId").value(cliente));
		listar("clienteId", String.valueOf(cliente))
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(antiga));
		listar("produtoId", String.valueOf(outro))
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(recente));
		listar("formaPagamento", "CREDITO")
				.andExpect(jsonPath("$.content.length()").value(1));

		cancelar(admin, recente);
		listar("status", "CANCELADA")
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].id").value(recente));
		// Ordem padrão: mais recente primeiro
		listar().andExpect(jsonPath("$.content[0].id").value(recente));
	}

	// ----- auxiliares -----

	private ResultActions vender(String token, String json) throws Exception {
		return mvc.perform(post("/api/vendas").header("Authorization", bearer(token))
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	private long venderUm(int quantidade) throws Exception {
		return id(vender(admin, umItem(loja, "BALCAO", null, quantidade))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString());
	}

	private String umItem(long lojaId, String canal, Long plataformaId, int quantidade) {
		return """
				{"lojaId": %d, "canal": "%s", "plataformaOnlineId": %s, "formaPagamento": "PIX",
				 "itens": [{"produtoId": %d, "quantidade": %d, "precoUnitario": 10}]}
				""".formatted(lojaId, canal, plataformaId, produto, quantidade);
	}

	private String itemComData(long produtoId, String dataHora, String preco) {
		return """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX", "dataHora": "%s",
				 "itens": [{"produtoId": %d, "quantidade": 1, "precoUnitario": %s}]}
				""".formatted(loja, dataHora, produtoId, preco);
	}

	private ResultActions cancelar(String token, long venda) throws Exception {
		return mvc.perform(post("/api/vendas/%d/cancelar".formatted(venda)).header("Authorization", bearer(token)));
	}

	/** Listagem restrita à loja do teste, com pares nome/valor de filtros. */
	private ResultActions listar(String... filtros) throws Exception {
		var requisicao = get("/api/vendas").param("lojaId", String.valueOf(loja)).header("Authorization", bearer(admin));
		for (int i = 0; i < filtros.length; i += 2) {
			requisicao.param(filtros[i], filtros[i + 1]);
		}
		return mvc.perform(requisicao);
	}

	private void assertSaldo(long produtoId, long lojaId, int esperado) throws Exception {
		mvc.perform(get("/api/produtos/%d".formatted(produtoId)).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.saldos[?(@.lojaId == %d)].quantidade".formatted(lojaId))
						.value(org.hamcrest.Matchers.contains(esperado)));
	}

	/** Loja mista com uma plataforma ("Site próprio"); devolve {lojaId, plataformaId}. */
	private long[] criarLojaMista() throws Exception {
		String resposta = mvc.perform(post("/api/lojas").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "%s", "tipo": "MISTA", "cep": "90010000", "logradouro": "Rua A", "numero": "1",
						 "cidade": "Porto Alegre", "uf": "RS", "horarioFuncionamento": "9h às 18h",
						 "plataformas": [{"nome": "Site próprio", "link": "https://loja.exemplo.com"}]}
						""".formatted(unico("Mista"))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		long plataforma = ((Number) JsonPath.read(resposta, "$.plataformas[0].id")).longValue();
		return new long[] { id(resposta), plataforma };
	}

}

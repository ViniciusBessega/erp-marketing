package erp_marketing.backend.analise;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.cliente.service.ValidadorCnpj;

/**
 * RF37–RF40, RN04–RN07, RN28: análises agregadas. O banco é compartilhado entre os testes, por isso cada
 * teste cria a própria loja e filtra as análises por ela.
 */
class AnaliseIntegrationTest extends TesteIntegracaoBase {

	String admin;
	long loja;
	long plataforma;
	long produto;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
		String resposta = mvc.perform(post("/api/lojas").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "%s", "tipo": "MISTA", "cep": "90010000", "logradouro": "Rua A", "numero": "1",
						 "cidade": "Porto Alegre", "uf": "RS", "horarioFuncionamento": "9h às 18h",
						 "plataformas": [{"nome": "Site próprio", "link": "https://loja.exemplo.com"}]}
						""".formatted(unico("Mista"))))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		loja = id(resposta);
		plataforma = ((Number) JsonPath.read(resposta, "$.plataformas[0].id")).longValue();
		long categoria = criarCategoria(admin, unico("Papelaria"), null);
		produto = criarProduto(admin, categoria, unico("Caderno"), "10.00");
		darEntrada(admin, produto, loja, 100);
	}

	@Test
	void oQueEQuandoUsaVendasAnonimasEIgnoraCanceladas() throws Exception {
		LocalDateTime quando = LocalDate.now().minusDays(10).atTime(14, 30);
		long cliente = pessoaFisica("FEMININO", null, "Caxias do Sul");
		consentir(cliente);

		vender(null, "BALCAO", "PIX", 2, "10.00", quando);            // anônima
		vender(cliente, "ONLINE", "CREDITO", 3, "10.00", quando);     // identificada, online
		long cancelada = vender(null, "BALCAO", "DINHEIRO", 5, "10.00", quando);
		mvc.perform(post("/api/vendas/%d/cancelar".formatted(cancelada)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk());

		analise("vendas")
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.resumo.vendas").value(2))
				.andExpect(jsonPath("$.resumo.quantidade").value(5))
				.andExpect(jsonPath("$.resumo.receita").value(50.00))
				.andExpect(jsonPath("$.resumo.ticketMedio").value(25.00))
				.andExpect(jsonPath("$.produtos[0].id").value((int) produto))
				.andExpect(jsonPath("$.produtos[0].quantidade").value(5))
				.andExpect(jsonPath("$.horas[14].vendas").value(2))
				.andExpect(jsonPath("$.horas.length()").value(24))
				.andExpect(jsonPath("$.diasSemana.length()").value(7))
				.andExpect(jsonPath("$.meses.length()").value(12))
				.andExpect(jsonPath("$.formasPagamento[?(@.chave == 'PIX')].vendas").value(contains(1)))
				.andExpect(jsonPath("$.formasPagamento[?(@.chave == 'DINHEIRO')].vendas").value(contains(0)))
				.andExpect(jsonPath("$.lojasCanais.length()").value(2));

		// Filtro de canal: só a venda online
		analise("vendas", "canal", "ONLINE")
				.andExpect(jsonPath("$.resumo.vendas").value(1))
				.andExpect(jsonPath("$.resumo.receita").value(30.00));

		// "Quem": a venda anônima fica de fora (RN04)
		analise("clientes")
				.andExpect(jsonPath("$.vendasDemografico").value(1))
				.andExpect(jsonPath("$.generos[?(@.chave == 'FEMININO')].vendas").value(contains(1)));
	}

	@Test
	void dataFinalIncluiOUltimoDiaInteiro() throws Exception {
		LocalDate ultimoDia = LocalDate.now().minusDays(5);
		vender(null, "BALCAO", "PIX", 1, "10.00", ultimoDia.atTime(17, 45));

		analise("vendas", "dataInicio", ultimoDia.minusDays(7).toString(), "dataFim", ultimoDia.toString())
				.andExpect(jsonPath("$.resumo.vendas").value(1));
		analise("vendas", "dataInicio", ultimoDia.minusDays(7).toString(), "dataFim", ultimoDia.minusDays(1).toString())
				.andExpect(jsonPath("$.resumo.vendas").value(0));
	}

	@Test
	void percentuaisDeIdentificacaoSeparamPessoaFisicaDePessoaJuridica() throws Exception {
		LocalDateTime quando = LocalDate.now().minusDays(3).atTime(10, 0);

		long consentida = pessoaFisica("MASCULINO", LocalDate.of(1990, 1, 1), "Caxias do Sul");
		consentir(consentida);
		long semConsentimento = pessoaFisica("FEMININO", LocalDate.of(1985, 1, 1), "Canoas");
		long revogada = pessoaFisica("FEMININO", LocalDate.of(1980, 1, 1), "Gravataí");
		consentir(revogada);
		mvc.perform(patch("/api/clientes/%d/consentimentos/revogar".formatted(revogada))
				.header("Authorization", bearer(admin))).andExpect(status().isOk());
		long anonimizada = pessoaFisica("OUTRO", LocalDate.of(1975, 1, 1), "Viamão");
		consentir(anonimizada);
		long empresa = pessoaJuridica("Pelotas");

		vender(consentida, "BALCAO", "PIX", 1, "10.00", quando);
		vender(semConsentimento, "BALCAO", "PIX", 1, "10.00", quando);
		vender(revogada, "BALCAO", "PIX", 1, "10.00", quando);
		vender(anonimizada, "BALCAO", "PIX", 1, "10.00", quando);
		vender(empresa, "BALCAO", "PIX", 1, "10.00", quando);
		// Anonimizado depois da compra (RF30): a venda continua, mas sai das análises de "quem"
		mvc.perform(post("/api/clientes/%d/anonimizar".formatted(anonimizada)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk());
		vender(null, "BALCAO", "PIX", 1, "10.00", quando);

		// 6 vendas: 1 identificada para gênero/idade (16,7%); 2 para cidade, contando a empresa (33,3%)
		analise("identificacao")
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].vendas").value(6))
				.andExpect(jsonPath("$[0].identificadasDemografico").value(1))
				.andExpect(jsonPath("$[0].identificadasCidade").value(2))
				.andExpect(jsonPath("$[0].percentualDemografico").value(16.7))
				.andExpect(jsonPath("$[0].percentualCidade").value(33.3));

		analise("clientes")
				.andExpect(jsonPath("$.vendasDemografico").value(1))
				.andExpect(jsonPath("$.vendasCidade").value(2))
				.andExpect(jsonPath("$.identificacaoGeral.percentualDemografico").value(16.7))
				// A empresa não entra em gênero nem em faixa etária...
				.andExpect(jsonPath("$.generos[?(@.chave == 'MASCULINO')].vendas").value(contains(1)))
				.andExpect(jsonPath("$.generos[?(@.chave == 'NAO_INFORMADO')].vendas").value(contains(0)))
				.andExpect(jsonPath("$.faixasEtarias[?(@.chave == 'NAO_INFORMADA')].vendas").value(contains(0)))
				// ...mas entra em cidade; quem não tem consentimento não entra em nada
				.andExpect(jsonPath("$.cidades.length()").value(2))
				.andExpect(jsonPath("$.cidades[?(@.chave == 'Pelotas/RS')].vendas").value(contains(1)))
				.andExpect(jsonPath("$.cidades[?(@.chave == 'Caxias do Sul/RS')].vendas").value(contains(1)))
				.andExpect(jsonPath("$.cidadePorProduto.length()").value(2))
				.andExpect(jsonPath("$.generoPorCategoria.length()").value(1));

		analise("dashboard")
				.andExpect(jsonPath("$.resumo.vendas").value(6))
				.andExpect(jsonPath("$.identificacao.percentualDemografico").value(16.7))
				.andExpect(jsonPath("$.identificacao.percentualCidade").value(33.3));
	}

	@Test
	void idadeECalculadaNaDataDaVenda() throws Exception {
		// Na data da venda o cliente tinha 24 anos; hoje já fez 25
		LocalDate diaDaVenda = LocalDate.now().minusDays(200);
		LocalDate nascimento = diaDaVenda.plusDays(50).minusYears(25);
		long cliente = pessoaFisica("FEMININO", nascimento, "Canoas");
		consentir(cliente);
		vender(cliente, "BALCAO", "PIX", 1, "10.00", diaDaVenda.atTime(9, 0));

		analise("clientes")
				.andExpect(jsonPath("$.faixasEtarias[?(@.chave == 'DE_18_A_24')].vendas").value(contains(1)))
				.andExpect(jsonPath("$.faixasEtarias[?(@.chave == 'DE_25_A_34')].vendas").value(contains(0)))
				.andExpect(jsonPath("$.faixaPorProduto[0].perfilRotulo").value("18–24"));
	}

	@Test
	void periodoInvertidoERecusado() throws Exception {
		analise("dashboard", "dataInicio", "2026-05-10", "dataFim", "2026-05-01")
				.andExpect(status().is(422));
	}

	@Test
	void operadorNaoAcessaAnalises() throws Exception {
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR", loja);
		String operador = token(login, "senha12345");
		for (String rota : new String[] { "dashboard", "vendas", "clientes", "identificacao" }) {
			mvc.perform(get("/api/analises/" + rota).header("Authorization", bearer(operador)))
					.andExpect(status().isForbidden());
		}
	}

	// ----- auxiliares -----

	/** GET /api/analises/{rota} filtrado pela loja do teste, com pares nome/valor de filtros extras. */
	private ResultActions analise(String rota, String... filtros) throws Exception {
		var requisicao = get("/api/analises/" + rota).param("lojaId", String.valueOf(loja))
				.header("Authorization", bearer(admin));
		for (int i = 0; i < filtros.length; i += 2) {
			requisicao.param(filtros[i], filtros[i + 1]);
		}
		return mvc.perform(requisicao);
	}

	/** Venda de um item do produto do teste; devolve o id. */
	private long vender(Long cliente, String canal, String forma, int quantidade, String preco, LocalDateTime quando)
			throws Exception {
		Long plataformaId = canal.equals("ONLINE") ? plataforma : null;
		return criar(admin, "/api/vendas", """
				{"lojaId": %d, "canal": "%s", "plataformaOnlineId": %s, "formaPagamento": "%s", "clienteId": %s,
				 "dataHora": "%s", "itens": [{"produtoId": %d, "quantidade": %d, "precoUnitario": %s}]}
				""".formatted(loja, canal, plataformaId, forma, cliente, quando, produto, quantidade, preco));
	}

	private long pessoaFisica(String genero, LocalDate nascimento, String cidade) throws Exception {
		String data = nascimento == null ? "null" : "\"" + nascimento + "\"";
		return criar(admin, "/api/clientes", """
				{"nome": "%s", "genero": "%s", "dataNascimento": %s, "cidade": "%s", "uf": "RS"}
				""".formatted(unico("Cliente"), genero, data, cidade));
	}

	private long pessoaJuridica(String cidade) throws Exception {
		return criar(admin, "/api/clientes", """
				{"tipoPessoa": "JURIDICA", "nome": "%s", "cnpj": "%s", "cidade": "%s", "uf": "RS"}
				""".formatted(unico("Empresa"), cnpjAleatorio(), cidade));
	}

	private void consentir(long cliente) throws Exception {
		mvc.perform(post("/api/clientes/%d/consentimentos".formatted(cliente)).header("Authorization", bearer(admin)))
				.andExpect(status().isCreated());
	}

	/** CNPJ numérico válido aleatório (único no banco compartilhado). */
	private static String cnpjAleatorio() {
		while (true) {
			String base = String.format("%08d", ThreadLocalRandom.current().nextInt(100_000_000)) + "0001";
			for (int dv = 0; dv < 100; dv++) {
				String cnpj = base + String.format("%02d", dv);
				if (ValidadorCnpj.valido(cnpj)) {
					return cnpj;
				}
			}
		}
	}

}

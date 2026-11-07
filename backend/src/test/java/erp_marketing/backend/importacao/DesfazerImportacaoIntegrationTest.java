package erp_marketing.backend.importacao;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.cliente.service.ValidadorCpf;

/** Descartar uma importação já confirmada desfaz os dados dela, ou recusa se algo já foi usado depois (V5). */
class DesfazerImportacaoIntegrationTest extends TesteIntegracaoBase {

	String admin;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
	}

	@Test
	void vendasImportadasSaoExcluidasEOArquivoPodeSerImportadoDeNovo() throws Exception {
		String loja = unico("Loja");
		long lojaId = criarLoja(loja);
		String produto = unico("Caneca");
		criarProduto(admin, criarCategoria(admin, unico("Bazar"), null), produto);
		String csv = """
				codigo_venda;data_hora;loja;canal;forma_pagamento;produto;quantidade;preco_unitario
				%s;05/09/2025 14:30;%s;balcão;Pix;%s;2;20,00
				""".formatted(unico("V"), loja, produto);
		long id = importar("VENDAS", csv, 1);

		descartar(id)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DESCARTADA"))
				.andExpect(jsonPath("$.desfeitaEm").isNotEmpty())
				.andExpect(jsonPath("$.podeDesfazer").value(false));
		mvc.perform(get("/api/vendas").param("lojaId", String.valueOf(lojaId)).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(0));

		// O código da venda ficou livre: o mesmo arquivo valida sem erros
		validar("VENDAS", csv).andExpect(jsonPath("$.linhasComErro").value(0));
		descartar(id).andExpect(status().is(422)).andExpect(jsonPath("$.detail").value("Esta importação já foi descartada."));
	}

	@Test
	void vendaImportadaCanceladaDepoisImpedeODescarte() throws Exception {
		String loja = unico("Loja");
		long lojaId = criarLoja(loja);
		String produto = unico("Caneca");
		criarProduto(admin, criarCategoria(admin, unico("Bazar"), null), produto);
		String csv = """
				codigo_venda;data_hora;loja;canal;forma_pagamento;produto;quantidade;preco_unitario
				%s;05/09/2025 14:30;%s;balcão;Pix;%s;2;20,00
				""".formatted(unico("V"), loja, produto);
		long id = importar("VENDAS", csv, 1);

		String vendas = mvc.perform(get("/api/vendas").param("lojaId", String.valueOf(lojaId))
				.header("Authorization", bearer(admin))).andReturn().getResponse().getContentAsString();
		long vendaId = ((Number) JsonPath.read(vendas, "$.content[0].id")).longValue();
		mvc.perform(post("/api/vendas/%d/cancelar".formatted(vendaId)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk());

		descartar(id)
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("1 venda(s) desta importação têm movimentação")));
		mvc.perform(get("/api/importacoes/" + id).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.status").value("CONFIRMADA"));
	}

	@Test
	void estoqueTiraSoOSaldoImportadoEMantemAsMovimentacoesDepois() throws Exception {
		String loja = unico("Loja");
		long lojaId = criarLoja(loja);
		String produto = unico("Caneca");
		long produtoId = criarProduto(admin, criarCategoria(admin, unico("Bazar"), null), produto, "10.00");
		long id = importar("ESTOQUE", """
				loja;produto;quantidade
				%s;%s;15
				""".formatted(loja, produto), 1);
		darEntrada(admin, produtoId, lojaId, 5); // entrada manual depois da importação: 20 no total

		descartar(id).andExpect(status().isOk());

		mvc.perform(get("/api/produtos/" + produtoId).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.saldos[0].quantidade").value(5));
		mvc.perform(get("/api/estoque/lojas/%d/produtos/%d/movimentacoes".formatted(lojaId, produtoId))
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].quantidade").value(5));
	}

	@Test
	void estoqueComParteDoSaldoImportadoJaVendidoNaoPodeSerDesfeito() throws Exception {
		String loja = unico("Loja");
		long lojaId = criarLoja(loja);
		String produto = unico("Caneca");
		long produtoId = criarProduto(admin, criarCategoria(admin, unico("Bazar"), null), produto, "10.00");
		long id = importar("ESTOQUE", """
				loja;produto;quantidade
				%s;%s;15
				""".formatted(loja, produto), 1);
		criar(admin, "/api/vendas", """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX",
				 "itens": [{"produtoId": %d, "quantidade": 3, "precoUnitario": 10}]}
				""".formatted(lojaId, produtoId));

		descartar(id)
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("tem saldo 12, menor que as 15 unidades importadas")));
		mvc.perform(get("/api/produtos/" + produtoId).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.saldos[0].quantidade").value(12));
	}

	@Test
	void categoriasEProdutosSaoExcluidosNaOrdemCertaERecusamSeEmUso() throws Exception {
		String raiz = unico("Vestuário");
		long importacaoCategorias = importar("CATEGORIAS", """
				caminho
				%s > Feminino > Vestidos
				""".formatted(raiz), 1);
		String produtosCsv = """
				nome;categoria;preco
				%s;%s > Feminino > Vestidos;99,90
				""".formatted(unico("Vestido"), raiz);
		long importacaoProdutos = importar("PRODUTOS", produtosCsv, 1);

		// A categoria tem produto: recusa
		descartar(importacaoCategorias)
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("1 produto(s) estão em categorias desta importação")));

		// Desfaz os produtos, depois as categorias (os três níveis)
		descartar(importacaoProdutos).andExpect(status().isOk());
		descartar(importacaoCategorias).andExpect(status().isOk());
		mvc.perform(get("/api/categorias/arvore").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[*].nome", not(hasItem(raiz))));
	}

	@Test
	void produtoImportadoComEstoqueNaoPodeSerDesfeito() throws Exception {
		String categoria = unico("Bazar");
		criarCategoria(admin, categoria, null);
		String nome = unico("Caneca");
		long id = importar("PRODUTOS", """
				nome;categoria;preco
				%s;%s;10,00
				""".formatted(nome, categoria), 1);
		long produtoId = idDoProduto(nome);
		darEntrada(admin, produtoId, criarLojaFisica(admin), 2);

		descartar(id)
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("têm movimentações de estoque")));
	}

	@Test
	void clientesSemVendaSaoExcluidosComOConsentimento() throws Exception {
		String nome = unico("Maria");
		String cpf = cpfAleatorio();
		long id = importar("CLIENTES", """
				nome;cpf;consentimento_lgpd_em
				%s;%s;10/01/2026
				""".formatted(nome, cpf), 1);
		long clienteId = idDoCliente(cpf);

		descartar(id).andExpect(status().isOk());
		mvc.perform(get("/api/clientes/" + clienteId).header("Authorization", bearer(admin)))
				.andExpect(status().isNotFound());
	}

	@Test
	void clienteImportadoComVendaNaoPodeSerDesfeito() throws Exception {
		String cpf = cpfAleatorio();
		long id = importar("CLIENTES", """
				nome;cpf
				%s;%s
				""".formatted(unico("João"), cpf), 1);
		long lojaId = criarLojaFisica(admin);
		long produtoId = criarProduto(admin, criarCategoria(admin, unico("Bazar"), null), unico("Caneca"), "10.00");
		darEntrada(admin, produtoId, lojaId, 5);
		criar(admin, "/api/vendas", """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX", "clienteId": %d,
				 "itens": [{"produtoId": %d, "quantidade": 1, "precoUnitario": 10}]}
				""".formatted(lojaId, idDoCliente(cpf), produtoId));

		descartar(id)
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("1 cliente(s) desta importação já têm vendas")));
	}

	// ---------- auxiliares ----------

	/** Valida e confirma o arquivo; devolve o id da importação. */
	private long importar(String tipo, String csv, int linhas) throws Exception {
		String resposta = validar(tipo, csv)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.linhasComErro").value(0))
				.andExpect(jsonPath("$.totalLinhas").value(linhas))
				.andReturn().getResponse().getContentAsString();
		long id = id(resposta);
		mvc.perform(multipart("/api/importacoes/%d/confirmar".formatted(id)).file(arquivo(csv))
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.podeDesfazer").value(true));
		return id;
	}

	private ResultActions validar(String tipo, String csv) throws Exception {
		return mvc.perform(multipart("/api/importacoes/validar").file(arquivo(csv)).param("tipo", tipo)
				.header("Authorization", bearer(admin)));
	}

	private ResultActions descartar(long id) throws Exception {
		return mvc.perform(post("/api/importacoes/%d/descartar".formatted(id)).header("Authorization", bearer(admin)));
	}

	private static MockMultipartFile arquivo(String csv) {
		return new MockMultipartFile("arquivo", "dados.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
	}

	private long criarLoja(String nome) throws Exception {
		return criar(admin, "/api/lojas", """
				{"nome": "%s", "tipo": "FISICA", "cep": "90010000", "logradouro": "Rua A", "numero": "1",
				 "cidade": "Porto Alegre", "uf": "RS", "horarioFuncionamento": "9h às 18h"}
				""".formatted(nome));
	}

	private long idDoProduto(String nome) throws Exception {
		String resposta = mvc.perform(get("/api/produtos").param("nome", nome).header("Authorization", bearer(admin)))
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(resposta, "$.content[0].id")).longValue();
	}

	private long idDoCliente(String cpf) throws Exception {
		String resposta = mvc.perform(get("/api/clientes").param("documento", cpf).header("Authorization", bearer(admin)))
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(resposta, "$.content[0].id")).longValue();
	}

	/** CPF válido aleatório (o banco é compartilhado entre os testes e o CPF é único). */
	private static String cpfAleatorio() {
		while (true) {
			String base = String.format("%09d", ThreadLocalRandom.current().nextInt(1_000_000_000));
			for (int dv = 0; dv < 100; dv++) {
				String cpf = base + String.format("%02d", dv);
				if (ValidadorCpf.valido(cpf)) {
					return cpf;
				}
			}
		}
	}

}

package erp_marketing.backend.importacao;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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
import erp_marketing.backend.cliente.service.ValidadorCnpj;
import erp_marketing.backend.cliente.service.ValidadorCpf;

/** RF35, RF36: validação por linha, confirmação tudo ou nada e regras de cada tipo de arquivo. */
class ImportacaoIntegrationTest extends TesteIntegracaoBase {

	String admin;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
	}

	// ---------- categorias ----------

	@Test
	void categoriasCriamOsNiveisQueFaltamEReaproveitamOsExistentes() throws Exception {
		String raiz = unico("Vestuário");
		String semSubcategorias = unico("Calçados"); // o caso comum: categoria de um nível só
		String csv = """
				caminho
				%2$s
				%1$s > Feminino > Vestidos
				%1$s > Feminino > Saias
				%1$s > Infantil
				""".formatted(raiz, semSubcategorias);

		long id = validarSemErros("CATEGORIAS", csv, 4);
		confirmar(id, csv).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CONFIRMADA"));

		mvc.perform(get("/api/categorias/arvore").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[?(@.nome == '%s')].nivel".formatted(semSubcategorias), hasItem(1)))
				.andExpect(jsonPath("$[?(@.nome == '%s')].folha".formatted(semSubcategorias), hasItem(true)))
				.andExpect(jsonPath("$[?(@.nome == '%s')].filhos[*].nome".formatted(raiz), hasItem("Feminino")))
				.andExpect(jsonPath("$[?(@.nome == '%s')].filhos[*].nome".formatted(raiz), hasItem("Infantil")));

		// Reimportar: as categorias já existem; um caminho com 4 níveis passa do limite
		String segundo = csv + raiz + " > A > B > C\n";
		validar("CATEGORIAS", segundo)
				.andExpect(jsonPath("$.linhasComErro").value(5))
				.andExpect(jsonPath("$.erros[0].mensagem").value("Esta categoria já está cadastrada."))
				.andExpect(jsonPath("$.erros[4].mensagem", containsString("no máximo 3 níveis")));
	}

	// ---------- produtos: erros por linha e tudo ou nada ----------

	@Test
	void errosSaoRelatadosPorLinhaENadaEGravadoAteConfirmarSemErros() throws Exception {
		String categoria = unico("Bazar");
		criarCategoria(admin, categoria, null);
		String caneca = unico("Caneca");
		String csv = """
				nome;categoria;preco;preco_promocional;promocao_inicio;promocao_fim
				%1$s;%2$s;29,90;;;
				Prato;%2$s;abc;;;
				Copo;Inexistente;10;;;
				Jarra;%2$s;50;60;01/11/2026;30/11/2026
				""".formatted(caneca, categoria);

		String resposta = validar("PRODUTOS", csv)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.status").value("VALIDADA"))
				.andExpect(jsonPath("$.totalLinhas").value(4))
				.andExpect(jsonPath("$.linhasComErro").value(3))
				.andExpect(jsonPath("$.erros[0].linha").value(3))
				.andExpect(jsonPath("$.erros[0].campo").value("preco"))
				.andExpect(jsonPath("$.erros[1].linha").value(4))
				.andExpect(jsonPath("$.erros[1].campo").value("categoria"))
				.andExpect(jsonPath("$.erros[2].mensagem").value("O preço promocional deve ser menor que o preço."))
				.andReturn().getResponse().getContentAsString();

		// Tudo ou nada: com erro não confirma, e nem a linha válida foi gravada
		confirmar(id(resposta), csv).andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("3 linha(s) com erro")));
		mvc.perform(get("/api/produtos").param("nome", caneca).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(0));

		// Arquivo corrigido
		String corrigido = """
				nome;categoria;preco;preco_promocional;promocao_inicio;promocao_fim
				%1$s;%2$s;29,90;19,90;01/11/2026;30/11/2026
				""".formatted(caneca, categoria);
		confirmar(validarSemErros("PRODUTOS", corrigido, 1), corrigido).andExpect(status().isOk());
		mvc.perform(get("/api/produtos").param("nome", caneca).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[0].preco").value(29.90))
				.andExpect(jsonPath("$.content[0].precoPromocional").value(19.90));

		// O mesmo nome na mesma categoria não entra de novo
		validar("PRODUTOS", corrigido).andExpect(jsonPath("$.erros[0].mensagem")
				.value("Já existe um produto com este nome nesta categoria."));
	}

	// ---------- clientes ----------

	@Test
	void clientesPessoaFisicaComConsentimentoEEmpresaComValidacaoDeDocumentos() throws Exception {
		String cpf = cpfAleatorio();
		String cnpj = cnpjAleatorio();
		String maria = unico("Maria");
		String csv = """
				tipo_pessoa;nome;cpf;cnpj;data_nascimento;genero;uf;consentimento_lgpd_em
				;%1$s;%2$s;;15/03/1990;feminino;rs;10/01/2026
				PJ;%3$s;;%4$s;;;;
				;Repetida;%2$s;;;;;
				;CPF errado;11111111111;;;;;
				empresa;Sem CNPJ;;;;;;
				;Com CNPJ;;%4$s;;;;
				""".formatted(maria, formatarCpf(cpf), unico("Empresa"), cnpj);

		validar("CLIENTES", csv)
				.andExpect(jsonPath("$.linhasComErro").value(4))
				.andExpect(jsonPath("$.erros[0].linha").value(4))
				.andExpect(jsonPath("$.erros[0].mensagem", containsString("CPF repetido no arquivo")))
				.andExpect(jsonPath("$.erros[1].mensagem").value("CPF inválido. Confira os números digitados."))
				.andExpect(jsonPath("$.erros[2].mensagem").value("Empresa precisa do CNPJ."))
				.andExpect(jsonPath("$.erros[3].mensagem", containsString("não se aplica a pessoa física")));

		String corrigido = csv.lines().limit(3).reduce("", (a, b) -> a + b + "\n");
		confirmar(validarSemErros("CLIENTES", corrigido, 2), corrigido).andExpect(status().isOk());

		String lista = mvc.perform(get("/api/clientes").param("documento", cpf).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[0].nome").value(maria))
				.andReturn().getResponse().getContentAsString();
		long clienteId = ((Number) JsonPath.read(lista, "$.content[0].id")).longValue();
		mvc.perform(get("/api/clientes/" + clienteId).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.genero").value("FEMININO"))
				.andExpect(jsonPath("$.uf").value("RS"))
				.andExpect(jsonPath("$.consentimentoAtivo").value(true));
		mvc.perform(get("/api/clientes").param("documento", cnpj).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[0].tipoPessoa").value("JURIDICA"));
	}

	// ---------- estoque ----------

	@Test
	void estoqueLancaEntradaDeSaldoInicialERecusaQuemJaTemSaldo() throws Exception {
		String loja = unico("Loja");
		long lojaId = criarLoja(loja);
		String produto = unico("Caneca");
		long produtoId = criarProduto(admin, criarCategoria(admin, unico("Bazar"), null), produto);
		String csv = """
				loja;produto;quantidade;estoque_minimo
				%s;%s;15;3
				""".formatted(loja.toUpperCase(), produto);

		long id = validarSemErros("ESTOQUE", csv, 1);
		confirmar(id, csv).andExpect(status().isOk());

		mvc.perform(get("/api/produtos/" + produtoId).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.saldos[0].quantidade").value(15))
				.andExpect(jsonPath("$.saldos[0].estoqueMinimo").value(3));
		mvc.perform(get("/api/estoque/lojas/%d/produtos/%d/movimentacoes".formatted(lojaId, produtoId))
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[0].tipo").value("ENTRADA"))
				.andExpect(jsonPath("$.content[0].observacao").value("Saldo inicial – importação nº " + id));

		validar("ESTOQUE", csv).andExpect(jsonPath("$.erros[0].mensagem", containsString("já tem saldo 15")));
	}

	// ---------- vendas ----------

	@Test
	void vendasAgrupamItensCalculamOTotalNaoMexemNoEstoqueENaoDuplicam() throws Exception {
		String loja = unico("Loja");
		long lojaId = criarLoja(loja);
		long categoria = criarCategoria(admin, unico("Bazar"), null);
		String caneca = unico("Caneca");
		String prato = unico("Prato");
		long canecaId = criarProduto(admin, categoria, caneca);
		criarProduto(admin, categoria, prato);
		darEntrada(admin, canecaId, lojaId, 5);
		String v1 = unico("V");
		String v2 = unico("V");
		String csv = """
				codigo_venda;data_hora;loja;canal;forma_pagamento;produto;quantidade;preco_unitario;desconto
				%1$s;05/09/2025 14:30;%3$s;balcão;Pix;%4$s;3;20,00;5,00
				%1$s;05/09/2025 14:30;%3$s;balcão;Pix;%5$s;1;10,00;
				%2$s;06/09/2025 10:00;%3$s;BALCAO;cartão de crédito;%4$s;10;20,00;
				""".formatted(v1, v2, loja, caneca, prato);

		confirmar(validarSemErros("VENDAS", csv, 3), csv).andExpect(status().isOk());

		mvc.perform(get("/api/vendas").param("lojaId", String.valueOf(lojaId)).param("sort", "dataHora")
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].total").value(65.00))
				.andExpect(jsonPath("$.content[1].total").value(200.00))
				.andExpect(jsonPath("$.content[1].formaPagamento").value("CREDITO"));
		// Vendas antigas não baixam o estoque (e por isso a de 10 canecas entrou com saldo 5)
		mvc.perform(get("/api/produtos/" + canecaId).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.saldos[0].quantidade").value(5));

		// Reimportar o mesmo arquivo: os códigos já existem
		validar("VENDAS", csv)
				.andExpect(jsonPath("$.linhasComErro").value(2))
				.andExpect(jsonPath("$.erros[0].mensagem", containsString("já foi importada")));
	}

	@Test
	void vendasRecusamCodigoForaDeSequenciaCabecalhoDiferenteECanalIncompativel() throws Exception {
		String loja = unico("Loja");
		criarLoja(loja);
		String caneca = unico("Caneca");
		String prato = unico("Prato");
		long categoria = criarCategoria(admin, unico("Bazar"), null);
		criarProduto(admin, categoria, caneca);
		criarProduto(admin, categoria, prato);
		String a = unico("A");
		String b = unico("B");
		String csv = """
				codigo_venda;data_hora;loja;canal;plataforma;forma_pagamento;produto;quantidade;preco_unitario
				%1$s;05/09/2025 14:30;%3$s;BALCAO;;PIX;%4$s;1;10
				%1$s;05/09/2025 14:30;%3$s;BALCAO;;DINHEIRO;%5$s;1;10
				%2$s;05/09/2025 15:00;%3$s;ONLINE;Site;PIX;%4$s;1;10
				%1$s;05/09/2025 14:30;%3$s;BALCAO;;PIX;%5$s;1;10
				""".formatted(a, b, loja, caneca, prato);

		validar("VENDAS", csv)
				.andExpect(jsonPath("$.linhasComErro").value(3))
				.andExpect(jsonPath("$.erros[0].linha").value(3))
				.andExpect(jsonPath("$.erros[0].campo").value("forma_pagamento"))
				.andExpect(jsonPath("$.erros[1].linha").value(4))
				.andExpect(jsonPath("$.erros[1].mensagem", containsString("é só física")))
				.andExpect(jsonPath("$.erros[2].linha").value(5))
				.andExpect(jsonPath("$.erros[2].mensagem", containsString("já foi usado na linha 2")));
	}

	// ---------- fluxo e permissões ----------

	@Test
	void descartarEncerraAImportacaoEConfirmarExigeOMesmoArquivo() throws Exception {
		String csv = "caminho\n" + unico("Casa") + "\n";
		long id = validarSemErros("CATEGORIAS", csv, 1);

		mvc.perform(multipart("/api/importacoes/%d/confirmar".formatted(id))
				.file(new MockMultipartFile("arquivo", "outro.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8)))
				.header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("não é o mesmo que foi validado")));
		confirmar(id, csv + unico("Mais") + "\n").andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("não é o mesmo que foi validado")));

		mvc.perform(post("/api/importacoes/%d/descartar".formatted(id)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DESCARTADA"));
		confirmar(id, csv).andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Esta importação já foi descartada."));

		mvc.perform(get("/api/importacoes").param("status", "DESCARTADA").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[*].id", hasItem((int) id)));
	}

	@Test
	void cabecalhoSemColunaObrigatoriaERecusadoSemRegistrarImportacao() throws Exception {
		validar("PRODUTOS", "nome;preco\nCaneca;10\n")
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", containsString("Faltam colunas obrigatórias no cabeçalho: categoria")));
	}

	@Test
	void modeloTemCabecalhoEExemplo() throws Exception {
		mvc.perform(get("/api/importacoes/modelos/VENDAS").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(header().string("Content-Disposition", containsString("modelo-vendas.csv")))
				.andExpect(content().string(containsString("codigo_venda;data_hora;loja;canal")));
	}

	@Test
	void operadorNaoImporta() throws Exception {
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR");
		String operador = token(login, "senha12345");

		mvc.perform(multipart("/api/importacoes/validar").file(arquivo("caminho\nX\n")).param("tipo", "CATEGORIAS")
				.header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/importacoes").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
	}

	// ---------- auxiliares ----------

	private ResultActions validar(String tipo, String csv) throws Exception {
		return mvc.perform(multipart("/api/importacoes/validar").file(arquivo(csv)).param("tipo", tipo)
				.header("Authorization", bearer(admin)));
	}

	/** Valida esperando nenhum erro e devolve o id da importação. */
	private long validarSemErros(String tipo, String csv, int linhas) throws Exception {
		String resposta = validar(tipo, csv)
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.linhasComErro").value(0))
				.andExpect(jsonPath("$.totalLinhas").value(linhas))
				.andReturn().getResponse().getContentAsString();
		return id(resposta);
	}

	private ResultActions confirmar(long id, String csv) throws Exception {
		return mvc.perform(multipart("/api/importacoes/%d/confirmar".formatted(id)).file(arquivo(csv))
				.header("Authorization", bearer(admin)));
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

	private static String formatarCpf(String cpf) {
		return cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-" + cpf.substring(9);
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

package erp_marketing.backend.campanha;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.slm.ModeloLinguagemFalso;

/**
 * Campanhas com a SLM (RF44, RF48–RF50) usando o modelo falso no lugar do Ollama. Cada teste cria a própria
 * loja, categorias e produtos, porque o banco é compartilhado entre as classes de teste.
 */
class CampanhaSlmIntegrationTest extends TesteIntegracaoBase {

	private static final String URL = "/api/campanhas";

	@Autowired
	ModeloLinguagemFalso modelo;

	@Autowired
	JdbcTemplate jdbc;

	String admin;
	long loja;
	long folha;
	long produto;
	long produtoSemSaldo;
	long produtoOutraCategoria;

	@BeforeEach
	void preparar() throws Exception {
		modelo.reiniciar();
		admin = tokenAdmin();
		loja = criarLojaFisica(admin);
		long raiz = criarCategoria(admin, unico("Roupas"), null);
		folha = criarCategoria(admin, unico("Vestidos"), raiz);
		long outra = criarCategoria(admin, unico("Camisas"), raiz);
		produto = criarProduto(admin, folha, unico("Vestido"));
		darEntrada(admin, produto, loja, 10);
		produtoSemSaldo = criarProduto(admin, folha, unico("Vestido sem saldo"));
		produtoOutraCategoria = criarProduto(admin, outra, unico("Camisa"));
		darEntrada(admin, produtoOutraCategoria, loja, 5);
	}

	@Test
	void criaRascunhoComBriefingERegistraOEnvio() throws Exception {
		String resposta = campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "categoriaId": %d}
				""".formatted(loja, folha))
				.andExpect(jsonPath("$.status").value("RASCUNHO"))
				.andExpect(jsonPath("$.origem").value("MANUAL"))
				.andExpect(jsonPath("$.produtoId").value(produto))
				.andExpect(jsonPath("$.categoriaId").value(folha))
				.andExpect(jsonPath("$.briefing.chamadaParaAcao").value("Visite a loja"))
				.andExpect(jsonPath("$.briefing.redeSocial").value("INSTAGRAM"))
				// RN15: a loja não tem vendas, então a confiança é baixa e o aviso aparece mesmo que o modelo esqueça
				.andExpect(jsonPath("$.baixaConfianca").value(true))
				.andExpect(jsonPath("$.briefing.avisoDados").value(containsString("abaixo do mínimo")))
				.andExpect(jsonPath("$.envio.finalidade").value("BRIEFING"))
				.andExpect(jsonPath("$.envio.tipo").value("ATUALIZACAO"))
				.andExpect(jsonPath("$.envio.aceito").value(true))
				.andExpect(jsonPath("$.envio.tentativa").value(1))
				.andReturn().getResponse().getContentAsString();

		// O envio guarda exatamente o corpo mandado ao Ollama
		long envio = ((Number) JsonPath.read(resposta, "$.envio.id")).longValue();
		mvc.perform(get("/api/slm/contextos/" + envio).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.conteudo.stream").value(false))
				.andExpect(jsonPath("$.conteudo.think").value(false))
				.andExpect(jsonPath("$.conteudo.options.temperature").value(0.7))
				.andExpect(jsonPath("$.conteudo.options.num_ctx").value(8192))
				.andExpect(jsonPath("$.conteudo.format.required").isArray())
				.andExpect(jsonPath("$.dadosEnviados.produtosCandidatos[0].id").value(produto))
				.andExpect(jsonPath("$.dadosEnviados.produtosCandidatos.length()").value(1))
				.andExpect(jsonPath("$.dadosEnviados.confianca.baixaConfianca").value(true))
				.andExpect(jsonPath("$.dadosEnviados.loja.endereco").value(containsString("Rua dos Andradas")))
				.andExpect(jsonPath("$.resposta").value(containsString("produtoId")));
	}

	@Test
	void dadoPessoalDeClienteNaoVaiParaASlm() throws Exception {
		String nome = unico("Fulana Cliente");
		String email = unico("fulana") + "@teste.com";
		long cliente = criar(admin, "/api/clientes", """
				{"nome": "%s", "email": "%s", "telefone": "51999990000", "cidade": "Canoas", "uf": "RS"}
				""".formatted(nome, email));
		criar(admin, "/api/vendas", """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX", "clienteId": %d, "dataHora": "%s",
				 "itens": [{"produtoId": %d, "quantidade": 1, "precoUnitario": 99.90}]}
				""".formatted(loja, cliente, LocalDateTime.now().minusHours(1).withNano(0), produto));

		String resposta = campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "FACEBOOK", "formato": "STORIES", "produtoId": %d}
				""".formatted(loja, produto))
				.andReturn().getResponse().getContentAsString();
		long envio = ((Number) JsonPath.read(resposta, "$.envio.id")).longValue();

		// RN13: o que foi enviado tem a venda agregada, mas nunca nome, e-mail ou telefone do cliente
		mvc.perform(get("/api/slm/contextos/" + envio).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.dadosEnviados.vendas.totalVendas").value(1))
				.andExpect(jsonPath("$.conteudo.messages[1].content").value(not(containsString(nome))))
				.andExpect(jsonPath("$.conteudo.messages[1].content").value(not(containsString(email))))
				.andExpect(jsonPath("$.conteudo.messages[1].content").value(not(containsString("51999990000"))));
	}

	@Test
	void produtoSemSaldoNaoEntraEmCampanha() throws Exception {
		pedirCampanha(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "produtoId": %d}
				""".formatted(loja, produtoSemSaldo))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("não tem saldo")));
		assertThat(modelo.pedidos()).isEmpty();
	}

	@Test
	void produtoForaDaCategoriaEhRecusado() throws Exception {
		pedirCampanha(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED",
				 "produtoId": %d, "categoriaId": %d}
				""".formatted(loja, produtoOutraCategoria, folha))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("não pertence à categoria")));
	}

	@Test
	void canalIncompativelComALojaEhRecusado() throws Exception {
		pedirCampanha(admin, """
				{"lojaId": %d, "canalAlvo": "ONLINE", "redeSocial": "INSTAGRAM", "formato": "FEED"}
				""".formatted(loja))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("só física")));
	}

	@Test
	void respostaInvalidaDuasVezesNaoCriaCampanha() throws Exception {
		modelo.enfileirar("isto não é JSON", "{\"produtoId\": 999999}");
		String tarefa = tarefaTerminada(admin, pedirCampanha(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED"}
				""".formatted(loja)));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).isEqualTo("ERRO");
		assertThat((String) JsonPath.read(tarefa, "$.erro")).contains("duas respostas fora do formato");
		assertThat((Object) JsonPath.read(tarefa, "$.campanhaId")).isNull();

		mvc.perform(get(URL).param("lojaId", String.valueOf(loja)).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.page.totalElements").value(0));
		// As duas tentativas ficaram registradas, com o motivo da recusa
		mvc.perform(get("/api/slm/contextos").param("finalidade", "BRIEFING").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[0].tentativa").value(2))
				.andExpect(jsonPath("$.content[0].aceito").value(false))
				.andExpect(jsonPath("$.content[0].erro").value(containsString("produtosCandidatos")))
				.andExpect(jsonPath("$.content[1].tentativa").value(1))
				.andExpect(jsonPath("$.content[1].erro").value(containsString("JSON")));
	}

	@Test
	void novaTentativaDizAoModeloOQueCorrigir() throws Exception {
		modelo.enfileirar("lixo");
		campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "categoriaId": %d}
				""".formatted(loja, folha))
				.andExpect(jsonPath("$.envio.tentativa").value(2));
		assertThat(modelo.pedidos()).hasSize(2);
		assertThat(modelo.pedidos().get(1).mensagem()).contains("ATENÇÃO: sua resposta anterior foi recusada");
	}

	@Test
	void avisaQuandoOsTokensPassamDe90PorCentoDoContexto() throws Exception {
		modelo.tokensEntrada(7500);
		campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "categoriaId": %d}
				""".formatted(loja, folha))
				.andExpect(jsonPath("$.envio.tokensEntrada").value(7500))
				.andExpect(jsonPath("$.envio.alertaContexto").value(true));
	}

	@Test
	void sugestoesUsamSoProdutosComSaldo() throws Exception {
		String tarefa = tarefaTerminada(admin, mvc.perform(post(URL + "/sugestoes")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"lojaId": %d, "categoriaId": %d}
						""".formatted(loja, folha))));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).isEqualTo("CONCLUIDA");
		assertThat(((Number) JsonPath.read(tarefa, "$.sugestoes.sugestoes[0].produtoId")).longValue())
				.isEqualTo(produto);
		assertThat((Integer) JsonPath.read(tarefa, "$.sugestoes.sugestoes[0].saldo")).isEqualTo(10);
		assertThat((Boolean) JsonPath.read(tarefa, "$.sugestoes.baixaConfianca")).isTrue();
		assertThat((Object) JsonPath.read(tarefa, "$.sugestoes.contextoSlmId")).isInstanceOf(Number.class);
		// A tarefa guarda o pedido com o canal já resolvido (loja física: balcão), para a tela refazer o formulário
		assertThat((String) JsonPath.read(tarefa, "$.pedidoSugestoes.canalAlvo")).isEqualTo("BALCAO");
		assertThat(modelo.pedidos().get(0).mensagem()).contains("OBRIGATÓRIO").doesNotContain(
				"\"id\":" + produtoSemSaldo + ",");
	}

	@Test
	void regeneraEDescartaORascunho() throws Exception {
		String resposta = campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "categoriaId": %d}
				""".formatted(loja, folha))
				.andReturn().getResponse().getContentAsString();
		long campanha = id(resposta);
		int envioAnterior = JsonPath.read(resposta, "$.envio.id");

		String tarefa = tarefaTerminada(admin, mvc.perform(post(URL + "/" + campanha + "/briefing")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"formato\": \"STORIES\"}")));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).isEqualTo("CONCLUIDA");
		mvc.perform(get(URL + "/" + campanha).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.formato").value("STORIES"))
				.andExpect(jsonPath("$.briefing.formato").value("STORIES"))
				.andExpect(jsonPath("$.produtoId").value(produto))
				.andExpect(jsonPath("$.envio.id").value(not(envioAnterior)));

		mvc.perform(patch(URL + "/" + campanha + "/descartar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("DESCARTADA"));
		mvc.perform(post(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin)))
				.andExpect(status().isUnprocessableContent());
	}

	@Test
	void propostaDePromocaoEhCalculadaPeloErpEAplicadaNoProduto() throws Exception {
		String resposta = campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "produtoId": %d,
				 "comPromocao": true}
				""".formatted(loja, produto)).andReturn().getResponse().getContentAsString();
		long campanha = id(resposta);
		// O pedido levou a regra da proposta e o esquema com o campo promocao
		assertThat(modelo.pedidos().getLast().mensagem()).contains("15. promocao:");
		assertThat(((java.util.Map<?, ?>) modelo.pedidos().getLast().esquema().get("properties")).containsKey("promocao")).isTrue();
		// O modelo falso propõe 20%, começando em 2 dias e durando 7; o ERP calcula preço e datas (preço 99,90)
		LocalDate hoje = LocalDate.now();
		assertThat((Boolean) JsonPath.read(resposta, "$.briefing.promocao.recomendada")).isTrue();
		assertThat(((Number) JsonPath.read(resposta, "$.briefing.promocao.precoSugerido")).doubleValue())
				.isEqualTo(79.92);
		assertThat((String) JsonPath.read(resposta, "$.briefing.promocao.inicioSugerido"))
				.isEqualTo(hoje.plusDays(2).toString());
		assertThat((String) JsonPath.read(resposta, "$.briefing.promocao.fimSugerido"))
				.isEqualTo(hoje.plusDays(8).toString());
		assertThat((Object) JsonPath.read(resposta, "$.briefing.promocao.aplicada")).isNull();

		String promocao = """
				{"precoPromocional": %s, "inicio": "%s", "fim": "%s"}""";
		// Preço igual ou acima do normal, início no passado e fim antes do início são recusados
		for (String invalida : List.of(promocao.formatted("99.90", hoje, hoje.plusDays(5)),
				promocao.formatted("80.00", hoje.minusDays(1), hoje.plusDays(5)),
				promocao.formatted("80.00", hoje.plusDays(5), hoje.plusDays(4)))) {
			mvc.perform(post(URL + "/" + campanha + "/promocao").header("Authorization", bearer(admin))
					.contentType(MediaType.APPLICATION_JSON).content(invalida))
					.andExpect(status().isUnprocessableContent());
		}
		// Operador não aplica
		String login = unico("operador");
		criarUsuario(admin, login, "OPERADOR", loja);
		mvc.perform(post(URL + "/" + campanha + "/promocao").header("Authorization", bearer(token(login, "senha12345")))
				.contentType(MediaType.APPLICATION_JSON)
				.content(promocao.formatted("75.00", hoje.plusDays(3), hoje.plusDays(10))))
				.andExpect(status().isForbidden());

		// O Administrador muda o preço e as datas da proposta e aplica: vira a promoção do produto
		mvc.perform(post(URL + "/" + campanha + "/promocao").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content(promocao.formatted("75.00", hoje.plusDays(3), hoje.plusDays(10))))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.briefing.promocao.aplicada.precoPromocional").value(75.00))
				.andExpect(jsonPath("$.briefing.promocao.aplicada.inicio").value(hoje.plusDays(3).toString()))
				// a proposta da IA continua lá, para comparar com o que foi aplicado
				.andExpect(jsonPath("$.briefing.promocao.precoSugerido").value(79.92))
				.andExpect(jsonPath("$.produtoPrecoPromocional").value(75.00));
		mvc.perform(get("/api/produtos/" + produto).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.precoPromocional").value(75.00))
				.andExpect(jsonPath("$.promocaoInicio").value(hoje.plusDays(3).toString()))
				.andExpect(jsonPath("$.promocaoFim").value(hoje.plusDays(10).toString()))
				.andExpect(jsonPath("$.emPromocao").value(false));

		// RN12, promoção agendada: o texto só pode citá-la com a data de início
		String inicio = hoje.plusDays(3).format(DateTimeFormatter.ofPattern("dd/MM"));
		String edicao = """
				{"publico": "Mulheres", "objetivo": "Vender", "tomVoz": "Leve", "mensagemPrincipal": "%s",
				 "chamadaParaAcao": "Venha à loja", "promptImagem": "Vestido na vitrine"}""";
		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content(edicao.formatted("Vestido com desconto!")))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("só começa em")));
		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content(edicao.formatted("Vestido com desconto a partir de " + inicio + "!")))
				.andExpect(status().isOk());

		// No novo briefing, a IA recebe a promoção agendada do produto
		tarefaTerminada(admin, mvc.perform(post(URL + "/" + campanha + "/briefing")
				.header("Authorization", bearer(admin))));
		assertThat(modelo.pedidos().getLast().mensagem()).contains("\"promocaoAgendada\":{\"precoPromocional\":75.00")
				.doesNotContain("15. promocao:");
	}

	@Test
	void sugestoesDizemSeValeFazerPromocaoQuandoPedido() throws Exception {
		String tarefa = tarefaTerminada(admin, mvc.perform(post(URL + "/sugestoes")
				.header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"lojaId\": %d, \"comPromocao\": true}".formatted(loja))));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).isEqualTo("CONCLUIDA");
		assertThat((Boolean) JsonPath.read(tarefa, "$.sugestoes.sugestoes[0].promocaoRecomendada")).isTrue();
		assertThat((String) JsonPath.read(tarefa, "$.sugestoes.sugestoes[0].motivoPromocao")).contains("Parado");
		assertThat((Boolean) JsonPath.read(tarefa, "$.pedidoSugestoes.comPromocao")).isTrue();
		assertThat(modelo.pedidos().getLast().mensagem()).contains("9. promocaoRecomendada");

		// Sem pedir, as sugestões vêm como antes
		String semPromocao = tarefaTerminada(admin, mvc.perform(post(URL + "/sugestoes")
				.header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"lojaId\": %d}".formatted(loja))));
		assertThat((Object) JsonPath.read(semPromocao, "$.sugestoes.sugestoes[0].promocaoRecomendada")).isNull();
		assertThat(modelo.pedidos().getLast().mensagem()).doesNotContain("promocaoRecomendada");
	}

	@Test
	void gerarDeNovoLevaAsInstrucoesDoUsuarioParaAIa() throws Exception {
		long campanha = id(campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "produtoId": %d}
				""".formatted(loja, produto)).andReturn().getResponse().getContentAsString());
		int pedidosAntes = modelo.pedidos().size();

		String tarefa = tarefaTerminada(admin, mvc.perform(post(URL + "/" + campanha + "/briefing")
				.header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"instrucoes\": \"Fale com mães e use um tom mais sério\"}")));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).isEqualTo("CONCLUIDA");
		assertThat((String) JsonPath.read(tarefa, "$.descricao")).contains("com as suas instruções");
		// As instruções vão no fim da mensagem, depois das regras (que continuam valendo)
		String mensagem = modelo.pedidos().get(pedidosAntes).mensagem();
		assertThat(mensagem).contains("PEDIDO DO USUÁRIO").endsWith("Fale com mães e use um tom mais sério");
		assertThat(mensagem.indexOf("Regras:")).isLessThan(mensagem.indexOf("PEDIDO DO USUÁRIO"));

		// Sem instruções, a mensagem fica como antes
		tarefaTerminada(admin, mvc.perform(post(URL + "/" + campanha + "/briefing")
				.header("Authorization", bearer(admin))));
		assertThat(modelo.pedidos().getLast().mensagem()).doesNotContain("PEDIDO DO USUÁRIO");

		// Instruções longas demais são recusadas na hora
		mvc.perform(post(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"instrucoes\": \"%s\"}".formatted("a".repeat(501))))
				.andExpect(status().isBadRequest());
	}

	/**
	 * Sem motivo para avisar (vendas suficientes, sem data comemorativa), o aviso fica vazio mesmo que o modelo
	 * escreva algo nele: o modelo falso imita o caso real em que veio o texto "string vazia".
	 */
	@Test
	void semMotivoParaAvisarOAvisoFicaVazio() throws Exception {
		Integer minimo = jdbc.queryForObject("select minimo_vendas_analise from configuracao where id = 1", Integer.class);
		// Uma venda na loja e mínimo de 1: a análise passa a ser confiável
		criar(admin, "/api/vendas", """
				{"lojaId": %d, "canal": "BALCAO", "formaPagamento": "PIX", "dataHora": "%s",
				 "itens": [{"produtoId": %d, "quantidade": 1, "precoUnitario": 50.00}]}
				""".formatted(loja, LocalDateTime.now().minusDays(3).withNano(0), produto));
		jdbc.update("update configuracao set minimo_vendas_analise = 1 where id = 1");
		try {
			campanhaGerada(admin, """
					{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "produtoId": %d}
					""".formatted(loja, produto))
					.andExpect(jsonPath("$.baixaConfianca").value(false))
					.andExpect(jsonPath("$.briefing.avisoDados").value(""))
					.andExpect(jsonPath("$.briefing.tituloImagem").value("Novidade que faz diferença"));
		} finally {
			jdbc.update("update configuracao set minimo_vendas_analise = ? where id = 1", minimo);
		}
	}

	@Test
	void administradorEditaOsTextosDoBriefingDoRascunho() throws Exception {
		String resposta = campanhaGerada(admin, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED", "produtoId": %d}
				""".formatted(loja, produto))
				.andReturn().getResponse().getContentAsString();
		long campanha = id(resposta);
		assertThat((Boolean) JsonPath.read(resposta, "$.briefingEditado")).isFalse();
		String justificativa = JsonPath.read(resposta, "$.briefing.justificativa");
		String edicao = """
				{"publico": "Mães de 25 a 40 anos", "objetivo": "Vender mais vestidos", "tomVoz": "Acolhedor",
				 "mensagemPrincipal": "%s", "chamadaParaAcao": "Venha à loja da Rua X, 100",
				 "promptImagem": "Vestido em manequim, luz natural"}""";

		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content(edicao.formatted("O vestido que ela merece")))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.briefing.mensagemPrincipal").value("O vestido que ela merece"))
				.andExpect(jsonPath("$.briefing.publico").value("Mães de 25 a 40 anos"))
				// produto, rede, formato e a explicação da IA não mudam
				.andExpect(jsonPath("$.briefing.produtoId").value(produto))
				.andExpect(jsonPath("$.briefing.redeSocial").value("INSTAGRAM"))
				.andExpect(jsonPath("$.briefing.justificativa").value(justificativa))
				.andExpect(jsonPath("$.briefingEditado").value(true));

		// RN12: o produto não está em promoção, então a pessoa também não pode citar desconto
		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content(edicao.formatted("Ganhe 10% de desconto")))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("promoção")));
		// RN21: termo proibido da marca
		String termo = unico("proibido");
		// O termo pertence à empresa: o registro dela precisa existir antes
		mvc.perform(put("/api/empresa").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Loja Exemplo\", \"redesSociais\": []}"))
				.andExpect(status().isOk());
		mvc.perform(post("/api/empresa/termos-proibidos").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"termo\": \"%s\"}".formatted(termo)))
				.andExpect(status().isCreated());
		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content(edicao.formatted("Tudo " + termo.toUpperCase())))
				.andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString(termo)));
		// Campo vazio
		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content(edicao.formatted(" ")))
				.andExpect(status().isBadRequest());
		// O que vale continua sendo a última edição aceita
		mvc.perform(get(URL + "/" + campanha).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.briefing.mensagemPrincipal").value("O vestido que ela merece"));

		// Operador não edita; campanha descartada não é editada
		String login = unico("operador");
		criarUsuario(admin, login, "OPERADOR", loja);
		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(token(login, "senha12345")))
				.contentType(MediaType.APPLICATION_JSON).content(edicao.formatted("Oi")))
				.andExpect(status().isForbidden());
		mvc.perform(patch(URL + "/" + campanha + "/descartar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk());
		mvc.perform(patch(URL + "/" + campanha + "/briefing").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content(edicao.formatted("Oi")))
				.andExpect(status().isUnprocessableContent());
	}

	@Test
	void operadorNaoGeraCampanha() throws Exception {
		String login = unico("operador");
		criarUsuario(admin, login, "OPERADOR", loja);
		String operador = token(login, "senha12345");
		pedirCampanha(operador, """
				{"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED"}
				""".formatted(loja))
				.andExpect(status().isForbidden());
		mvc.perform(post(URL + "/sugestoes").header("Authorization", bearer(operador))
				.contentType(MediaType.APPLICATION_JSON).content("{\"lojaId\": %d}".formatted(loja)))
				.andExpect(status().isForbidden());
		mvc.perform(get("/api/slm/situacao").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(get(URL + "/tarefas-ia").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		assertThat(modelo.pedidos()).isEmpty();
	}

	@Test
	void rotinaDasDatasCriaUmaCampanhaPorLojaSemDuplicar() throws Exception {
		String nome = unico("Semana do Vestido");
		criar(admin, "/api/datas-comemorativas", """
				{"nome": "%s", "tipoRegra": "FIXA", "dia": 20, "mes": 6, "antecedenciaDias": 10}
				""".formatted(nome));
		String data = LocalDate.now().getYear() + "-06-15";
		String filtro = "$[?(@.lojaId == %d && @.dataComemorativa == '%s')]".formatted(loja, nome);

		String resultado = mvc.perform(post(URL + "/datas-comemorativas/executar").param("data", data)
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath(filtro + ".situacao").value(contains("CRIADA")))
				.andReturn().getResponse().getContentAsString();
		List<Number> ids = JsonPath.read(resultado, filtro + ".campanhaId");

		mvc.perform(get(URL + "/" + ids.get(0).longValue()).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.origem").value("DATA_COMEMORATIVA"))
				.andExpect(jsonPath("$.dataComemorativaNome").value(nome))
				.andExpect(jsonPath("$.canalAlvo").value("BALCAO"))
				.andExpect(jsonPath("$.redeSocial").value("INSTAGRAM"))
				.andExpect(jsonPath("$.formato").value("FEED"))
				// sem vendas no ano anterior (RN23): o aviso aparece
				.andExpect(jsonPath("$.briefing.avisoDados").value(containsString("ano anterior")));

		// Rodar de novo não duplica a campanha da mesma ocorrência
		mvc.perform(post(URL + "/datas-comemorativas/executar").param("data", data)
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath(filtro + ".situacao").value(contains("JA_EXISTIA")));
	}

	private ResultActions pedirCampanha(String token, String json) throws Exception {
		return mvc.perform(post(URL).header("Authorization", bearer(token))
				.contentType(MediaType.APPLICATION_JSON).content(json));
	}

	/** Pede a campanha, espera a tarefa em segundo plano terminar com sucesso e devolve o detalhe da campanha. */
	private ResultActions campanhaGerada(String token, String json) throws Exception {
		String tarefa = tarefaTerminada(token, pedirCampanha(token, json));
		assertThat((String) JsonPath.read(tarefa, "$.situacao")).as("tarefa: %s", tarefa).isEqualTo("CONCLUIDA");
		return mvc.perform(get(URL + "/" + id(tarefa, "$.campanhaId")).header("Authorization", bearer(token)))
				.andExpect(status().isOk());
	}

	/**
	 * O pedido à IA responde na hora (202) com a tarefa; consulta a tarefa até ela sair da fila e terminar
	 * (o modelo falso responde na hora, então leva milissegundos). Devolve o JSON da tarefa terminada.
	 */
	private String tarefaTerminada(String token, ResultActions pedido) throws Exception {
		String criada = pedido.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.situacao").value("NA_FILA"))
				.andReturn().getResponse().getContentAsString();
		long tarefa = id(criada, "$.id");
		for (int i = 0; i < 150; i++) {
			String json = mvc.perform(get(URL + "/tarefas-ia/" + tarefa).header("Authorization", bearer(token)))
					.andExpect(status().isOk())
					.andReturn().getResponse().getContentAsString();
			String situacao = JsonPath.read(json, "$.situacao");
			if (!situacao.equals("NA_FILA") && !situacao.equals("EM_ANDAMENTO")) {
				return json;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("O pedido à IA não terminou a tempo: tarefa " + tarefa);
	}

	private static long id(String json, String caminho) {
		return ((Number) JsonPath.read(json, caminho)).longValue();
	}

}

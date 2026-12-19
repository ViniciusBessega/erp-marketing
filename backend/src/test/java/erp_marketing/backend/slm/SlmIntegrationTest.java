package erp_marketing.backend.slm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.slm.config.PropriedadesSlm;
import erp_marketing.backend.TesteIntegracaoBase;

/** Situação da SLM, carga inicial (RF46) e comparação de modelos, com o modelo falso no lugar do Ollama. */
class SlmIntegrationTest extends TesteIntegracaoBase {

	private static final String COMPARACOES = "/api/slm/comparacoes";

	@Autowired
	ModeloLinguagemFalso modelo;

	@Autowired
	PropriedadesSlm propriedades;

	@Autowired
	JdbcTemplate jdbc;

	String admin;
	long loja;
	long produto;

	@BeforeEach
	void preparar() throws Exception {
		modelo.reiniciar();
		admin = tokenAdmin();
		loja = criarLojaFisica(admin);
		long categoria = criarCategoria(admin, unico("Acessórios"), null);
		produto = criarProduto(admin, categoria, unico("Bolsa"));
		darEntrada(admin, produto, loja, 3);
	}

	@Test
	void situacaoMostraOModeloConfiguradoEOsInstalados() throws Exception {
		mvc.perform(get("/api/slm/situacao").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ollamaAcessivel").value(true))
				.andExpect(jsonPath("$.modeloInstalado").value(true))
				.andExpect(jsonPath("$.modelosInstalados.length()").value(3))
				.andExpect(jsonPath("$.numCtx").value(8192));
	}

	@Test
	void cargaInicialRodaEmSegundoPlanoEGuardaODiagnostico() throws Exception {
		mvc.perform(post("/api/slm/carga-inicial").header("Authorization", bearer(admin)))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.situacao").value("EM_ANDAMENTO"));

		esperar("/api/slm/carga-inicial", "$.progresso.situacao", "EM_ANDAMENTO");
		mvc.perform(get("/api/slm/carga-inicial").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.progresso.situacao").value("CONCLUIDA"))
				.andExpect(jsonPath("$.progresso.percentual").value(100))
				.andExpect(jsonPath("$.ultimaCarga.tipo").value("CARGA_INICIAL"))
				.andExpect(jsonPath("$.ultimaCarga.finalidade").value("CARGA_INICIAL"))
				.andExpect(jsonPath("$.diagnostico.resumo").value("Empresa de teste."))
				// Carga feita agora: ainda não precisa refazer
				.andExpect(jsonPath("$.diasParaAtualizar").value(propriedades.diasAtualizarCarga()))
				.andExpect(jsonPath("$.atualizacaoRecomendada").value(false));
		// A carga inicial usa o tempo limite longo (inclui carregar o modelo)
		assertThat(modelo.pedidos()).last().satisfies(p -> assertThat(p.timeout()).isEqualTo(propriedades.timeoutLongo()));
	}

	@Test
	void comparacaoRodaCadaModeloComAsMesmasSeedsEGuardaTudo() throws Exception {
		modelo.enfileirar("não é JSON"); // a 1ª execução do 1º modelo vem quebrada
		String resposta = mvc.perform(post(COMPARACOES).header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"modelos": ["qwen3:4b", "modelo-inexistente:1b"], "repeticoes": 2, "temperatura": 0.4,
						 "pedido": {"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED"}}
						""".formatted(loja)))
				.andExpect(status().isAccepted())
				.andExpect(jsonPath("$.comparacao.status").value("EM_ANDAMENTO"))
				.andExpect(jsonPath("$.comparacao.totalExecucoes").value(4))
				.andExpect(jsonPath("$.comparacao.pedido.lojaId").value(loja))
				.andExpect(jsonPath("$.conteudo.mensagem").value(containsString("DADOS (JSON):")))
				.andReturn().getResponse().getContentAsString();
		long id = id(resposta, "$.comparacao.id");

		esperar(COMPARACOES + "/" + id, "$.comparacao.status", "EM_ANDAMENTO");
		String detalhe = mvc.perform(get(COMPARACOES + "/" + id).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.comparacao.status").value("CONCLUIDA"))
				.andExpect(jsonPath("$.comparacao.temperatura").value(0.4))
				.andExpect(jsonPath("$.resultados.length()").value(4))
				.andExpect(jsonPath("$.resultados[?(@.modelo == 'qwen3:4b')].seed").value(contains(1001, 1002)))
				.andExpect(jsonPath("$.resultados[?(@.modelo == 'qwen3:4b')].jsonValido").value(contains(false, true)))
				.andExpect(jsonPath("$.resultados[?(@.modelo == 'modelo-inexistente:1b')].jsonValido")
						.value(contains(false, false)))
				.andExpect(jsonPath("$.resultados[3].erro").value(containsString("não está instalado")))
				.andExpect(jsonPath("$.resumo[0].modelo").value("qwen3:4b"))
				.andExpect(jsonPath("$.resumo[0].jsonValidos").value(1))
				.andExpect(jsonPath("$.resumo[0].percentualValidos").value(50.0))
				.andExpect(jsonPath("$.resumo[0].tokensEntradaMedio").value(1000))
				.andReturn().getResponse().getContentAsString();

		// Mesma temperatura e seed por repetição em todos os modelos
		assertThat(modelo.pedidos()).hasSize(4).allSatisfy(p -> assertThat(p.temperatura()).isEqualByComparingTo("0.40"));
		assertThat(modelo.pedidos()).extracting(p -> p.seed()).containsExactly(1001, 1002, 1001, 1002);
		assertThat(modelo.pedidos()).extracting(p -> p.mensagem()).containsOnly(modelo.pedidos().get(0).mensagem());

		// Avaliação humana: notas opcionais de 1 a 5 e média por modelo
		long resultado = id(detalhe, "$.resultados[1].id");
		mvc.perform(put(COMPARACOES + "/" + id + "/resultados/" + resultado + "/avaliacao")
				.header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"notaAderenciaDados": 4, "notaCoerenciaCanal": 5, "observacao": "Bom uso dos dados"}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.notaAderenciaDados").value(4))
				.andExpect(jsonPath("$.notaQualidadeTexto").doesNotExist());
		mvc.perform(put(COMPARACOES + "/" + id + "/resultados/" + resultado + "/avaliacao")
				.header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"notaQualidadeTexto\": 6}"))
				.andExpect(status().isBadRequest());
		mvc.perform(get(COMPARACOES + "/" + id).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.resumo[0].mediaAderenciaDados").value(4.0))
				.andExpect(jsonPath("$.resumo[0].mediaGeral").value(4.5))
				.andExpect(jsonPath("$.resumo[0].avaliadas").value(1));

		String csv = mvc.perform(get(COMPARACOES + "/" + id + "/csv").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
		assertThat(csv).contains("modelo;repeticao;seed").contains("qwen3:4b;2;1002;0,40")
				.contains("Bom uso dos dados");
	}

	@Test
	void comparacaoValidaOPedidoAntesDeComecar() throws Exception {
		mvc.perform(post(COMPARACOES).header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"modelos": ["qwen3:4b"], "repeticoes": 1, "temperatura": 0.7,
						 "pedido": {"lojaId": %d, "canalAlvo": "ONLINE", "redeSocial": "INSTAGRAM", "formato": "FEED"}}
						""".formatted(loja)))
				.andExpect(status().isUnprocessableContent());
		mvc.perform(post(COMPARACOES).header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"modelos": [], "repeticoes": 11, "temperatura": 3,
						 "pedido": {"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED"}}
						""".formatted(loja)))
				.andExpect(status().isBadRequest());
		assertThat(modelo.pedidos()).isEmpty();
	}

	@Test
	void comparacaoDeixaForaDosExemplosAsCampanhasDoProdutoComparado() throws Exception {
		long outraCategoria = criarCategoria(admin, unico("Calçados"), null);
		long outroProduto = criarProduto(admin, outraCategoria, unico("Tênis"));
		long usuario = jdbc.queryForObject("select id from usuario where login = 'admin'", Long.class);
		String ctaMesmoProduto = unico("CTA-MESMO-PRODUTO");
		String ctaOutroProduto = unico("CTA-OUTRO-PRODUTO");
		// Aprovadas "no futuro" para ficarem entre as 3 mais recentes, que são as que vão como exemplo (RF51)
		long mesmoProduto = campanhaAprovada(produto, usuario, ctaMesmoProduto, 2);
		long deOutroProduto = campanhaAprovada(outroProduto, usuario, ctaOutroProduto, 1);
		try {
			String resposta = mvc.perform(post(COMPARACOES).header("Authorization", bearer(admin))
					.contentType(MediaType.APPLICATION_JSON)
					.content("""
							{"modelos": ["qwen3:4b"], "repeticoes": 1, "temperatura": 0.7,
							 "pedido": {"lojaId": %d, "canalAlvo": "BALCAO", "redeSocial": "INSTAGRAM", "formato": "FEED",
							            "produtoId": %d}}
							""".formatted(loja, produto)))
					.andExpect(status().isAccepted())
					.andReturn().getResponse().getContentAsString();

			// A campanha já aprovada do produto comparado não vai como exemplo; a de outro produto continua indo
			String mensagem = JsonPath.read(resposta, "$.conteudo.mensagem");
			assertThat(mensagem).contains(ctaOutroProduto).doesNotContain(ctaMesmoProduto);
			esperar(COMPARACOES + "/" + id(resposta, "$.comparacao.id"), "$.comparacao.status", "EM_ANDAMENTO");
		} finally {
			jdbc.update("delete from campanha where id in (?, ?)", mesmoProduto, deOutroProduto);
		}
	}

	/** Campanha aprovada direto no banco, só com a chamada para ação no briefing (o que aparece no exemplo). */
	private long campanhaAprovada(long produtoId, long usuarioId, String chamadaParaAcao, int diasNoFuturo) {
		return jdbc.queryForObject("""
				insert into campanha (loja_id, produto_id, criada_por, aprovada_por, origem, canal_alvo, rede_social,
				                      formato, status, briefing, aprovada_em)
				values (?, ?, ?, ?, 'MANUAL', 'BALCAO', 'INSTAGRAM', 'FEED', 'APROVADA', cast(? as jsonb), ?)
				returning id
				""", Long.class, loja, produtoId, usuarioId, usuarioId,
				"{\"chamadaParaAcao\": \"" + chamadaParaAcao + "\"}",
				Timestamp.valueOf(LocalDateTime.now().plusDays(diasNoFuturo)));
	}

	/** Consulta a URL até o campo sair do valor informado (tarefas em segundo plano), por até 15 segundos. */
	private void esperar(String url, String campo, String valorEmAndamento) throws Exception {
		for (int i = 0; i < 150; i++) {
			String json = mvc.perform(get(url).header("Authorization", bearer(admin)))
					.andReturn().getResponse().getContentAsString();
			if (!valorEmAndamento.equals(JsonPath.read(json, campo))) {
				return;
			}
			Thread.sleep(100);
		}
		throw new AssertionError("A tarefa em segundo plano não terminou a tempo: " + url);
	}

	private static long id(String json, String caminho) {
		return ((Number) JsonPath.read(json, caminho)).longValue();
	}

}

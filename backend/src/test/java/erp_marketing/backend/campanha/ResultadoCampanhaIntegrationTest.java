package erp_marketing.backend.campanha;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;

/**
 * Etapa 9: publicação (RF59), medição do resultado (RF60, RN27) e comparativo (RF61). As campanhas aprovadas,
 * as vendas e as movimentações com data no passado são gravadas direto no banco, porque a API registra tudo
 * com a hora atual.
 */
class ResultadoCampanhaIntegrationTest extends TesteIntegracaoBase {

	private static final String URL = "/api/campanhas";

	@Autowired
	JdbcTemplate jdbc;

	String admin;
	long adminId;
	long loja;
	long plataforma;
	long produto;
	/** N da configuração (janela_resultado_dias). */
	int dias;

	@BeforeEach
	void preparar() throws Exception {
		admin = tokenAdmin();
		adminId = jdbc.queryForObject("select id from usuario where login = 'admin'", Long.class);
		dias = jdbc.queryForObject("select janela_resultado_dias from configuracao where id = 1", Integer.class);
		// Loja mista: vende no balcão e online, para conferir a divisão por canal
		loja = jdbc.queryForObject("""
				insert into loja (nome, tipo, cep, logradouro, numero, cidade, uf, horario_funcionamento)
				values (?, 'MISTA', '90010000', 'Rua A', '1', 'Porto Alegre', 'RS', '9h às 18h') returning id
				""", Long.class, unico("Loja"));
		plataforma = jdbc.queryForObject("""
				insert into plataforma_online (loja_id, nome, link) values (?, 'Loja virtual', 'https://exemplo.com')
				returning id""", Long.class, loja);
		long raiz = criarCategoria(admin, unico("Roupas"), null);
		long folha = criarCategoria(admin, unico("Vestidos"), raiz);
		produto = criarProduto(admin, folha, unico("Vestido"));
		// Saldo folgado e sem movimentações: sem aviso de falta de estoque, a não ser no teste dele
		estoque(produto, loja, 50);
	}

	// ------------------------------------------------------------------ RF59, RF60

	@Test
	void publicacaoRetroativaMedeNaHoraPelaHoraExataEPorCanal() throws Exception {
		LocalDateTime p = publicacaoJaMedivel();
		long campanha = campanhaAprovada(produto, loja, p.minusDays(1));

		// Antes: [p − N dias, p)
		venda(loja, "BALCAO", p.minusHours(1), "CONCLUIDA", produto, 2, "10.00", "1.00"); // 19,00
		venda(loja, "ONLINE", p.minusDays(dias), "CONCLUIDA", produto, 1, "10.00", "0"); // começo, entra
		venda(loja, "BALCAO", p.minusDays(dias).minusMinutes(1), "CONCLUIDA", produto, 9, "10.00", "0"); // fora
		// Depois: [p, p + N dias)
		venda(loja, "ONLINE", p, "CONCLUIDA", produto, 3, "10.00", "0"); // a própria hora da publicação: depois
		venda(loja, "BALCAO", p.plusDays(dias).minusMinutes(1), "CONCLUIDA", produto, 1, "10.00", "0");
		venda(loja, "BALCAO", p.plusDays(dias), "CONCLUIDA", produto, 9, "10.00", "0"); // fim, não entra
		// Fora da conta: cancelada (RN07), outro produto, outra loja
		venda(loja, "BALCAO", p.plusHours(1), "CANCELADA", produto, 5, "10.00", "0");
		long outroProduto = criarProduto(admin, categoriaDe(produto), unico("Saia"));
		venda(loja, "BALCAO", p.plusHours(1), "CONCLUIDA", outroProduto, 5, "10.00", "0");
		long outraLoja = criarLojaFisica(admin);
		venda(outraLoja, "BALCAO", p.plusHours(1), "CONCLUIDA", produto, 5, "10.00", "0");

		publicar(campanha, p)
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PUBLICADA"))
				.andExpect(jsonPath("$.publicadaEm").value(p.toString() + ":00"))
				.andExpect(jsonPath("$.resultado.janelaDias").value(dias))
				.andExpect(jsonPath("$.resultado.qtdAntes").value(3))
				.andExpect(jsonPath("$.resultado.qtdDepois").value(4))
				.andExpect(jsonPath("$.resultado.receitaAntes").value(29.00))
				.andExpect(jsonPath("$.resultado.receitaDepois").value(40.00))
				.andExpect(jsonPath("$.resultado.variacaoQuantidade").value(33.3))
				.andExpect(jsonPath("$.resultado.variacaoReceita").value(37.9))
				.andExpect(jsonPath("$.resultado.porCanal.length()").value(2))
				.andExpect(jsonPath("$.resultado.porCanal[0].canal").value("BALCAO"))
				.andExpect(jsonPath("$.resultado.porCanal[0].qtdAntes").value(2))
				.andExpect(jsonPath("$.resultado.porCanal[0].qtdDepois").value(1))
				.andExpect(jsonPath("$.resultado.porCanal[1].canal").value("ONLINE"))
				.andExpect(jsonPath("$.resultado.porCanal[1].qtdAntes").value(1))
				.andExpect(jsonPath("$.resultado.porCanal[1].qtdDepois").value(3))
				.andExpect(jsonPath("$.resultado.porCanal[1].receitaDepois").value(30.00))
				.andExpect(jsonPath("$.resultado.avisos.length()").value(0))
				.andExpect(jsonPath("$.resultado.desatualizado").value(false));

		// Já publicada: não publica de novo
		publicar(campanha, p).andExpect(status().isUnprocessableContent());
	}

	@Test
	void publicarSoAprovadaSemDataNoFuturoNemAntesDaAprovacao() throws Exception {
		LocalDateTime aprovacao = LocalDateTime.now().minusDays(2).truncatedTo(ChronoUnit.MINUTES);
		long campanha = campanhaAprovada(produto, loja, aprovacao);

		publicar(campanha, LocalDateTime.now().plusDays(1)).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("futuro")));
		publicar(campanha, aprovacao.minusMinutes(1)).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("antes da aprovação")));

		long rascunho = campanhaAprovada(produto, loja, aprovacao);
		jdbc.update("update campanha set status = 'RASCUNHO', aprovada_em = null, aprovada_por = null where id = ?",
				rascunho);
		publicar(rascunho, null).andExpect(status().isUnprocessableContent());

		// Sem data = agora: a janela ainda não acabou, o resultado fica para depois
		String detalhe = mvc.perform(patch(URL + "/" + campanha + "/publicar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.status").value("PUBLICADA"))
				.andExpect(jsonPath("$.resultado").isEmpty())
				.andReturn().getResponse().getContentAsString();
		LocalDateTime publicadaEm = LocalDateTime.parse(JsonPath.read(detalhe, "$.publicadaEm"));
		LocalDateTime fimJanela = LocalDateTime.parse(JsonPath.read(detalhe, "$.fimJanela"));
		assertThat(fimJanela).isEqualTo(publicadaEm.plusDays(dias));

		medir(campanha).andExpect(status().isUnprocessableContent())
				.andExpect(jsonPath("$.detail").value(containsString("depois de " + dias + " dias")));
	}

	@Test
	void medirDeNovoUsaAMesmaJanelaMesmoComAConfiguracaoMudada() throws Exception {
		LocalDateTime p = publicacaoJaMedivel();
		long campanha = campanhaAprovada(produto, loja, p.minusDays(1));
		venda(loja, "BALCAO", p.plusHours(1), "CONCLUIDA", produto, 1, "10.00", "0");
		publicar(campanha, p).andExpect(jsonPath("$.resultado.qtdDepois").value(1));

		jdbc.update("update configuracao set janela_resultado_dias = ? where id = 1", dias + 3);
		try {
			// Venda importada depois da medição: a tela avisa que o resultado está desatualizado
			venda(loja, "BALCAO", p.plusHours(2), "CONCLUIDA", produto, 2, "10.00", "0");
			detalhe(campanha)
					.andExpect(jsonPath("$.resultado.qtdDepois").value(1))
					.andExpect(jsonPath("$.resultado.desatualizado").value(true))
					.andExpect(jsonPath("$.fimJanela").value(p.plusDays(dias).toString() + ":00"));

			medir(campanha)
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.resultado.janelaDias").value(dias))
					.andExpect(jsonPath("$.resultado.qtdDepois").value(3))
					.andExpect(jsonPath("$.resultado.desatualizado").value(false));
		} finally {
			jdbc.update("update configuracao set janela_resultado_dias = ? where id = 1", dias);
		}
	}

	@Test
	void rotinaMedeAsJanelasEncerradasUmaVezSo() throws Exception {
		LocalDateTime p = publicacaoJaMedivel();
		long encerrada = campanhaAprovada(produto, loja, p.minusDays(1));
		long aberta = campanhaAprovada(produto, loja, p.minusDays(1));
		// Publicadas direto no banco, como se a rotina ainda não tivesse passado
		jdbc.update("update campanha set status = 'PUBLICADA', publicada_em = ? where id = ?", p, encerrada);
		jdbc.update("update campanha set status = 'PUBLICADA', publicada_em = ? where id = ?",
				LocalDateTime.now().minusHours(1), aberta);

		mvc.perform(post(URL + "/resultados/calcular").header("Authorization", bearer(admin)))
				.andExpect(status().isOk());
		String calculadoEm = JsonPath.read(detalhe(encerrada).andExpect(jsonPath("$.resultado.qtdAntes").value(0))
				.andReturn().getResponse().getContentAsString(), "$.resultado.calculadoEm");
		detalhe(aberta).andExpect(jsonPath("$.resultado").isEmpty());

		mvc.perform(post(URL + "/resultados/calcular").header("Authorization", bearer(admin)))
				.andExpect(status().isOk());
		detalhe(encerrada).andExpect(jsonPath("$.resultado.calculadoEm").value(calculadoEm));
	}

	// ------------------------------------------------------------------ avisos (RN27)

	@Test
	void avisaCampanhaDoMesmoProdutoPublicadaNaJanela() throws Exception {
		LocalDateTime p = publicacaoJaMedivel();
		long primeira = campanhaAprovada(produto, loja, p.minusDays(1));
		long segunda = campanhaAprovada(produto, loja, p.minusDays(1));
		publicar(primeira, p).andExpect(status().isOk());
		publicar(segunda, p.plusHours(5)).andExpect(status().isOk());

		detalhe(primeira).andExpect(jsonPath("$.resultado.avisos").value(hasItem(containsString(
				"A campanha nº " + segunda + ", do mesmo produto nesta loja"))));
		detalhe(segunda).andExpect(jsonPath("$.resultado.avisos").value(hasItem(containsString(
				"A campanha nº " + primeira + ", do mesmo produto nesta loja"))));
		assertThat(avisosNoComparativo(primeira)).anyMatch(a -> a.contains("A campanha nº " + segunda));
	}

	@Test
	void avisaPromocaoEmSoUmDosPeriodos() throws Exception {
		LocalDateTime p = publicacaoJaMedivel();
		long campanha = campanhaAprovada(produto, loja, p.minusDays(1));
		// Promoção que começa no dia seguinte à publicação: só no período depois (o próprio dia da publicação
		// é dos dois períodos, porque a janela é pela hora)
		jdbc.update("update produto set preco_promocional = 79.90, promocao_inicio = ?, promocao_fim = ? where id = ?",
				p.toLocalDate().plusDays(1), p.plusDays(dias).toLocalDate(), produto);
		publicar(campanha, p)
				.andExpect(jsonPath("$.resultado.avisos.length()").value(1))
				.andExpect(jsonPath("$.resultado.avisos[0]").value(containsString("só no período depois")));
		assertThat(avisosNoComparativo(campanha)).anyMatch(a -> a.contains("promoção"));

		// Calculado na hora: com a promoção valendo nos dois períodos, o aviso some
		jdbc.update("update produto set promocao_inicio = ? where id = ?", p.minusDays(dias).toLocalDate(), produto);
		detalhe(campanha).andExpect(jsonPath("$.resultado.avisos.length()").value(0));
	}

	@Test
	void avisaSaldoZeradoNaJanelaPeloHistoricoDeMovimentacoes() throws Exception {
		LocalDateTime p = publicacaoJaMedivel();
		long campanha = campanhaAprovada(produto, loja, p.minusDays(1));
		// Saldo hoje: 50. Uma hora depois da publicação o ajuste zerou o saldo; uma hora depois, voltou
		movimentacao(produto, loja, "AJUSTE", -50, p.plusHours(1));
		movimentacao(produto, loja, "ENTRADA", 50, p.plusHours(2));

		publicar(campanha, p)
				.andExpect(jsonPath("$.resultado.avisos.length()").value(1))
				.andExpect(jsonPath("$.resultado.avisos[0]").value(containsString("sem saldo nesta loja no período depois")));
		assertThat(avisosNoComparativo(campanha)).anyMatch(a -> a.contains("sem saldo"));
	}

	// ------------------------------------------------------------------ RF61

	@Test
	void comparativoAgrupaFiltraEContaAsQueAguardam() throws Exception {
		LocalDateTime p = publicacaoJaMedivel();
		long medida = campanhaAprovada(produto, loja, p.minusDays(1));
		venda(loja, "ONLINE", p.minusHours(1), "CONCLUIDA", produto, 2, "10.00", "0");
		venda(loja, "ONLINE", p.plusHours(1), "CONCLUIDA", produto, 4, "10.00", "0");
		publicar(medida, p).andExpect(status().isOk());
		long aguardando = campanhaAprovada(produto, loja, LocalDateTime.now().minusDays(1));
		publicar(aguardando, null).andExpect(status().isOk());

		mvc.perform(get(URL + "/resultados").param("lojaId", String.valueOf(loja)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.campanhas.length()").value(1))
				.andExpect(jsonPath("$.campanhas[0].campanhaId").value(medida))
				.andExpect(jsonPath("$.campanhas[0].canalAlvo").value("ONLINE"))
				.andExpect(jsonPath("$.campanhas[0].resultado.porCanal[1].qtdDepois").value(4))
				.andExpect(jsonPath("$.aguardando").value(1))
				.andExpect(jsonPath("$.porRede[0].nome").value("INSTAGRAM"))
				.andExpect(jsonPath("$.porRede[0].campanhas").value(1))
				.andExpect(jsonPath("$.porRede[0].variacaoQuantidade").value(100.0))
				.andExpect(jsonPath("$.porFormato[0].nome").value("FEED"))
				.andExpect(jsonPath("$.porCanal[0].nome").value("ONLINE"))
				.andExpect(jsonPath("$.porProduto.length()").value(1))
				.andExpect(jsonPath("$.porCategoria.length()").value(1));

		// Filtro pela data de publicação
		mvc.perform(get(URL + "/resultados").param("lojaId", String.valueOf(loja))
				.param("dataInicio", p.toLocalDate().plusDays(1).toString()).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.campanhas.length()").value(0));
	}

	@Test
	void operadorNaoPublicaNemVeResultados() throws Exception {
		long campanha = campanhaAprovada(produto, loja, LocalDateTime.now().minusDays(1));
		String login = unico("operador");
		criarUsuario(admin, login, "OPERADOR", loja);
		String operador = token(login, "senha12345");

		mvc.perform(patch(URL + "/" + campanha + "/publicar").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(post(URL + "/" + campanha + "/resultado").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(get(URL + "/resultados").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
	}

	// ------------------------------------------------------------------ auxiliares

	/** Publicação com a janela inteira (N dias depois) já encerrada, no minuto cheio, como a tela manda. */
	private LocalDateTime publicacaoJaMedivel() {
		return LocalDateTime.now().minusDays(dias + 2L).truncatedTo(ChronoUnit.MINUTES);
	}

	/** Campanha APROVADA gravada direto no banco, com o canal-alvo ONLINE (a loja é mista). */
	private long campanhaAprovada(long produtoId, long lojaId, LocalDateTime aprovadaEm) {
		return jdbc.queryForObject("""
				insert into campanha (loja_id, produto_id, criada_por, aprovada_por, origem, canal_alvo, rede_social,
				                      formato, status, legenda_final, criada_em, aprovada_em)
				values (?, ?, ?, ?, 'MANUAL', 'ONLINE', 'INSTAGRAM', 'FEED', 'APROVADA', 'Legenda aprovada', ?, ?)
				returning id""", Long.class, lojaId, produtoId, adminId, adminId, aprovadaEm.minusHours(1),
				aprovadaEm);
	}

	private void venda(long lojaId, String canal, LocalDateTime dataHora, String status, long produtoId,
			int quantidade, String preco, String desconto) {
		BigDecimal total = new BigDecimal(preco).multiply(BigDecimal.valueOf(quantidade))
				.subtract(new BigDecimal(desconto));
		boolean cancelada = status.equals("CANCELADA");
		long vendaId = jdbc.queryForObject("""
				insert into venda (loja_id, usuario_id, canal, plataforma_online_id, forma_pagamento, data_hora, total,
				                   status, cancelada_em, cancelada_por)
				values (?, ?, ?, ?, 'PIX', ?, ?, ?, ?, ?) returning id""", Long.class, lojaId, adminId, canal,
				canal.equals("ONLINE") ? plataforma : null, dataHora, total, status,
				cancelada ? dataHora.plusMinutes(5) : null, cancelada ? adminId : null);
		jdbc.update("insert into item_venda (venda_id, produto_id, quantidade, preco_unitario, desconto) values (?, ?, ?, ?, ?)",
				vendaId, produtoId, quantidade, new BigDecimal(preco), new BigDecimal(desconto));
	}

	private void estoque(long produtoId, long lojaId, int quantidade) {
		jdbc.update("insert into estoque (produto_id, loja_id, quantidade) values (?, ?, ?)", produtoId, lojaId,
				quantidade);
	}

	private void movimentacao(long produtoId, long lojaId, String tipo, int quantidade, LocalDateTime dataHora) {
		jdbc.update("""
				insert into movimentacao_estoque (produto_id, loja_id, tipo, quantidade, data_hora, usuario_id)
				values (?, ?, ?, ?, ?, ?)""", produtoId, lojaId, tipo, quantidade, dataHora, adminId);
	}

	private long categoriaDe(long produtoId) {
		return jdbc.queryForObject("select categoria_id from produto where id = ?", Long.class, produtoId);
	}

	private ResultActions publicar(long campanha, LocalDateTime publicadaEm) throws Exception {
		return mvc.perform(patch(URL + "/" + campanha + "/publicar").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content(publicadaEm == null ? "{}" : "{\"publicadaEm\": \"" + publicadaEm + "\"}"));
	}

	private ResultActions medir(long campanha) throws Exception {
		return mvc.perform(post(URL + "/" + campanha + "/resultado").header("Authorization", bearer(admin)));
	}

	private ResultActions detalhe(long campanha) throws Exception {
		return mvc.perform(get(URL + "/" + campanha).header("Authorization", bearer(admin))).andExpect(status().isOk());
	}

	/** Os avisos da campanha como aparecem no comparativo (RF61). */
	private List<String> avisosNoComparativo(long campanha) throws Exception {
		String json = mvc.perform(get(URL + "/resultados").param("lojaId", String.valueOf(loja))
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		List<List<String>> avisos = JsonPath.read(json, "$.campanhas[?(@.campanhaId == " + campanha + ")].resultado.avisos");
		assertThat(avisos).hasSize(1);
		return avisos.getFirst();
	}

}

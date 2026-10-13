package erp_marketing.backend.estoque;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.estoque.entity.TipoMovimentacao;
import erp_marketing.backend.estoque.service.EstoqueService;

/** RF21–RF25, RN18. */
class EstoqueIntegrationTest extends TesteIntegracaoBase {

	@Autowired
	EstoqueService estoqueService;

	@Autowired
	UsuarioRepository usuarioRepository;

	String admin;
	long loja;
	long produto;

	@BeforeEach
	void prepararProdutoELoja() throws Exception {
		admin = tokenAdmin();
		loja = criarLojaFisica(admin);
		long cat = criarCategoria(admin, unico("Papelaria"), null);
		produto = criarProduto(admin, cat, "Caderno");
	}

	@AfterEach
	void limparAutenticacao() {
		SecurityContextHolder.clearContext();
	}

	@Test
	void entradaCriaALinhaEAjustePorSaldoContadoGravaADiferenca() throws Exception {
		entrada(10).andExpect(status().isCreated()).andExpect(jsonPath("$.quantidade").value(10));

		mvc.perform(post("/api/estoque/ajustes")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"produtoId": %d, "lojaId": %d, "saldoContado": 7, "motivo": "Contagem de fim de mês"}
						""".formatted(produto, loja)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.quantidade").value(7));

		mvc.perform(get("/api/estoque/lojas/%d/produtos/%d/movimentacoes".formatted(loja, produto))
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(2))
				.andExpect(jsonPath("$.content[0].tipo").value("AJUSTE"))
				.andExpect(jsonPath("$.content[0].quantidade").value(-3))
				.andExpect(jsonPath("$.content[0].observacao").value("Contagem de fim de mês"))
				.andExpect(jsonPath("$.content[1].tipo").value("ENTRADA"))
				.andExpect(jsonPath("$.content[1].usuarioNome").value("Administrador"));
	}

	@Test
	void ajusteParaOMesmoSaldoEhRecusado() throws Exception {
		entrada(5);
		mvc.perform(post("/api/estoque/ajustes")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"produtoId": %d, "lojaId": %d, "saldoContado": 5, "motivo": "Conferência"}
						""".formatted(produto, loja)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("O saldo já é 5. Não há nada para ajustar."));
	}

	/** O mesmo método será usado pela venda na etapa 3: saída maior que o saldo é recusada com mensagem clara. */
	@Test
	void saidaMaiorQueOSaldoEhRecusadaPeloServico() throws Exception {
		entrada(2);
		autenticarComoAdmin();

		assertThatThrownBy(() -> estoqueService.movimentar(produto, loja, TipoMovimentacao.SAIDA_VENDA, -3, null, null))
				.isInstanceOf(NegocioException.class)
				.hasMessageContaining("Saldo insuficiente de \"Caderno\"")
				.hasMessageContaining("disponível 2, solicitado 3");
	}

	@Test
	void saldoAbaixoDoMinimoApareceNosFiltrosENoAlerta() throws Exception {
		entrada(3);
		mvc.perform(put("/api/estoque/lojas/%d/produtos/%d/minimo".formatted(loja, produto))
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"estoqueMinimo\": 5}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.abaixoMinimo").value(true));

		mvc.perform(get("/api/estoque").param("lojaId", String.valueOf(loja)).param("situacao", "ABAIXO_MINIMO")
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[*].produtoId", hasItem((int) produto)));
		mvc.perform(get("/api/produtos").param("lojaId", String.valueOf(loja)).param("estoque", "ABAIXO_MINIMO")
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content[*].id", hasItem((int) produto)))
				.andExpect(jsonPath("$.content[0].saldo").value(3));
		mvc.perform(get("/api/estoque/alertas").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.abaixoDoMinimo", greaterThanOrEqualTo(1)));
	}

	@Test
	void operadorConsultaSoAsSuasLojasENaoMovimenta() throws Exception {
		entrada(4);
		long outraLoja = criarLojaFisica(admin);
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR", loja);
		String operador = token(login, "senha12345");

		mvc.perform(get("/api/estoque").param("lojaId", String.valueOf(loja)).header("Authorization", bearer(operador)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[0].quantidade").value(4));
		mvc.perform(get("/api/estoque").param("lojaId", String.valueOf(outraLoja))
				.header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/estoque/entradas")
				.header("Authorization", bearer(operador))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"produtoId\": %d, \"lojaId\": %d, \"quantidade\": 1}".formatted(produto, loja)))
				.andExpect(status().isForbidden());
	}

	private org.springframework.test.web.servlet.ResultActions entrada(int quantidade) throws Exception {
		return mvc.perform(post("/api/estoque/entradas")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"produtoId": %d, "lojaId": %d, "quantidade": %d, "observacao": "Nota 123"}
						""".formatted(produto, loja, quantidade)));
	}

	/** Chamadas diretas ao serviço precisam de um usuário logado (a movimentação registra quem fez). */
	private void autenticarComoAdmin() {
		Long adminId = usuarioRepository.findByLogin("admin").orElseThrow().getId();
		Jwt jwt = Jwt.withTokenValue("teste").header("alg", "none").subject(adminId.toString()).build();
		SecurityContextHolder.getContext().setAuthentication(
				new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_ADMINISTRADOR"))));
	}

}

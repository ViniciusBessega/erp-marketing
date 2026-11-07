package erp_marketing.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

/**
 * Base dos testes de integração: sobe a aplicação inteira contra um PostgreSQL 17 real (Testcontainers),
 * com as migrations aplicadas. Todas as classes de teste compartilham o mesmo contexto e o mesmo banco,
 * por isso cada teste cria dados com nomes únicos.
 */
@SpringBootTest(properties = { "app.jwt.secret=segredo-somente-para-testes-com-mais-de-32-caracteres",
		"app.slm.carga-inicial-automatica=false",
		// O .env da raiz (lido em dev) pode trocar a senha do admin inicial; nos testes ela é sempre a padrão
		"app.admin.login=admin", "app.admin.senha=admin123",
		// A IA externa é a falsa (padrão); as novas tentativas não precisam esperar segundos nos testes
		"app.ia-externa.provedor=falso", "app.ia-externa.espera-nova-tentativa-ms=10" })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class TesteIntegracaoBase {

	@Autowired
	protected MockMvc mvc;

	protected String token(String login, String senha) throws Exception {
		String resposta = mvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"login": "%s", "senha": "%s"}
						""".formatted(login, senha)))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return JsonPath.read(resposta, "$.token");
	}

	/** Token do administrador inicial (admin / admin123, padrão de desenvolvimento). */
	protected String tokenAdmin() throws Exception {
		return token("admin", "admin123");
	}

	/**
	 * Cria um usuário com a senha "senha12345" e devolve o id.
	 * Operador precisa de loja (RF04): se nenhuma for informada, cria uma loja física para ele.
	 */
	protected long criarUsuario(String tokenAdmin, String login, String perfil, long... lojaIds) throws Exception {
		if (perfil.equals("OPERADOR") && lojaIds.length == 0) {
			lojaIds = new long[] { criarLojaFisica(tokenAdmin) };
		}
		String ids = Arrays.stream(lojaIds).mapToObj(String::valueOf).collect(Collectors.joining(","));
		String resposta = mvc.perform(post("/api/usuarios")
				.header("Authorization", "Bearer " + tokenAdmin)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Usuário %s", "login": "%s", "senha": "senha12345", "perfil": "%s", "lojaIds": [%s]}
						""".formatted(login, login, perfil, ids)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return id(resposta);
	}

	/** Cria uma loja física completa (endereço e horário) e devolve o id. */
	protected long criarLojaFisica(String tokenAdmin) throws Exception {
		return criar(tokenAdmin, "/api/lojas", """
				{"nome": "%s", "tipo": "FISICA", "cep": "90010-000", "logradouro": "Rua dos Andradas",
				 "numero": "100", "cidade": "Porto Alegre", "uf": "rs", "horarioFuncionamento": "Seg a sex, 9h às 18h"}
				""".formatted(unico("Loja")));
	}

	/** Cria uma categoria (raiz se paiId for null) e devolve o id. */
	protected long criarCategoria(String tokenAdmin, String nome, Long paiId) throws Exception {
		return criar(tokenAdmin, "/api/categorias", """
				{"nome": "%s", "categoriaPaiId": %s}
				""".formatted(nome, paiId));
	}

	/** Cria um produto sem promoção, a R$ 99,90, e devolve o id. */
	protected long criarProduto(String tokenAdmin, long categoriaId, String nome) throws Exception {
		return criarProduto(tokenAdmin, categoriaId, nome, "99.90");
	}

	/**
	 * Cria um produto sem promoção com o preço informado e devolve o id. A venda tem de usar esse preço (RN12): o
	 * preço unitário é sempre o do produto na data da venda.
	 */
	protected long criarProduto(String tokenAdmin, long categoriaId, String nome, String preco) throws Exception {
		return criar(tokenAdmin, "/api/produtos", """
				{"categoriaId": %d, "nome": "%s", "preco": %s}
				""".formatted(categoriaId, nome, preco));
	}

	/** Cria um cliente só com o nome e devolve o id. */
	protected long criarCliente(String token, String nome) throws Exception {
		return criar(token, "/api/clientes", """
				{"nome": "%s"}
				""".formatted(nome));
	}

	/** Entrada de estoque do produto na loja (precisa do token do Administrador). */
	protected void darEntrada(String tokenAdmin, long produtoId, long lojaId, int quantidade) throws Exception {
		mvc.perform(post("/api/estoque/entradas")
				.header("Authorization", bearer(tokenAdmin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"produtoId": %d, "lojaId": %d, "quantidade": %d}
						""".formatted(produtoId, lojaId, quantidade)))
				.andExpect(status().isCreated());
	}

	/** POST que deve responder 201; devolve o "id" da resposta. */
	protected long criar(String token, String url, String json) throws Exception {
		String resposta = mvc.perform(post(url)
				.header("Authorization", bearer(token))
				.contentType(MediaType.APPLICATION_JSON)
				.content(json))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return id(resposta);
	}

	protected static long id(String json) {
		return ((Number) JsonPath.read(json, "$.id")).longValue();
	}

	protected static String unico(String prefixo) {
		return prefixo + "-" + UUID.randomUUID().toString().substring(0, 8);
	}

	protected static String bearer(String token) {
		return "Bearer " + token;
	}

}

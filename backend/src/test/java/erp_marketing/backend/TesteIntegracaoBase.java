package erp_marketing.backend;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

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
@SpringBootTest(properties = "app.jwt.secret=segredo-somente-para-testes-com-mais-de-32-caracteres")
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

	/** Cria um usuário com a senha "senha12345" e devolve o id. */
	protected long criarUsuario(String tokenAdmin, String login, String perfil) throws Exception {
		String resposta = mvc.perform(post("/api/usuarios")
				.header("Authorization", "Bearer " + tokenAdmin)
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Usuário %s", "login": "%s", "senha": "senha12345", "perfil": "%s"}
						""".formatted(login, login, perfil)))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return ((Number) JsonPath.read(resposta, "$.id")).longValue();
	}

	protected static String unico(String prefixo) {
		return prefixo + "-" + UUID.randomUUID().toString().substring(0, 8);
	}

	protected static String bearer(String token) {
		return "Bearer " + token;
	}

}

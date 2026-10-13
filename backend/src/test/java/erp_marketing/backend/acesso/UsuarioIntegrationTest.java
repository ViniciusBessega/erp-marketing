package erp_marketing.backend.acesso;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.jayway.jsonpath.JsonPath;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.comum.erro.TradutorConstraint;

class UsuarioIntegrationTest extends TesteIntegracaoBase {

	@Test
	void loginRepetidoViraMensagemClaraDaConstraint() throws Exception {
		String admin = tokenAdmin();
		String login = unico("dup");
		criarUsuario(admin, login, "ADMINISTRADOR");

		mvc.perform(post("/api/usuarios")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Outro", "login": "%s", "senha": "senha12345", "perfil": "ADMINISTRADOR"}
						""".formatted(login)))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(TradutorConstraint.mensagemPara("uk_usuario_login")));
	}

	@Test
	void senhaComMenosDe8CaracteresEhRecusada() throws Exception {
		mvc.perform(post("/api/usuarios")
				.header("Authorization", bearer(tokenAdmin()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Curta", "login": "%s", "senha": "1234567", "perfil": "OPERADOR"}
						""".formatted(unico("curta"))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].campo").value("senha"));
	}

	@Test
	void administradorNaoDesativaOProprioUsuario() throws Exception {
		String admin = tokenAdmin();
		String me = mvc.perform(get("/api/auth/me").header("Authorization", bearer(admin)))
				.andReturn().getResponse().getContentAsString();
		Number id = JsonPath.read(me, "$.id");

		mvc.perform(patch("/api/usuarios/" + id + "/desativar").header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Você não pode desativar o seu próprio usuário."));
	}

	@Test
	void usuarioTrocaAPropriaSenhaInformandoAAtual() throws Exception {
		String login = unico("troca");
		criarUsuario(tokenAdmin(), login, "OPERADOR");
		String operador = token(login, "senha12345");

		mvc.perform(put("/api/auth/minha-senha")
				.header("Authorization", bearer(operador))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"senhaAtual": "errada123", "novaSenha": "novaSenha123"}
						"""))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("A senha atual está incorreta."));

		mvc.perform(put("/api/auth/minha-senha")
				.header("Authorization", bearer(operador))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"senhaAtual": "senha12345", "novaSenha": "novaSenha123"}
						"""))
				.andExpect(status().isNoContent());

		token(login, "novaSenha123"); // falha o teste se o login com a nova senha não funcionar
	}

	@Test
	void administradorRedefineSenhaDeOutroUsuario() throws Exception {
		String admin = tokenAdmin();
		String login = unico("redef");
		long id = criarUsuario(admin, login, "OPERADOR");

		mvc.perform(put("/api/usuarios/" + id + "/senha")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"novaSenha": "redefinida123"}
						"""))
				.andExpect(status().isNoContent());

		token(login, "redefinida123");
	}

	@Test
	void listagemPaginadaFiltraPorPerfil() throws Exception {
		String admin = tokenAdmin();
		criarUsuario(admin, unico("lista"), "OPERADOR");

		mvc.perform(get("/api/usuarios").param("perfil", "OPERADOR").param("size", "50")
				.header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content[*].perfil", everyItem(is("OPERADOR"))))
				.andExpect(jsonPath("$.page.totalElements").isNumber());
	}

}

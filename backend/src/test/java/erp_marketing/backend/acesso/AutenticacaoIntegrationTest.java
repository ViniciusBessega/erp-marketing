package erp_marketing.backend.acesso;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import erp_marketing.backend.TesteIntegracaoBase;

class AutenticacaoIntegrationTest extends TesteIntegracaoBase {

	@Test
	void adminInicialEhCriadoEConsegueLogar() throws Exception {
		mvc.perform(get("/api/auth/me").header("Authorization", bearer(tokenAdmin())))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.login").value("admin"))
				.andExpect(jsonPath("$.perfil").value("ADMINISTRADOR"));
	}

	@Test
	void senhaErradaDevolve401EmPortugues() throws Exception {
		mvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"login": "admin", "senha": "senha-errada"}
						"""))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.detail").value("Login ou senha inválidos, ou usuário desativado."));
	}

	@Test
	void rotaProtegidaSemTokenOuComTokenInvalidoDevolve401() throws Exception {
		mvc.perform(get("/api/auth/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.title").value("Não autenticado"));
		mvc.perform(get("/api/auth/me").header("Authorization", "Bearer token.invalido.qualquer"))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void usuarioDesativadoNaoFazLoginEPerdeOAcessoNaHora() throws Exception {
		String admin = tokenAdmin();
		String login = unico("op");
		long id = criarUsuario(admin, login, "OPERADOR");
		String tokenAntigo = token(login, "senha12345");

		mvc.perform(patch("/api/usuarios/" + id + "/desativar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.ativo").value(false));

		// novo login recusado
		mvc.perform(post("/api/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"login": "%s", "senha": "senha12345"}
						""".formatted(login)))
				.andExpect(status().isUnauthorized());
		// token emitido antes da desativação também deixa de valer
		mvc.perform(get("/api/auth/me").header("Authorization", bearer(tokenAntigo)))
				.andExpect(status().isUnauthorized());
	}

	@Test
	void operadorNaoAcessaRotasDeAdministrador() throws Exception {
		String login = unico("op");
		criarUsuario(tokenAdmin(), login, "OPERADOR");
		String operador = token(login, "senha12345");

		mvc.perform(get("/api/usuarios").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden())
				.andExpect(jsonPath("$.detail").value("Você não tem permissão para esta operação."));
		mvc.perform(get("/api/configuracoes").header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
	}

	@Test
	void administradorRebaixadoPerdeOsPoderesNaHora() throws Exception {
		String admin = tokenAdmin();
		String login = unico("adm");
		long id = criarUsuario(admin, login, "ADMINISTRADOR");
		String tokenDoRebaixado = token(login, "senha12345");

		mvc.perform(get("/api/configuracoes").header("Authorization", bearer(tokenDoRebaixado)))
				.andExpect(status().isOk());

		long loja = criarLojaFisica(admin);
		mvc.perform(put("/api/usuarios/" + id)
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Rebaixado", "login": "%s", "perfil": "OPERADOR", "lojaIds": [%d]}
						""".formatted(login, loja)))
				.andExpect(status().isOk());

		// o token ainda diz ADMINISTRADOR, mas o perfil usado é o do banco
		mvc.perform(get("/api/configuracoes").header("Authorization", bearer(tokenDoRebaixado)))
				.andExpect(status().isForbidden());
	}

}

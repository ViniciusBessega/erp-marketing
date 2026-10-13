package erp_marketing.backend.acesso;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import erp_marketing.backend.TesteIntegracaoBase;

/** RF04: vínculo do Operador com lojas. */
class UsuarioLojaIntegrationTest extends TesteIntegracaoBase {

	@Test
	void operadorSemLojaEhRecusado() throws Exception {
		mvc.perform(post("/api/usuarios")
				.header("Authorization", bearer(tokenAdmin()))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Sem loja", "login": "%s", "senha": "senha12345", "perfil": "OPERADOR", "lojaIds": []}
						""".formatted(unico("semloja"))))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Vincule o Operador a pelo menos uma loja ativa."));
	}

	@Test
	void vinculoEhSalvoEDevolvidoNoUsuario() throws Exception {
		String admin = tokenAdmin();
		long loja = criarLojaFisica(admin);
		long id = criarUsuario(admin, unico("op"), "OPERADOR", loja);

		mvc.perform(get("/api/usuarios/" + id).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.lojas.length()").value(1))
				.andExpect(jsonPath("$.lojas[0].id").value((int) loja));
	}

	@Test
	void administradorNaoGuardaLojas() throws Exception {
		String admin = tokenAdmin();
		long loja = criarLojaFisica(admin);
		long id = criarUsuario(admin, unico("adm"), "ADMINISTRADOR", loja);

		mvc.perform(get("/api/usuarios/" + id).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.lojas.length()").value(0));
	}

}

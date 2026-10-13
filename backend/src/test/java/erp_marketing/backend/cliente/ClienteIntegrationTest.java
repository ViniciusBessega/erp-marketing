package erp_marketing.backend.cliente;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.cliente.service.ValidadorCnpj;
import erp_marketing.backend.cliente.service.ValidadorCpf;

/** RF27–RF30. */
class ClienteIntegrationTest extends TesteIntegracaoBase {

	String admin;

	@BeforeEach
	void entrar() throws Exception {
		admin = tokenAdmin();
	}

	@Test
	void cadastraComCpfMascaradoERecusaCpfRepetidoOuInvalido() throws Exception {
		String cpf = cpfAleatorio();
		String mascarado = cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-"
				+ cpf.substring(9);
		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Ana Souza", "cpf": "%s", "genero": "FEMININO", "uf": "rs", "pais": "Brasil"}
						""".formatted(mascarado)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.cpf").value(cpf))
				.andExpect(jsonPath("$.uf").value("RS"))
				.andExpect(jsonPath("$.consentimentoAtivo").value(false));

		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\": \"Outra\", \"cpf\": \"%s\"}".formatted(cpf)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Já existe um cliente com este CPF."));

		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\": \"Outra\", \"cpf\": \"111.111.111-11\"}"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("CPF inválido. Confira os números digitados."));
	}

	@Test
	void dataDeNascimentoFuturaEhRecusada() throws Exception {
		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"nome\": \"Bebê do futuro\", \"dataNascimento\": \"%s\"}"
						.formatted(LocalDate.now().plusDays(1))))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].campo").value("dataNascimento"))
				.andExpect(jsonPath("$.errors[0].mensagem").value("A data de nascimento não pode ser futura."));
	}

	@Test
	void consentimentoEhUmHistoricoDeAceitesERevogacoes() throws Exception {
		long cliente = criarCliente(admin, unico("Bruno"));
		String url = "/api/clientes/%d/consentimentos".formatted(cliente);

		mvc.perform(post(url).header("Authorization", bearer(admin)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.consentimentoAtivo").value(true));
		// Segundo aceite com um ativo é recusado
		mvc.perform(post(url).header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Este cliente já tem um consentimento ativo."));

		mvc.perform(patch(url + "/revogar").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.consentimentoAtivo").value(false))
				.andExpect(jsonPath("$.consentimentos[0].dataRevogacao").isNotEmpty());
		mvc.perform(patch(url + "/revogar").header("Authorization", bearer(admin)))
				.andExpect(status().is(422));

		// Novo aceite cria uma nova linha; a antiga continua revogada
		mvc.perform(post(url).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.consentimentos.length()").value(2))
				.andExpect(jsonPath("$.consentimentos[0].ativo").value(true))
				.andExpect(jsonPath("$.consentimentos[1].ativo").value(false))
				.andExpect(jsonPath("$.consentimentos[0].registradoPorNome").value("Administrador"));
	}

	@Test
	void anonimizarApagaOsDadosPessoaisERevogaOConsentimento() throws Exception {
		long cliente = criar(admin, "/api/clientes", """
				{"nome": "Carla Dias", "cpf": "%s", "email": "carla@exemplo.com", "telefone": "51999990000",
				 "dataNascimento": "1990-05-10", "genero": "FEMININO", "cidade": "Canoas", "uf": "RS", "pais": "Brasil"}
				""".formatted(cpfAleatorio()));
		mvc.perform(post("/api/clientes/%d/consentimentos".formatted(cliente)).header("Authorization", bearer(admin)));

		mvc.perform(post("/api/clientes/%d/anonimizar".formatted(cliente)).header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Cliente anonimizado"))
				.andExpect(jsonPath("$.cpf").isEmpty())
				.andExpect(jsonPath("$.email").isEmpty())
				.andExpect(jsonPath("$.telefone").isEmpty())
				.andExpect(jsonPath("$.dataNascimento").isEmpty())
				.andExpect(jsonPath("$.genero").isEmpty())
				.andExpect(jsonPath("$.cidade").isEmpty())
				.andExpect(jsonPath("$.uf").isEmpty())
				.andExpect(jsonPath("$.pais").isEmpty())
				.andExpect(jsonPath("$.anonimizado").value(true))
				.andExpect(jsonPath("$.anonimizadoEm").isNotEmpty())
				.andExpect(jsonPath("$.consentimentoAtivo").value(false));

		mvc.perform(put("/api/clientes/%d".formatted(cliente)).header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Carla de novo\"}"))
				.andExpect(status().is(422));
		mvc.perform(post("/api/clientes/%d/anonimizar".formatted(cliente)).header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Este cliente já foi anonimizado."));
	}

	@Test
	void operadorCadastraERegistraConsentimentoMasNaoDesativaNemAnonimiza() throws Exception {
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR");
		String operador = token(login, "senha12345");

		long cliente = criarCliente(operador, unico("Diego"));
		mvc.perform(post("/api/clientes/%d/consentimentos".formatted(cliente)).header("Authorization", bearer(operador)))
				.andExpect(status().isCreated());
		mvc.perform(get("/api/clientes/%d".formatted(cliente)).header("Authorization", bearer(operador)))
				.andExpect(status().isOk());

		mvc.perform(patch("/api/clientes/%d/desativar".formatted(cliente)).header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
		mvc.perform(post("/api/clientes/%d/anonimizar".formatted(cliente)).header("Authorization", bearer(operador)))
				.andExpect(status().isForbidden());
	}

	@Test
	void opcoesNaoTrazemClientesInativosNemAnonimizados() throws Exception {
		String prefixo = unico("Opcao");
		long ativo = criarCliente(admin, prefixo + " ativo");
		long inativo = criarCliente(admin, prefixo + " inativo");
		long anonimo = criarCliente(admin, prefixo + " anonimo");
		mvc.perform(patch("/api/clientes/%d/desativar".formatted(inativo)).header("Authorization", bearer(admin)));
		mvc.perform(post("/api/clientes/%d/anonimizar".formatted(anonimo)).header("Authorization", bearer(admin)));

		mvc.perform(get("/api/clientes/opcoes").param("busca", prefixo).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(ativo));
	}

	@Test
	void empresaExigeCnpjValidoEGuardaRazaoSocialFantasiaEInscricaoEstadual() throws Exception {
		String cnpj = cnpjAleatorio();
		String mascarado = cnpj.substring(0, 2) + "." + cnpj.substring(2, 5) + "." + cnpj.substring(5, 8) + "/"
				+ cnpj.substring(8, 12) + "-" + cnpj.substring(12);
		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"tipoPessoa": "JURIDICA", "nome": "Comércio Silva LTDA", "nomeFantasia": "Silva Presentes",
						 "cnpj": "%s", "inscricaoEstadual": "0961234567",
						 "cpf": "52998224725", "dataNascimento": "1990-01-01", "genero": "FEMININO"}
						""".formatted(mascarado)))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.tipoPessoa").value("JURIDICA"))
				.andExpect(jsonPath("$.nome").value("Comércio Silva LTDA"))
				.andExpect(jsonPath("$.nomeFantasia").value("Silva Presentes"))
				.andExpect(jsonPath("$.cnpj").value(cnpj))
				.andExpect(jsonPath("$.inscricaoEstadual").value("0961234567"))
				// Campos de pessoa física são ignorados para empresa
				.andExpect(jsonPath("$.cpf").isEmpty())
				.andExpect(jsonPath("$.dataNascimento").isEmpty())
				.andExpect(jsonPath("$.genero").isEmpty());

		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"tipoPessoa\": \"JURIDICA\", \"nome\": \"Sem CNPJ LTDA\"}"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Informe o CNPJ da empresa."));
		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"tipoPessoa\": \"JURIDICA\", \"nome\": \"Outra\", \"cnpj\": \"11.222.333/0001-82\"}"))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("CNPJ inválido. Confira os caracteres digitados."));
		mvc.perform(post("/api/clientes").header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"tipoPessoa\": \"JURIDICA\", \"nome\": \"Repetida\", \"cnpj\": \"%s\"}".formatted(cnpj)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Já existe um cliente com este CNPJ."));
	}

	@Test
	void empresaNaoTemConsentimentoNemAnonimizacaoENaoViraPessoaFisica() throws Exception {
		long empresa = criar(admin, "/api/clientes", """
				{"tipoPessoa": "JURIDICA", "nome": "%s", "cnpj": "%s"}
				""".formatted(unico("Empresa"), cnpjAleatorio()));

		mvc.perform(post("/api/clientes/%d/consentimentos".formatted(empresa)).header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("O consentimento LGPD só se aplica a pessoa física."));
		mvc.perform(post("/api/clientes/%d/anonimizar".formatted(empresa)).header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail", org.hamcrest.Matchers.startsWith("A anonimização (LGPD) só se aplica")));
		mvc.perform(put("/api/clientes/%d".formatted(empresa)).header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"tipoPessoa\": \"FISICA\", \"nome\": \"Pessoa\"}"))
				.andExpect(status().is(422));
	}

	@Test
	void buscaDaVendaFiltraPorPessoaOuEmpresaEAchaPeloCnpjOuNomeFantasia() throws Exception {
		String prefixo = unico("Busca");
		String cnpj = cnpjAleatorio();
		long pessoa = criarCliente(admin, prefixo + " pessoa");
		long empresa = criar(admin, "/api/clientes", """
				{"tipoPessoa": "JURIDICA", "nome": "%s empresa LTDA", "nomeFantasia": "Fantasia %s", "cnpj": "%s"}
				""".formatted(prefixo, prefixo, cnpj));

		mvc.perform(get("/api/clientes/opcoes").param("busca", prefixo).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(2));
		mvc.perform(get("/api/clientes/opcoes").param("busca", prefixo).param("tipoPessoa", "FISICA")
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(pessoa));
		mvc.perform(get("/api/clientes/opcoes").param("busca", prefixo).param("tipoPessoa", "JURIDICA")
				.header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.length()").value(1))
				.andExpect(jsonPath("$[0].id").value(empresa))
				.andExpect(jsonPath("$[0].nomeFantasia").value("Fantasia " + prefixo));
		mvc.perform(get("/api/clientes/opcoes").param("busca", cnpj.substring(0, 2) + "." + cnpj.substring(2, 8))
				.param("tipoPessoa", "JURIDICA").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$[0].id").value(empresa));
		mvc.perform(get("/api/clientes").param("documento", cnpj).header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.content.length()").value(1))
				.andExpect(jsonPath("$.content[0].tipoPessoa").value("JURIDICA"));
	}

	/** CNPJ numérico válido aleatório (único no banco compartilhado). */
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

}

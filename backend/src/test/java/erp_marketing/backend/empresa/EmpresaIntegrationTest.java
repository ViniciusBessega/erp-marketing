package erp_marketing.backend.empresa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import erp_marketing.backend.TesteIntegracaoBase;
import erp_marketing.backend.comum.erro.TradutorConstraint;
import erp_marketing.backend.empresa.entity.Empresa;
import erp_marketing.backend.empresa.repository.EmpresaRepository;

class EmpresaIntegrationTest extends TesteIntegracaoBase {

	@Autowired
	EmpresaRepository empresaRepository;

	String admin;

	/** Os testes de identidade visual dependem de a empresa já existir. */
	@BeforeEach
	void salvarDadosDaEmpresa() throws Exception {
		admin = tokenAdmin();
		mvc.perform(put("/api/empresa")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Loja Exemplo", "segmento": "Moda", "descricao": "Roupas femininas",
						 "publicoAlvo": "Mulheres de 25 a 45 anos",
						 "redesSociais": [{"rede": "INSTAGRAM", "endereco": "lojaexemplo"}]}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Loja Exemplo"))
				.andExpect(jsonPath("$.redesSociais[0].endereco").value("@lojaexemplo"))
				.andExpect(jsonPath("$.redesSociais[0].link").value("https://www.instagram.com/lojaexemplo"));
	}

	@Test
	void linkNoLugarDoPerfilDoInstagramEhRecusado() throws Exception {
		mvc.perform(put("/api/empresa")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Loja Exemplo",
						 "redesSociais": [{"rede": "INSTAGRAM", "endereco": "https://instagram.com/lojaexemplo"}]}
						"""))
				.andExpect(status().is(422));
	}

	@Test
	void salvarDadosMantemUmUnicoRegistroComId1() {
		assertThat(empresaRepository.count()).isEqualTo(1);
		assertThat(empresaRepository.findById(Empresa.ID_UNICO)).isPresent();
	}

	@Test
	void operadorLeOsDadosMasNaoAltera() throws Exception {
		String login = unico("op");
		criarUsuario(admin, login, "OPERADOR");
		String operador = token(login, "senha12345");

		mvc.perform(get("/api/empresa").header("Authorization", bearer(operador)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.nome").value("Loja Exemplo"));
		mvc.perform(put("/api/empresa")
				.header("Authorization", bearer(operador))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"nome": "Invasor"}
						"""))
				.andExpect(status().isForbidden());
	}

	@Test
	void identidadeVisualSalvaUmaCorPorPapel() throws Exception {
		mvc.perform(put("/api/empresa/identidade-visual")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"slogan": "Vista-se bem", "tomVoz": "DESCONTRAIDO", "tomVozDescricao": "Próximo e alegre",
						 "cores": [{"papel": "PRIMARIA", "hex": "#ff0000"}, {"papel": "DESTAQUE", "hex": "#00FF00"}]}
						"""))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.tomVoz").value("DESCONTRAIDO"))
				.andExpect(jsonPath("$.cores.length()").value(2))
				.andExpect(jsonPath("$.cores[?(@.papel == 'PRIMARIA')].hex").value("#FF0000"));
	}

	@Test
	void corRepetidaParaOMesmoPapelEhRecusada() throws Exception {
		mvc.perform(put("/api/empresa/identidade-visual")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"cores": [{"papel": "PRIMARIA", "hex": "#FF0000"}, {"papel": "PRIMARIA", "hex": "#0000FF"}]}
						"""))
				.andExpect(status().is(422));
	}

	@Test
	void corForaDoFormatoHexadecimalEhRecusada() throws Exception {
		mvc.perform(put("/api/empresa/identidade-visual")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("""
						{"cores": [{"papel": "PRIMARIA", "hex": "vermelho"}]}
						"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.errors[0].mensagem").value("A cor deve estar no formato #RRGGBB."));
	}

	@Test
	void termoProibidoRepetidoComOutraCaixaViolaOIndiceUnico() throws Exception {
		String termo = unico("barato");
		mvc.perform(post("/api/empresa/termos-proibidos")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"termo\": \"%s\"}".formatted(termo)))
				.andExpect(status().isCreated());

		mvc.perform(post("/api/empresa/termos-proibidos")
				.header("Authorization", bearer(admin))
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"termo\": \"%s\"}".formatted(termo.toUpperCase())))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.detail").value(TradutorConstraint.mensagemPara("uk_termo_proibido_termo")));
	}

	@Test
	void logoPngEhAceitoEDevolvidoComOContentTypeCorreto() throws Exception {
		BufferedImage imagem = new BufferedImage(10, 10, BufferedImage.TYPE_INT_RGB);
		ByteArrayOutputStream png = new ByteArrayOutputStream();
		ImageIO.write(imagem, "png", png);
		// o nome e o Content-Type enviados são ignorados: o formato vem do conteúdo
		MockMultipartFile arquivo = new MockMultipartFile("arquivo", "logo.jpg", "image/jpeg", png.toByteArray());

		mvc.perform(multipart(HttpMethod.PUT, "/api/empresa/logo").file(arquivo)
				.header("Authorization", bearer(admin)))
				.andExpect(status().isNoContent());

		mvc.perform(get("/api/empresa/logo").header("Authorization", bearer(admin)))
				.andExpect(status().isOk())
				.andExpect(content().contentType("image/png"));
		mvc.perform(get("/api/empresa").header("Authorization", bearer(admin)))
				.andExpect(jsonPath("$.possuiLogo").value(true));
	}

	@Test
	void arquivoQueNaoEhImagemEhRecusado() throws Exception {
		MockMultipartFile falso = new MockMultipartFile("arquivo", "logo.png", "image/png",
				"isto não é uma imagem".getBytes());

		mvc.perform(multipart(HttpMethod.PUT, "/api/empresa/logo").file(falso)
				.header("Authorization", bearer(admin)))
				.andExpect(status().is(422))
				.andExpect(jsonPath("$.detail").value("Formato de imagem não aceito. Use JPEG, PNG ou WebP."));
	}

}

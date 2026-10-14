package erp_marketing.backend.slm;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.SugestoesSlm;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm.RegrasBriefing;

/** Validação das respostas da SLM: o que faz uma resposta ser recusada e ir para a nova tentativa. */
class ValidadorRespostaSlmTest {

	private static final RegrasBriefing REGRAS = new RegrasBriefing(Set.of(1L, 2L), Set.of(2L), "INSTAGRAM", "FEED",
			List.of("barato"));

	private static BriefingSlm briefing(Long produto, String mensagem, String rede) {
		return new BriefingSlm(produto, "Mulheres de 25 a 34 anos", "Girar estoque", "Descontraído", mensagem,
				"Visite a loja na Rua X, 100", rede, "FEED", "Foto do produto em mesa clara", "Vendeu 30 unidades",
				"");
	}

	@Test
	void briefingCorretoNaoTemProblemas() {
		assertThat(ValidadorRespostaSlm.validar(briefing(1L, "Conheça a novidade", "INSTAGRAM"), REGRAS)).isEmpty();
	}

	@Test
	void produtoForaDosCandidatosEhRecusado() {
		assertThat(ValidadorRespostaSlm.validar(briefing(99L, "Conheça", "INSTAGRAM"), REGRAS))
				.anyMatch(p -> p.contains("produtosCandidatos"));
	}

	@Test
	void campoVazioERedeDiferenteSaoRecusados() {
		List<String> problemas = ValidadorRespostaSlm.validar(briefing(1L, " ", "facebook"), REGRAS);
		assertThat(problemas).anyMatch(p -> p.contains("mensagemPrincipal"));
		assertThat(problemas).anyMatch(p -> p.contains("redeSocial"));
	}

	@Test
	void termoProibidoEhRecusadoSemDiferenciarMaiusculas() {
		assertThat(ValidadorRespostaSlm.validar(briefing(1L, "Tudo BARATO hoje", "INSTAGRAM"), REGRAS))
				.anyMatch(p -> p.contains("termo proibido"));
	}

	@Test
	void promocaoForaDoPeriodoEhRecusada() {
		// RN12: o produto 2 está sem promoção vigente
		assertThat(ValidadorRespostaSlm.validar(briefing(2L, "Aproveite a promoção!", "INSTAGRAM"), REGRAS))
				.anyMatch(p -> p.contains("promoção"));
		// o produto 1 está em promoção: pode citar
		assertThat(ValidadorRespostaSlm.validar(briefing(1L, "Aproveite a promoção!", "INSTAGRAM"), REGRAS))
				.isEmpty();
	}

	@Test
	void sugestoesRepetidasOuForaDosCandidatosSaoRecusadas() {
		SugestoesSlm.Sugestao boa = new SugestoesSlm.Sugestao(1L, "Adultos", "Vender", "Dados");
		SugestoesSlm.Sugestao fora = new SugestoesSlm.Sugestao(7L, "Adultos", "Vender", "Dados");
		assertThat(ValidadorRespostaSlm.validar(new SugestoesSlm(List.of(boa)), Set.of(1L), List.of())).isEmpty();
		assertThat(ValidadorRespostaSlm.validar(new SugestoesSlm(List.of(boa, boa)), Set.of(1L), List.of()))
				.anyMatch(p -> p.contains("mais de uma vez"));
		assertThat(ValidadorRespostaSlm.validar(new SugestoesSlm(List.of(fora)), Set.of(1L), List.of()))
				.anyMatch(p -> p.contains("produtosCandidatos"));
		assertThat(ValidadorRespostaSlm.validar(new SugestoesSlm(List.of()), Set.of(1L), List.of())).isNotEmpty();
	}

}

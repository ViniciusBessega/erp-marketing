package erp_marketing.backend.slm;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.SugestoesSlm;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm;
import erp_marketing.backend.slm.service.ValidadorRespostaSlm.RegrasBriefing;

/** Validação das respostas da SLM: o que faz uma resposta ser recusada e ir para a nova tentativa. */
class ValidadorRespostaSlmTest {

	private static final RegrasBriefing REGRAS = new RegrasBriefing(Set.of(1L, 2L), Set.of(2L), Map.of(), "INSTAGRAM", "FEED",
			List.of("barato"));

	private static BriefingSlm briefing(Long produto, String mensagem, String rede) {
		return new BriefingSlm(produto, "Mulheres de 25 a 34 anos", "Girar estoque", "Descontraído", mensagem,
				"Visite a loja na Rua X, 100", rede, "FEED", "Foto do produto em mesa clara", "Vendeu 30 unidades",
				"", "Novidade na vitrine");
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
	void letreiroVazioOuCompridoEhRecusado() {
		BriefingSlm b = briefing(1L, "Conheça a novidade", "INSTAGRAM");
		BriefingSlm semLetreiro = new BriefingSlm(1L, b.publico(), b.objetivo(), b.tomVoz(), b.mensagemPrincipal(),
				b.chamadaParaAcao(), b.redeSocial(), b.formato(), b.promptImagem(), b.justificativa(), "", " ");
		BriefingSlm comprido = new BriefingSlm(1L, b.publico(), b.objetivo(), b.tomVoz(), b.mensagemPrincipal(),
				b.chamadaParaAcao(), b.redeSocial(), b.formato(), b.promptImagem(), b.justificativa(), "",
				"Venha conhecer agora mesmo a nossa nova coleção de vestidos de verão");
		BriefingSlm comPromocao = new BriefingSlm(2L, b.publico(), b.objetivo(), b.tomVoz(), b.mensagemPrincipal(),
				b.chamadaParaAcao(), b.redeSocial(), b.formato(), b.promptImagem(), b.justificativa(), "",
				"Desconto imperdível");

		assertThat(ValidadorRespostaSlm.validar(semLetreiro, REGRAS)).anyMatch(p -> p.contains("tituloImagem"));
		assertThat(ValidadorRespostaSlm.validar(comprido, REGRAS)).anyMatch(p -> p.contains("de 2 a 6 palavras"));
		// RN12 vale também para o letreiro: o produto 2 está sem promoção vigente
		assertThat(ValidadorRespostaSlm.validar(comPromocao, REGRAS)).anyMatch(p -> p.contains("promoção"));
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
	void descontoForaDoPeriodoEhRecusado() {
		// Caso real: "ganhe 10% de desconto" num produto sem promoção (o produto 2)
		for (String mensagem : List.of("Compre agora e ganhe 10% de desconto!", "Só hoje 15% OFF", "Use o cupom GAMER")) {
			assertThat(ValidadorRespostaSlm.validar(briefing(2L, mensagem, "INSTAGRAM"), REGRAS))
					.as(mensagem).anyMatch(p -> p.contains("desconto"));
		}
		// Com promoção vigente (produto 1), pode
		assertThat(ValidadorRespostaSlm.validar(briefing(1L, "Ganhe 10% de desconto!", "INSTAGRAM"), REGRAS)).isEmpty();
		// "off" só conta como palavra inteira
		assertThat(ValidadorRespostaSlm.validar(briefing(2L, "Funciona mesmo offline", "INSTAGRAM"), REGRAS)).isEmpty();
	}

	@Test
	void espacoParaPreencherEhRecusado() {
		// Caso real: "➡️ [Link da Loja]" em vez do nome da plataforma
		for (String mensagem : List.of("Compre já ➡️ [Link da Loja]", "Visite-nos em {endereço}")) {
			assertThat(ValidadorRespostaSlm.validar(briefing(1L, mensagem, "INSTAGRAM"), REGRAS))
					.as(mensagem).anyMatch(p -> p.contains("espaço para preencher"));
		}
		assertThat(ValidadorRespostaSlm.validar(briefing(1L, "Compre já na Shopee", "INSTAGRAM"), REGRAS)).isEmpty();
	}

	@Test
	void mensagemQueNaoFalaDoProdutoEhRecusada() {
		RegrasBriefing regras = new RegrasBriefing(Set.of(59L), Set.of(), Map.of(59L, "Adaptador USB-C para HDMI"),
				"INSTAGRAM", "FEED", List.of());
		// Caso real: o gemma3:1b chamou o adaptador de headset
		assertThat(ValidadorRespostaSlm.validar(
				briefing(59L, "Compre o headset gamer com conforto para home office!", "INSTAGRAM"), regras))
				.anyMatch(p -> p.contains("Adaptador USB-C para HDMI"));
		// Nome inteiro, abreviado ou com outra caixa: aceito ("para" não conta como palavra do nome)
		for (String mensagem : List.of("Conheça o Adaptador USB-C para HDMI!", "Leve seu ADAPTADOR usb-c hoje",
				"Adaptador HDMI para o seu notebook")) {
			assertThat(ValidadorRespostaSlm.validar(briefing(59L, mensagem, "INSTAGRAM"), regras)).as(mensagem)
					.isEmpty();
		}
		// Só uma palavra do nome, e genérica: recusado
		assertThat(ValidadorRespostaSlm.validar(briefing(59L, "O melhor HDMI da cidade", "INSTAGRAM"), regras))
				.isNotEmpty();
		// Acentos não importam; nome de uma palavra só precisa dela
		RegrasBriefing umaPalavra = new RegrasBriefing(Set.of(7L), Set.of(), Map.of(7L, "Monitor"), "INSTAGRAM",
				"FEED", List.of());
		assertThat(ValidadorRespostaSlm.validar(briefing(7L, "Um MONITOR para jogar", "INSTAGRAM"), umaPalavra))
				.isEmpty();
		RegrasBriefing comAcento = new RegrasBriefing(Set.of(8L), Set.of(), Map.of(8L, "Memória RAM DDR4 8GB"),
				"INSTAGRAM", "FEED", List.of());
		assertThat(ValidadorRespostaSlm.validar(briefing(8L, "Mais memoria ram no seu PC", "INSTAGRAM"), comAcento))
				.isEmpty();
	}

	@Test
	void idDoProdutoNoTextoEhRecusado() {
		// Caso real: o modelo escreveu "com o modelo 59" em vez de só o nome do produto
		RegrasBriefing regras = new RegrasBriefing(Set.of(59L), Set.of(), Map.of(), "INSTAGRAM", "FEED", List.of());
		for (String mensagem : List.of("Descubra o Adaptador USB-C com o modelo 59!", "Leve o produto 59",
				"Adaptador (id 59) em estoque", "Adaptador #59", "Código 59 disponível")) {
			assertThat(ValidadorRespostaSlm.validar(briefing(59L, mensagem, "INSTAGRAM"), regras))
					.as(mensagem).anyMatch(p -> p.contains("id 59"));
		}
		// Outros números no texto não são o id
		assertThat(ValidadorRespostaSlm.validar(briefing(59L, "Já são 59 vendas e 590 clientes felizes", "INSTAGRAM"),
				regras)).isEmpty();
		// Nas sugestões também
		SugestoesSlm.Sugestao comId = new SugestoesSlm.Sugestao(1L, "Adultos", "Vender o produto 1", "Dados");
		assertThat(ValidadorRespostaSlm.validar(new SugestoesSlm(List.of(comId)), Set.of(1L), List.of()))
				.anyMatch(p -> p.contains("id 1"));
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

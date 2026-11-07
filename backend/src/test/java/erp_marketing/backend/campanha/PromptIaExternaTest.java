package erp_marketing.backend.campanha;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.campanha.service.PromptIaExterna;
import erp_marketing.backend.configuracao.entity.PosicaoLogo;
import erp_marketing.backend.empresa.entity.TomVoz;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.service.DadosSlm;

/** O texto enviado à IA externa (RF52) com as instruções fixas, RN02, RN11, RN12, RN20 e RN30. */
class PromptIaExternaTest {

	private static final BriefingSlm BRIEFING = new BriefingSlm(1L, "Mulheres de 25 a 40", "Girar o estoque",
			"Leve e próximo", "Conheça o vestido floral", "Venha experimentar", "INSTAGRAM", "FEED",
			"Vestido num cabide de madeira, luz natural", "Produto parado.", "", "Seu novo vestido favorito", null);
	private static final BriefingSlm BRIEFING_SEM_LETREIRO = new BriefingSlm(1L, "Mulheres de 25 a 40",
			"Girar o estoque", "Leve e próximo", "Conheça o vestido floral", "Venha experimentar", "INSTAGRAM", "FEED",
			"Vestido num cabide", "Produto parado.", "", null, null);
	private static final DadosSlm.Loja LOJA = new DadosSlm.Loja("Loja Centro", "MISTA",
			"Rua dos Andradas, 100 – Porto Alegre/RS", "Seg a sex, 9h às 18h", List.of("Shopee: https://shopee.com.br/x"));

	@Test
	void sempreLevaAsInstrucoesFixasDaImagem() {
		String prompt = PromptIaExterna.montar(dados().build());

		assertThat(prompt)
				.contains("Use exatamente o produto da foto, sem alterar forma, cor")
				.contains("exatamente este letreiro em português: \"Seu novo vestido favorito\"")
				.contains("Fora esse letreiro, não escreva nenhum outro texto")
				.contains("feed, proporção 4:5")
				.contains("Proporção 4:5")
				.contains("Cena: Vestido num cabide de madeira, luz natural")
				.contains("PRIMARIA #1E88E5")
				.contains("apenas com a legenda")
				.contains("português do Brasil")
				.contains("Nunca use estas palavras ou expressões: barato")
				.contains("Tom de voz: descontraído (sem gírias). Leve e próximo");
	}

	@Test
	void feedEh4Por5EStoriesEh9Por16() {
		String prompt = PromptIaExterna.montar(dados().formato(FormatoCampanha.STORIES).build());

		assertThat(PromptIaExterna.proporcao(FormatoCampanha.STORIES)).isEqualTo("9:16");
		assertThat(PromptIaExterna.proporcao(FormatoCampanha.FEED)).isEqualTo("4:5");
		assertThat(prompt).contains("stories, proporção 9:16").doesNotContain("4:5");
	}

	/** RN20: o logo original vai como imagem; a IA só encaixa e redimensiona, de preferência no canto configurado. */
	@Test
	void logoEhCompostoPelaIaSemAlterar() {
		String comLogo = PromptIaExterna.montar(dados().logo(true, false).posicao(PosicaoLogo.SUP_ESQ).build());

		assertThat(comLogo)
				.contains("imagens marcadas pelo nome: [FOTO DO PRODUTO], [LOGO DA EMPRESA].")
				.contains("logo da imagem [LOGO DA EMPRESA], copiado exatamente como ele é")
				.contains("Não redesenhe, não recolora, não distorça")
				.contains("apenas reduza o tamanho se precisar")
				.contains("De preferência no canto superior esquerdo, mas use outro canto se ali ficar melhor")
				.contains("nunca sobre o produto ou o letreiro")
				.contains("o produto, o letreiro e o logo tenham cada um o seu espaço")
				.doesNotContain("VERSÃO ALTERNATIVA");

		String semLogo = PromptIaExterna.montar(dados().build());
		assertThat(semLogo).contains("Não desenhe nem invente logotipo").doesNotContain("[LOGO DA EMPRESA]");
	}

	@Test
	void logoAlternativoDeixaAIaEscolherOContraste() {
		String prompt = PromptIaExterna.montar(dados().logo(true, true).build());

		assertThat(prompt)
				.contains("[FOTO DO PRODUTO], [LOGO DA EMPRESA] e [LOGO DA EMPRESA, VERSÃO ALTERNATIVA]")
				.contains("use só uma das duas versões, a que tiver mais contraste");
	}

	/** RN22: a data comemorativa calculada pelo ERP vira o tema da imagem e da legenda. */
	@Test
	void dataComemorativaViraOTemaDaImagemEDaLegenda() {
		String natal = PromptIaExterna.montar(dados().data("Natal").build());
		String semData = PromptIaExterna.montar(dados().build());

		assertThat(natal).contains("Tema: campanha de Natal. Inclua no cenário elementos visuais típicos dessa comemoração")
				.contains("A campanha é de Natal: a legenda fala da data");
		assertThat(semData).doesNotContain("Tema: campanha de", "A campanha é de");
	}

	@Test
	void chamadaParaAcaoSegueOCanal() {
		String balcao = PromptIaExterna.montar(dados().canal(CanalAlvo.BALCAO).build());
		String online = PromptIaExterna.montar(dados().canal(CanalAlvo.ONLINE).build());
		String ambos = PromptIaExterna.montar(dados().canal(CanalAlvo.AMBOS).build());

		assertThat(balcao).contains("visitar a loja física", "Rua dos Andradas, 100", "Seg a sex, 9h às 18h")
				.doesNotContain("shopee.com.br");
		assertThat(online).contains("compra online em Shopee: https://shopee.com.br/x",
				"Nunca sugira ir à loja física").doesNotContain("Rua dos Andradas");
		assertThat(ambos).contains("Mencione as duas opções", "Rua dos Andradas", "shopee.com.br");
	}

	/** RN12: a etiqueta de oferta só aparece em promoção, com o percentual, os preços e o período exatos. */
	@Test
	void promocaoVigentePedeAEtiquetaComOsTextosExatos() {
		String semPromocao = PromptIaExterna.montar(dados().build());
		String comPromocao = PromptIaExterna.montar(dados().promocao("79.90", null).logo(true, false).build());

		assertThat(semPromocao).contains("NÃO está em promoção").doesNotContain("79,90", "etiqueta de oferta");
		assertThat(comPromocao).contains("Em promoção até 31/12/2026", "99,90", "79,90")
				.doesNotContain("NÃO está em promoção")
				.contains("crie na arte uma etiqueta de oferta")
				.contains("\"-20%\"", "\"OFERTA\"", "99,90\", menor e riscado", "79,90\", o maior texto")
				.contains("\"Válido até 31/12\"")
				.contains("Fora esse letreiro e a etiqueta de oferta, não escreva nenhum outro texto")
				.contains("e não toca o letreiro nem o logo")
				.contains("nunca sobre o produto, o letreiro ou a etiqueta de oferta");
	}

	@Test
	void promocaoAgendadaEhAnunciadaComAsDatas() {
		String prompt = PromptIaExterna.montar(dados().promocao("79.90", LocalDate.of(2026, 12, 1)).build());

		assertThat(prompt)
				.contains("Promoção agendada, de 01/12/2026 a 31/12/2026", "79,90", "diga sempre a data de início")
				.contains("\"De 01/12 a 31/12\"")
				.doesNotContain("Em promoção até", "NÃO está em promoção", "Válido até");
	}

	@Test
	void produtoSemFotoPedeSoALegenda() {
		String prompt = PromptIaExterna.montar(dados().comImagem(false).logo(true, false).build());

		assertThat(prompt).contains("NÃO gere imagem, escreva só a legenda")
				.doesNotContain("[LOGO DA EMPRESA]", "etiqueta de oferta");
	}

	@Test
	void briefingSemLetreiroPedeImagemSemTexto() {
		String semLetreiro = PromptIaExterna.montar(dados().briefing(BRIEFING_SEM_LETREIRO).build());
		String semLetreiroEmOferta = PromptIaExterna.montar(dados().briefing(BRIEFING_SEM_LETREIRO)
				.promocao("79.90", null).build());

		assertThat(semLetreiro).contains("Não escreva nenhum texto na imagem").doesNotContain("letreiro");
		assertThat(semLetreiroEmOferta).contains("Fora a etiqueta de oferta, não escreva nenhum texto na imagem")
				.doesNotContain("letreiro");
	}

	private static Construtor dados() {
		return new Construtor();
	}

	/** Monta os Dados do prompt com valores padrão, trocando só o que cada teste precisa. */
	private static class Construtor {
		private CanalAlvo canal = CanalAlvo.BALCAO;
		private FormatoCampanha formato = FormatoCampanha.FEED;
		private PosicaoLogo posicao = PosicaoLogo.INF_DIR;
		private BigDecimal promocional;
		private LocalDate inicioAgendada;
		private boolean comImagem = true;
		private boolean comLogo;
		private boolean comLogoAlternativo;
		private BriefingSlm briefing = BRIEFING;
		private String dataComemorativa;

		Construtor canal(CanalAlvo canal) {
			this.canal = canal;
			return this;
		}

		Construtor formato(FormatoCampanha formato) {
			this.formato = formato;
			return this;
		}

		Construtor posicao(PosicaoLogo posicao) {
			this.posicao = posicao;
			return this;
		}

		Construtor promocao(String preco, LocalDate inicioAgendada) {
			this.promocional = new BigDecimal(preco);
			this.inicioAgendada = inicioAgendada;
			return this;
		}

		Construtor comImagem(boolean comImagem) {
			this.comImagem = comImagem;
			return this;
		}

		Construtor logo(boolean comLogo, boolean comLogoAlternativo) {
			this.comLogo = comLogo;
			this.comLogoAlternativo = comLogoAlternativo;
			return this;
		}

		Construtor data(String dataComemorativa) {
			this.dataComemorativa = dataComemorativa;
			return this;
		}

		Construtor briefing(BriefingSlm briefing) {
			this.briefing = briefing;
			return this;
		}

		PromptIaExterna.Dados build() {
			return new PromptIaExterna.Dados("Loja Exemplo", "Moda que abraça", TomVoz.DESCONTRAIDO, "sem gírias",
					List.of("PRIMARIA #1E88E5", "DESTAQUE #FFC107"), "Vestido floral", "Algodão, tamanhos P a G",
					new BigDecimal("99.90"), promocional, promocional == null ? null : LocalDate.of(2026, 12, 31),
					canal, LOJA, RedeSocialCampanha.INSTAGRAM, formato, posicao, List.of("barato"), briefing, comImagem,
					inicioAgendada, comLogo, comLogoAlternativo, dataComemorativa);
		}
	}

}

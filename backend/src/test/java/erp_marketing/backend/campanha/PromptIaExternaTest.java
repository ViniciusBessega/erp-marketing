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

/** O texto enviado à IA externa (RF52) com as instruções fixas, RN02, RN11, RN12 e RN30. */
class PromptIaExternaTest {

	private static final BriefingSlm BRIEFING = new BriefingSlm(1L, "Mulheres de 25 a 40", "Girar o estoque",
			"Leve e próximo", "Conheça o vestido floral", "Venha experimentar", "INSTAGRAM", "FEED",
			"Vestido num cabide de madeira, luz natural", "Produto parado.", "", "Seu novo vestido favorito", null);
	private static final DadosSlm.Loja LOJA = new DadosSlm.Loja("Loja Centro", "MISTA",
			"Rua dos Andradas, 100 – Porto Alegre/RS", "Seg a sex, 9h às 18h", List.of("Shopee: https://shopee.com.br/x"));

	@Test
	void sempreLevaAsInstrucoesFixasDaImagem() {
		String prompt = PromptIaExterna.montar(dados(CanalAlvo.BALCAO, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, null, true));

		assertThat(prompt)
				.contains("Use exatamente o produto da foto, sem alterar forma, cor")
				.contains("exatamente este letreiro em português: \"Seu novo vestido favorito\"")
				.contains("Fora esse letreiro, não escreva nenhum outro texto")
				.contains("longe do canto inferior direito")
				.contains("Não desenhe logotipo. Deixe o canto inferior direito livre")
				.contains("Proporção 1:1")
				.contains("Cena: Vestido num cabide de madeira, luz natural")
				.contains("PRIMARIA #1E88E5")
				.contains("apenas com a legenda")
				.contains("português do Brasil")
				.contains("Nunca use estas palavras ou expressões: barato")
				.contains("Tom de voz: descontraído (sem gírias). Leve e próximo");
	}

	@Test
	void storiesPede9Por16EOCantoSegueAConfiguracao() {
		String prompt = PromptIaExterna.montar(dados(CanalAlvo.BALCAO, FormatoCampanha.STORIES, PosicaoLogo.SUP_ESQ, null, true));

		assertThat(PromptIaExterna.proporcao(FormatoCampanha.STORIES)).isEqualTo("9:16");
		assertThat(PromptIaExterna.proporcao(FormatoCampanha.FEED)).isEqualTo("1:1");
		assertThat(prompt).contains("stories, proporção 9:16").contains("canto superior esquerdo livre");
	}

	@Test
	void chamadaParaAcaoSegueOCanal() {
		String balcao = PromptIaExterna.montar(dados(CanalAlvo.BALCAO, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, null, true));
		String online = PromptIaExterna.montar(dados(CanalAlvo.ONLINE, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, null, true));
		String ambos = PromptIaExterna.montar(dados(CanalAlvo.AMBOS, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, null, true));

		assertThat(balcao).contains("visitar a loja física", "Rua dos Andradas, 100", "Seg a sex, 9h às 18h")
				.doesNotContain("shopee.com.br");
		assertThat(online).contains("compra online em Shopee: https://shopee.com.br/x",
				"Nunca sugira ir à loja física").doesNotContain("Rua dos Andradas");
		assertThat(ambos).contains("Mencione as duas opções", "Rua dos Andradas", "shopee.com.br");
	}

	@Test
	void promocaoSoApareceQuandoEstaVigente() {
		String semPromocao = PromptIaExterna.montar(dados(CanalAlvo.BALCAO, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, null, true));
		String comPromocao = PromptIaExterna.montar(dados(CanalAlvo.BALCAO, FormatoCampanha.FEED, PosicaoLogo.INF_DIR,
				new BigDecimal("79.90"), true));

		assertThat(semPromocao).contains("NÃO está em promoção").doesNotContain("79,90");
		assertThat(comPromocao).contains("Em promoção até 31/12/2026", "99,90", "79,90")
				.doesNotContain("NÃO está em promoção");
		// A etiqueta de oferta é do sistema: a IA deixa o canto oposto ao logo livre e não escreve preço
		assertThat(comPromocao).contains("etiqueta de preço no canto inferior esquerdo");
		assertThat(semPromocao).doesNotContain("etiqueta de preço");
	}

	@Test
	void promocaoAgendadaEhAnunciadaComAsDatas() {
		PromptIaExterna.Dados vigente = dados(CanalAlvo.BALCAO, FormatoCampanha.FEED, PosicaoLogo.INF_DIR,
				new BigDecimal("79.90"), true);
		// Mesma promoção, mas começando em 01/12/2026 (ainda não começou)
		PromptIaExterna.Dados agendada = new PromptIaExterna.Dados(vigente.empresaNome(), vigente.slogan(),
				vigente.tomVoz(), vigente.tomVozDescricao(), vigente.cores(), vigente.produtoNome(),
				vigente.produtoDescricao(), vigente.preco(), vigente.precoPromocional(), vigente.promocaoFim(),
				vigente.canal(), vigente.loja(), vigente.rede(), vigente.formato(), vigente.posicaoLogo(),
				vigente.termosProibidos(), vigente.briefing(), true, LocalDate.of(2026, 12, 1));

		assertThat(PromptIaExterna.montar(agendada))
				.contains("Promoção agendada, de 01/12/2026 a 31/12/2026", "79,90", "diga sempre a data de início")
				.doesNotContain("Em promoção até", "NÃO está em promoção");
	}

	@Test
	void produtoSemFotoPedeSoALegenda() {
		String prompt = PromptIaExterna.montar(dados(CanalAlvo.BALCAO, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, null, false));

		assertThat(prompt).contains("NÃO gere imagem, escreva só a legenda").doesNotContain("Não desenhe logotipo");
	}

	@Test
	void briefingSemLetreiroPedeImagemSemTexto() {
		PromptIaExterna.Dados comLetreiro = dados(CanalAlvo.BALCAO, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, null, true);
		// Briefings anteriores ao letreiro não têm o campo
		PromptIaExterna.Dados semLetreiro = new PromptIaExterna.Dados(comLetreiro.empresaNome(), comLetreiro.slogan(),
				comLetreiro.tomVoz(), comLetreiro.tomVozDescricao(), comLetreiro.cores(), comLetreiro.produtoNome(),
				comLetreiro.produtoDescricao(), comLetreiro.preco(), null, null, CanalAlvo.BALCAO, LOJA,
				RedeSocialCampanha.INSTAGRAM, FormatoCampanha.FEED, PosicaoLogo.INF_DIR, List.of(),
				new BriefingSlm(1L, "Mulheres de 25 a 40", "Girar o estoque", "Leve e próximo", "Conheça o vestido floral",
						"Venha experimentar", "INSTAGRAM", "FEED", "Vestido num cabide", "Produto parado.", "", null, null),
				true);

		assertThat(PromptIaExterna.montar(semLetreiro)).contains("Não escreva nenhum texto na imagem")
				.doesNotContain("letreiro");
	}

	private static PromptIaExterna.Dados dados(CanalAlvo canal, FormatoCampanha formato, PosicaoLogo posicao,
			BigDecimal promocional, boolean comImagem) {
		return new PromptIaExterna.Dados("Loja Exemplo", "Moda que abraça", TomVoz.DESCONTRAIDO, "sem gírias",
				List.of("PRIMARIA #1E88E5", "DESTAQUE #FFC107"), "Vestido floral", "Algodão, tamanhos P a G",
				new BigDecimal("99.90"), promocional, promocional == null ? null : LocalDate.of(2026, 12, 31), canal,
				LOJA, RedeSocialCampanha.INSTAGRAM, formato, posicao, List.of("barato"), BRIEFING, comImagem);
	}

}

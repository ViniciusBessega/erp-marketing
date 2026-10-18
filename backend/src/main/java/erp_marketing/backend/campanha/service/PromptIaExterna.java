package erp_marketing.backend.campanha.service;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.configuracao.entity.PosicaoLogo;
import erp_marketing.backend.empresa.entity.TomVoz;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.service.DadosSlm;

/**
 * Monta o texto que vai para a IA externa (RF52) a partir do briefing da SLM. Só entram dados da empresa, da
 * marca, da loja e do produto (RN13). O texto inteiro fica gravado em campanha_geracao.prompt_enviado.
 * <p>
 * As instruções fixas valem para qualquer provedor: produto exatamente como na foto, na imagem só o letreiro
 * do briefing (tituloImagem, já conferido contra os termos proibidos e a RN12),
 * canto livre para o logo que o sistema aplica depois (RN20) e legenda só em português, com a chamada para ação
 * do canal (RN02) e sem promoção fora do período (RN12).
 */
public final class PromptIaExterna {

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private PromptIaExterna() {
	}

	/**
	 * Tudo o que o prompt usa.
	 *
	 * @param cores               cores da marca, ex.: "PRIMARIA #1E88E5"
	 * @param precoPromocional    preenchido só se a promoção vale hoje (RN12)
	 * @param promocaoFim         último dia da promoção vigente
	 * @param comImagem           o produto tem foto principal; sem ela, pede só a legenda (RN11)
	 */
	public record Dados(String empresaNome, String slogan, TomVoz tomVoz, String tomVozDescricao, List<String> cores,
			String produtoNome, String produtoDescricao, BigDecimal preco, BigDecimal precoPromocional,
			LocalDate promocaoFim, CanalAlvo canal, DadosSlm.Loja loja, RedeSocialCampanha rede,
			FormatoCampanha formato, PosicaoLogo posicaoLogo, List<String> termosProibidos, BriefingSlm briefing,
			boolean comImagem) {
	}

	/** RN30: feed 1:1 e stories 9:16. */
	public static String proporcao(FormatoCampanha formato) {
		return formato == FormatoCampanha.STORIES ? "9:16" : "1:1";
	}

	public static String montar(Dados d) {
		BriefingSlm b = d.briefing();
		String rede = d.rede() == RedeSocialCampanha.INSTAGRAM ? "Instagram" : "Facebook";
		String formato = d.formato() == FormatoCampanha.STORIES ? "stories" : "feed";
		StringBuilder p = new StringBuilder();
		p.append("Você vai criar o conteúdo de um post de ").append(rede).append(" (").append(formato)
				.append(", proporção ").append(proporcao(d.formato())).append(") da empresa ")
				.append(d.empresaNome()).append(".\n\n");

		// ---------------------------------------------------------------- imagem
		if (d.comImagem()) {
			p.append("PARTE 1 — IMAGEM\n");
			p.append("Crie uma foto publicitária usando o produto da foto enviada junto com este texto.\n");
			p.append("Cena: ").append(b.promptImagem()).append('\n');
			p.append("Ideia central do post: ").append(b.mensagemPrincipal()).append('\n');
			p.append("Público: ").append(b.publico()).append('\n');
			if (!d.cores().isEmpty()) {
				p.append("Cores da marca (use no cenário e nos detalhes): ").append(String.join(", ", d.cores()))
						.append('\n');
			}
			p.append("Regras obrigatórias da imagem:\n");
			p.append("- Use exatamente o produto da foto, sem alterar forma, cor, proporções, rótulos ou detalhes.\n");
			String titulo = b.tituloImagem() == null ? "" : b.tituloImagem().strip();
			if (titulo.isEmpty()) {
				p.append("- Não escreva nenhum texto na imagem: nada de letras, números, preços, slogans ou marca d'água.\n");
			} else {
				p.append("- Escreva na imagem, em destaque, exatamente este letreiro em português: \"").append(titulo)
						.append("\". Copie as letras e os acentos exatamente, sem trocar, acrescentar ou traduzir "
								+ "palavras.\n");
				p.append("- O letreiro deve chamar a atenção, como nos posts de anúncio: letras grandes, modernas e "
						+ "legíveis, com bom contraste com o fundo, sem cobrir o produto e longe do ")
						.append(canto(d.posicaoLogo())).append(".\n");
				p.append("- Fora esse letreiro, não escreva nenhum outro texto: nada de preços, números, slogans, "
						+ "hashtags ou marca d'água.\n");
			}
			p.append("- Não desenhe logotipo. Deixe o ").append(canto(d.posicaoLogo()))
					.append(" livre, sem nada importante, porque o logo da empresa será aplicado ali depois.\n");
			p.append("- Proporção ").append(proporcao(d.formato())).append(".\n\n");
		} else {
			p.append("O produto não tem foto cadastrada: NÃO gere imagem, escreva só a legenda.\n\n");
		}

		// ---------------------------------------------------------------- legenda
		p.append(d.comImagem() ? "PARTE 2 — LEGENDA\n" : "LEGENDA\n");
		p.append("Escreva a legenda do post em português do Brasil.\n");
		if (d.slogan() != null && !d.slogan().isBlank()) {
			p.append("- Slogan da empresa: ").append(d.slogan()).append('\n');
		}
		p.append("- Tom de voz: ").append(tom(d.tomVoz(), d.tomVozDescricao())).append(". ").append(b.tomVoz())
				.append('\n');
		p.append("- Produto: ").append(d.produtoNome());
		if (d.produtoDescricao() != null && !d.produtoDescricao().isBlank()) {
			p.append(" — ").append(d.produtoDescricao());
		}
		p.append('\n');
		if (d.precoPromocional() != null) {
			p.append("- Em promoção até ").append(DATA.format(d.promocaoFim())).append(": de ")
					.append(reais(d.preco())).append(" por ").append(reais(d.precoPromocional())).append(".\n");
		} else {
			p.append("- Preço: ").append(reais(d.preco()))
					.append(". O produto NÃO está em promoção: não fale em promoção, desconto, oferta ou cupom.\n");
		}
		p.append("- Público: ").append(b.publico()).append('\n');
		p.append("- Objetivo: ").append(b.objetivo()).append('\n');
		p.append("- Mensagem principal: ").append(b.mensagemPrincipal()).append('\n');
		if (d.comImagem() && b.tituloImagem() != null && !b.tituloImagem().isBlank()) {
			p.append("- A imagem traz o letreiro \"").append(b.tituloImagem().strip())
					.append("\": a legenda continua essa ideia, sem começar repetindo o letreiro.\n");
		}
		p.append("- Chamada para ação: ").append(b.chamadaParaAcao()).append(' ').append(regraCanal(d)).append('\n');
		if (!d.termosProibidos().isEmpty()) {
			p.append("- Nunca use estas palavras ou expressões: ").append(String.join(", ", d.termosProibidos()))
					.append(".\n");
		}
		p.append("- No máximo 2.200 caracteres. Pode usar emojis com moderação e até 5 hashtags no fim.\n\n");
		p.append("Responda no texto apenas com a legenda pronta para publicar, sem título, aspas, explicações ou "
				+ "comentários sobre a imagem.");
		return p.toString();
	}

	/** RN02: balcão convida à loja com o endereço; online leva à plataforma e nunca à loja física; ambos, os dois. */
	static String regraCanal(Dados d) {
		DadosSlm.Loja loja = d.loja();
		String fisica = "Convide a visitar a loja física e informe o endereço: " + loja.endereco()
				+ (loja.horario() != null ? " (horário: " + loja.horario() + ")" : "") + ".";
		String online = "Direcione para a compra online em " + String.join("; ", loja.plataformasOnline()) + ".";
		return switch (d.canal()) {
			case BALCAO -> fisica + " Não fale em compra pela internet.";
			case ONLINE -> online + " Nunca sugira ir à loja física.";
			case AMBOS -> "Mencione as duas opções. " + fisica + " " + online;
		};
	}

	static String canto(PosicaoLogo posicao) {
		return switch (posicao) {
			case SUP_ESQ -> "canto superior esquerdo";
			case SUP_DIR -> "canto superior direito";
			case INF_ESQ -> "canto inferior esquerdo";
			case INF_DIR -> "canto inferior direito";
		};
	}

	private static String tom(TomVoz tomVoz, String descricao) {
		String base = tomVoz == null ? "adequado à marca" : switch (tomVoz) {
			case FORMAL -> "formal";
			case DESCONTRAIDO -> "descontraído";
			case JOVEM -> "jovem";
			case TECNICO -> "técnico";
		};
		return descricao == null || descricao.isBlank() ? base : base + " (" + descricao.strip() + ")";
	}

	private static String reais(BigDecimal valor) {
		return NumberFormat.getCurrencyInstance(Locale.of("pt", "BR")).format(valor);
	}

}

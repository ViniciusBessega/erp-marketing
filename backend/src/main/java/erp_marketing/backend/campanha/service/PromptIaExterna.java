package erp_marketing.backend.campanha.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.configuracao.entity.PosicaoLogo;
import erp_marketing.backend.empresa.entity.TomVoz;
import erp_marketing.backend.iaexterna.PedidoConteudo;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.service.DadosSlm;

/**
 * Monta o texto que vai para a IA externa (RF52) a partir do briefing da SLM. Só entram dados da empresa, da
 * marca, da loja e do produto (RN13). O texto inteiro fica gravado em campanha_geracao.prompt_enviado.
 * <p>
 * As instruções fixas valem para qualquer provedor: produto exatamente como na foto, logo da empresa composto na
 * arte exatamente como foi enviado, só redimensionado (RN20), na imagem só o letreiro do briefing (tituloImagem, já
 * conferido contra os termos proibidos e a RN12) e, em promoção, a etiqueta de oferta com os textos exatos montados
 * aqui; legenda só em português, com a chamada para ação do canal (RN02) e sem promoção fora do período (RN12).
 * <p>
 * O logo e a etiqueta são compostos pela IA, e não colados depois pelo sistema, para a arte reservar espaço para
 * eles: colados por cima, cobriam o produto ou o letreiro.
 */
public final class PromptIaExterna {

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
	private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

	private PromptIaExterna() {
	}

	/**
	 * Tudo o que o prompt usa.
	 *
	 * @param cores               cores da marca, ex.: "PRIMARIA #1E88E5"
	 * @param precoPromocional    preenchido se a promoção vale hoje ou se já está agendada (RN12)
	 * @param promocaoFim         último dia da promoção
	 * @param posicaoLogo         canto preferido para o logo (configuração); a IA pode usar outro se ficar melhor
	 * @param comImagem           o produto tem foto principal; sem ela, pede só a legenda (RN11)
	 * @param inicioAgendada      primeiro dia da promoção que ainda não começou; nulo se ela já vale hoje
	 * @param comLogo             o logo da empresa vai junto, como imagem
	 * @param comLogoAlternativo  a versão alternativa do logo também vai
	 * @param dataComemorativa    nome da data comemorativa da campanha (ex.: "Natal"); nulo se não for de data
	 */
	public record Dados(String empresaNome, String slogan, TomVoz tomVoz, String tomVozDescricao, List<String> cores,
			String produtoNome, String produtoDescricao, BigDecimal preco, BigDecimal precoPromocional,
			LocalDate promocaoFim, CanalAlvo canal, DadosSlm.Loja loja, RedeSocialCampanha rede,
			FormatoCampanha formato, PosicaoLogo posicaoLogo, List<String> termosProibidos, BriefingSlm briefing,
			boolean comImagem, LocalDate inicioAgendada, boolean comLogo, boolean comLogoAlternativo,
			String dataComemorativa) {
	}

	/** RN30: feed 4:5 (vertical, o padrão atual do Instagram e do Facebook) e stories 9:16. */
	public static String proporcao(FormatoCampanha formato) {
		return formato == FormatoCampanha.STORIES ? "9:16" : "4:5";
	}

	/** Desconto em % arredondado, ex.: de 129,90 por 99,90 → 23. */
	static int percentual(BigDecimal precoDe, BigDecimal precoPor) {
		return BigDecimal.ONE.subtract(precoPor.divide(precoDe, 4, RoundingMode.HALF_UP))
				.multiply(BigDecimal.valueOf(100)).setScale(0, RoundingMode.HALF_UP).intValue();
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
			p.append("Junto com este texto vão imagens marcadas pelo nome: [").append(PedidoConteudo.ROTULO_PRODUTO)
					.append(']');
			if (d.comLogo()) {
				p.append(", [").append(PedidoConteudo.ROTULO_LOGO).append(']');
			}
			if (d.comLogoAlternativo()) {
				p.append(" e [").append(PedidoConteudo.ROTULO_LOGO_ALTERNATIVO).append(']');
			}
			p.append(".\n");
			String titulo = b.tituloImagem() == null ? "" : b.tituloImagem().strip();
			boolean emOferta = d.precoPromocional() != null;
			// As peças que dividem a arte com o produto: cada uma no seu espaço, sem cobrir as outras
			List<String> pecas = new ArrayList<>();
			if (!titulo.isEmpty()) {
				pecas.add("o letreiro");
			}
			if (d.comLogo()) {
				pecas.add("o logo");
			}
			if (emOferta) {
				pecas.add("a etiqueta de oferta");
			}
			p.append("Crie um post publicitário profissional usando o produto da [").append(PedidoConteudo.ROTULO_PRODUTO)
					.append("].");
			if (!pecas.isEmpty()) {
				p.append(" Planeje a composição para que o produto, ").append(lista(pecas, "e"))
						.append(" tenham cada um o seu espaço, sem nada cobrindo nada.");
			}
			p.append('\n');
			p.append("Cena: ").append(b.promptImagem()).append('\n');
			if (temData(d)) {
				// A data vem do ERP (RN22), e não só do briefing: um modelo pequeno às vezes esquece o tema
				p.append("Tema: campanha de ").append(d.dataComemorativa().strip()).append(". Inclua no cenário "
						+ "elementos visuais típicos dessa comemoração (decoração, objetos, cores e clima da data), "
						+ "combinados com as cores da marca, sem esconder nem cobrir o produto.\n");
			}
			p.append("Ideia central do post: ").append(b.mensagemPrincipal()).append('\n');
			p.append("Público: ").append(b.publico()).append('\n');
			if (!d.cores().isEmpty()) {
				p.append("Cores da marca (use no cenário e nos detalhes): ").append(String.join(", ", d.cores()))
						.append('\n');
			}
			p.append("Regras obrigatórias da imagem:\n");
			p.append("- Use exatamente o produto da foto, sem alterar forma, cor, proporções, rótulos ou detalhes.\n");
			if (titulo.isEmpty()) {
				p.append(emOferta ? "- Fora a etiqueta de oferta, não escreva nenhum texto na imagem"
						: "- Não escreva nenhum texto na imagem")
						.append(": nada de letras, números, preços, slogans ou marca d'água.\n");
			} else {
				p.append("- Escreva na imagem, em destaque, exatamente este letreiro em português: \"").append(titulo)
						.append("\". Copie as letras e os acentos exatamente, sem trocar, acrescentar ou traduzir "
								+ "palavras.\n");
				// Direção de arte: sem isso a IA costuma só "colar" o texto solto sobre a cena
				p.append("- O letreiro é uma peça gráfica de anúncio, não um texto solto sobre a foto: tipografia "
						+ "display bem grossa, com a palavra mais forte em destaque (maior ou em outra cor), dentro de "
						+ "uma faixa, etiqueta ou caixa com as cores da marca, com contorno ou sombra que o separe do "
						+ "fundo. Pode ter um detalhe gráfico simples (sublinhado, brilho, seta, recorte inclinado) "
						+ "que combine com o tom do post. Composição de post profissional de Instagram.\n");
				p.append("- Coloque o letreiro no terço de cima da imagem, legível no celular, sem cobrir o produto.\n");
				p.append("- Fora esse letreiro").append(emOferta ? " e a etiqueta de oferta" : "")
						.append(", não escreva nenhum outro texto: nada de preços, números, slogans, hashtags ou "
								+ "marca d'água.\n");
			}
			if (d.comLogo()) {
				// RN20: o logo é o original da empresa; a IA só encaixa e redimensiona
				p.append("- Coloque na arte o logo da imagem [").append(PedidoConteudo.ROTULO_LOGO)
						.append("], copiado exatamente como ele é: mesmas formas, letras, cores e proporções. Não "
								+ "redesenhe, não recolora, não distorça, não corte e não acrescente efeitos, moldura "
								+ "ou fundo; apenas reduza o tamanho se precisar. Tamanho discreto e legível, cerca "
								+ "de 15% a 20% da largura da imagem.\n");
				List<String> evitar = new ArrayList<>(List.of("o produto"));
				pecas.stream().filter(peca -> !peca.equals("o logo")).forEach(evitar::add);
				p.append("- De preferência no ").append(canto(d.posicaoLogo())).append(", mas use outro canto se "
						+ "ali ficar melhor. O logo fica sobre uma área limpa e com contraste, nunca sobre ")
						.append(lista(evitar, "ou")).append(".\n");
				if (d.comLogoAlternativo()) {
					p.append("- [").append(PedidoConteudo.ROTULO_LOGO_ALTERNATIVO).append("] é o mesmo logo em "
							+ "outra cor: use só uma das duas versões, a que tiver mais contraste com o fundo onde o "
							+ "logo ficar, com as mesmas regras.\n");
				}
			} else {
				p.append("- Não desenhe nem invente logotipo, marca ou nome de empresa na imagem.\n");
			}
			if (emOferta) {
				etiquetaOferta(p, d, !titulo.isEmpty());
			}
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
		if (d.precoPromocional() != null && d.inicioAgendada() != null) {
			// RN12, promoção agendada: pode ser anunciada antes de começar, sempre com as datas
			p.append("- Promoção agendada, de ").append(DATA.format(d.inicioAgendada())).append(" a ")
					.append(DATA.format(d.promocaoFim())).append(": de ").append(reais(d.preco())).append(" por ")
					.append(reais(d.precoPromocional())).append(". Ela ainda não começou: ao anunciar a promoção, "
							+ "diga sempre a data de início e a de fim. Até lá o preço é ")
					.append(reais(d.preco())).append(".\n");
		} else if (d.precoPromocional() != null) {
			p.append("- Em promoção até ").append(DATA.format(d.promocaoFim())).append(": de ")
					.append(reais(d.preco())).append(" por ").append(reais(d.precoPromocional())).append(".\n");
		} else {
			p.append("- Preço: ").append(reais(d.preco()))
					.append(". O produto NÃO está em promoção: não fale em promoção, desconto, oferta ou cupom.\n");
		}
		p.append("- Público: ").append(b.publico()).append('\n');
		p.append("- Objetivo: ").append(b.objetivo()).append('\n');
		p.append("- Mensagem principal: ").append(b.mensagemPrincipal()).append('\n');
		if (temData(d)) {
			p.append("- A campanha é de ").append(d.dataComemorativa().strip())
					.append(": a legenda fala da data e liga o produto a ela.\n");
		}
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

	/**
	 * A etiqueta de oferta, no estilo das promoções de redes sociais e varejo de hoje. Os textos (percentual,
	 * preços e período) são montados aqui, exatos (RN12): a IA só os diagrama.
	 */
	static void etiquetaOferta(StringBuilder p, Dados d, boolean comLetreiro) {
		String periodo = d.inicioAgendada() != null
				? "De " + DIA_MES.format(d.inicioAgendada()) + " a " + DIA_MES.format(d.promocaoFim())
				: "Válido até " + DIA_MES.format(d.promocaoFim());
		p.append("- O produto está em oferta: crie na arte uma etiqueta de oferta, como as das promoções atuais de "
				+ "Instagram e varejo: um selo ou adesivo com cantos arredondados (ou um recorte inclinado), nas cores "
				+ "da marca com uma cor de destaque vibrante, tipografia display bem grossa, leve sombra para "
				+ "descolar do fundo. Ela traz exatamente estes textos, sem mudar nenhum número, letra ou "
				+ "pontuação:\n");
		p.append("  • selo redondo de destaque: \"-").append(percentual(d.preco(), d.precoPromocional()))
				.append("%\"\n");
		p.append("  • \"OFERTA\"\n");
		p.append("  • \"De ").append(reais(d.preco())).append("\", menor e riscado\n");
		p.append("  • \"Por ").append(reais(d.precoPromocional())).append("\", o maior texto da etiqueta, com o "
				+ "\"R$\" e os centavos menores, como nos anúncios de varejo\n");
		p.append("  • \"").append(periodo).append("\", pequeno, no rodapé da etiqueta\n");
		List<String> evitar = new ArrayList<>();
		if (comLetreiro) {
			evitar.add("o letreiro");
		}
		if (d.comLogo()) {
			evitar.add("o logo");
		}
		p.append("- A etiqueta fica num canto de baixo ou na lateral, perto do produto mas sem cobri-lo");
		if (!evitar.isEmpty()) {
			p.append(", e não toca ").append(lista(evitar, "nem"));
		}
		p.append(". Não repita preço ou percentual em outro lugar da imagem.\n");
	}

	private static boolean temData(Dados d) {
		return d.dataComemorativa() != null && !d.dataComemorativa().isBlank();
	}

	/** "a", "a e b", "a, b e c" (com o conectivo pedido). */
	private static String lista(List<String> itens, String conectivo) {
		if (itens.size() == 1) {
			return itens.getFirst();
		}
		return String.join(", ", itens.subList(0, itens.size() - 1)) + " " + conectivo + " " + itens.getLast();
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

package erp_marketing.backend.slm.service;

import java.util.List;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.slm.service.DadosSlm.Confianca;

/**
 * Textos dos prompts, em português. As regras de negócio que dependem do texto gerado (RN02, RN12, RN15, RN21,
 * RN23) são escritas aqui para o modelo; o ValidadorRespostaSlm confere depois o que dá para conferir.
 * O modelo base não tem fine-tuning (fase 2): tudo o que ele sabe da empresa vem destes textos e dos dados.
 */
public final class PromptsSlm {

	/** Separa as instruções do JSON com os dados na mensagem do usuário. */
	public static final String MARCADOR_DADOS = "DADOS (JSON):";

	/** Mensagem de sistema, igual em todos os envios. */
	public static final String INSTRUCOES = """
			Você é um especialista em marketing digital para pequenas e médias empresas brasileiras.
			Você recebe dados AGREGADOS de vendas de uma empresa (nunca dados pessoais de clientes) e responde \
			sempre em português do Brasil, somente com um JSON no formato pedido, sem nenhum texto fora do JSON.
			Baseie cada afirmação nos dados recebidos e cite números deles. Quando os dados não forem suficientes, \
			diga isso em vez de inventar números.""";

	private PromptsSlm() {
	}

	/** RF46: diagnóstico do negócio no primeiro contato com os dados. */
	public static String cargaInicial(String dadosJson) {
		return """
				Tarefa: este é o seu primeiro contato com os dados desta empresa. Faça um diagnóstico do negócio:
				- resumo: o que a empresa vende, para quem e como vão as vendas;
				- pontosFortes: produtos, categorias, lojas e canais que mais vendem;
				- sazonalidade: meses, dias da semana e horários fortes e fracos;
				- oportunidades: ideias de campanha que os dados sugerem;
				- alertas: pontos de atenção (ex.: poucas vendas identificadas, lojas ou canais fracos, \
				meses sem venda).
				Os percentuais em vendasIdentificadas dizem quanto do perfil de clientes é confiável: abaixo de \
				30%, avise que o perfil de gênero e idade representa poucas vendas.

				""" + MARCADOR_DADOS + "\n" + dadosJson;
	}

	/** RF48: até 3 sugestões de campanha para a loja. */
	public static String sugestoes(Confianca confianca, List<String> termosProibidos, String dadosJson) {
		return """
				Tarefa: sugira de 1 a 3 campanhas de marketing para a loja em "loja".
				Regras:
				1. produtoId: use somente ids da lista produtosCandidatos, sem repetir produto.
				2. Priorize produtos parados (parado = true): eles têm saldo e não vendem há muito tempo.
				3. publico e objetivo: baseados nos dados de vendas e de clientes.
				4. justificativa: explique com números dos dados por que essa campanha.
				5. %s
				6. %s
				7. Os percentuais em vendasIdentificadas dizem quanto do perfil de clientes é confiável: abaixo \
				de 30%%, dê menos peso a gênero e idade.

				""".formatted(regraTermos(termosProibidos), regraConfiancaSugestoes(confianca))
				+ MARCADOR_DADOS + "\n" + dadosJson;
	}

	/** RF49: o briefing de uma campanha. */
	public static String briefing(CanalAlvo canal, RedeSocialCampanha rede, FormatoCampanha formato,
			Long produtoEscolhido, Confianca confianca, boolean dataSemHistorico, String nomeData,
			List<String> termosProibidos, String dadosJson) {
		String regraProduto = produtoEscolhido != null
				? "produtoId: use exatamente o produto " + produtoEscolhido + ", que o usuário escolheu."
				: "produtoId: escolha UM produto da lista produtosCandidatos (só ids dessa lista). Prefira "
						+ "produtos parados (parado = true) quando fizer sentido para a campanha.";
		String regraData = nomeData == null ? ""
				: "\nA campanha é para a data comemorativa \"" + nomeData + "\": use dataComemorativa e as "
						+ "categorias que mais venderam nela no ano anterior.";
		return """
				Tarefa: crie o briefing de UMA campanha para %s, formato %s (imagem %s), canal-alvo %s.%s
				Regras:
				1. %s
				2. chamadaParaAcao: %s
				3. tomVoz: aplique o tom de voz da marca (empresa.tomVoz e empresa.tomVozDescricao).
				4. %s
				5. Só fale de promoção, desconto ou preço promocional se o produto escolhido tiver \
				precoPromocionalHoje. Se não tiver, não cite promoção nenhuma.
				6. promptImagem: descreva, em português, a imagem que uma IA de imagens deve criar a partir da \
				FOTO do produto, que será enviada junto: cenário, luz, composição e as cores da marca \
				(empresa.coresDaMarca), na proporção %s. Não peça logo nem texto escrito na imagem: o logo é \
				aplicado depois pelo sistema.
				7. publico: baseado nos dados de clientes. Os percentuais em vendasIdentificadas dizem quanto do \
				perfil é confiável: abaixo de 30%%, dê menos peso a gênero e idade e diga isso.
				8. justificativa: explique com números dos dados por que esse produto, público e objetivo.
				9. avisoDados: %s
				10. redeSocial deve ser "%s" e formato deve ser "%s".

				""".formatted(nomeRede(rede), formato.name().toLowerCase(), proporcao(formato), nomeCanal(canal),
				regraData, regraProduto, regraCanal(canal), regraTermos(termosProibidos), proporcao(formato),
				regraAviso(confianca, dataSemHistorico), rede.name(), formato.name())
				+ MARCADOR_DADOS + "\n" + dadosJson;
	}

	/** Acrescentado na nova tentativa, para o modelo corrigir o que foi recusado. */
	public static String correcao(String mensagemOriginal, List<String> problemas) {
		return mensagemOriginal + "\n\nATENÇÃO: sua resposta anterior foi recusada por estes motivos: "
				+ String.join("; ", problemas) + ". Responda de novo corrigindo isso.";
	}

	/** RN30: feed 1:1 e stories 9:16. */
	public static String proporcao(FormatoCampanha formato) {
		return formato == FormatoCampanha.FEED ? "1:1 (quadrada)" : "9:16 (vertical)";
	}

	/** RN02: a chamada para ação segue o canal-alvo. */
	private static String regraCanal(CanalAlvo canal) {
		return switch (canal) {
			case BALCAO -> "convide a visitar a loja física e informe o endereço (loja.endereco); o horário "
					+ "(loja.horario) pode ajudar. Não mande comprar pela internet.";
			case ONLINE -> "direcione para a compra online, citando a plataforma (loja.plataformasOnline). "
					+ "Nunca sugira ir à loja física.";
			case AMBOS -> "mencione as duas opções: visitar a loja física (loja.endereco) e comprar online "
					+ "(loja.plataformasOnline).";
		};
	}

	private static String regraTermos(List<String> termos) {
		return termos.isEmpty() ? "A marca não tem termos proibidos."
				: "Nunca use estes termos proibidos pela marca, em nenhum campo: " + String.join(", ", termos) + ".";
	}

	/** RN15 nas sugestões. */
	private static String regraConfiancaSugestoes(Confianca c) {
		return c.baixaConfianca()
				? "OBRIGATÓRIO: a loja tem só " + c.vendasNoPeriodo() + " vendas nos últimos 12 meses, abaixo do "
						+ "mínimo de " + c.minimoParaAnaliseConfiavel() + " para uma análise confiável. Comece cada "
						+ "justificativa avisando que a sugestão é pouco confiável por isso."
				: "Há vendas suficientes para uma análise confiável.";
	}

	/** RN15 e RN23 no briefing. */
	private static String regraAviso(Confianca c, boolean dataSemHistorico) {
		StringBuilder aviso = new StringBuilder();
		if (c.baixaConfianca()) {
			aviso.append("OBRIGATÓRIO: avise que a loja tem só ").append(c.vendasNoPeriodo())
					.append(" vendas nos últimos 12 meses, abaixo do mínimo de ")
					.append(c.minimoParaAnaliseConfiavel()).append(", e que a sugestão é pouco confiável. ");
		}
		if (dataSemHistorico) {
			aviso.append("OBRIGATÓRIO: avise que não há vendas da empresa na mesma data do ano anterior e que a "
					+ "campanha usa só o conhecimento geral de marketing. ");
		}
		return aviso.isEmpty() ? "deixe vazio (\"\")." : aviso.toString().strip();
	}

	private static String nomeRede(RedeSocialCampanha rede) {
		return rede == RedeSocialCampanha.INSTAGRAM ? "Instagram" : "Facebook";
	}

	private static String nomeCanal(CanalAlvo canal) {
		return switch (canal) {
			case BALCAO -> "balcão (loja física)";
			case ONLINE -> "online";
			case AMBOS -> "balcão e online";
		};
	}

}

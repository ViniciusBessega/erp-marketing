package erp_marketing.backend.slm.service;

import java.util.List;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import erp_marketing.backend.campanha.entity.FormatoCampanha;
import erp_marketing.backend.campanha.entity.RedeSocialCampanha;
import erp_marketing.backend.slm.dto.PropostaPromocao;
import erp_marketing.backend.slm.service.DadosSlm.Confianca;

/**
 * Textos dos prompts, em português. As regras de negócio que dependem do texto gerado (RN02, RN12, RN15, RN21,
 * RN23) são escritas aqui para o modelo; o ValidadorRespostaSlm confere depois o que dá para conferir.
 * O modelo base não tem fine-tuning (fase 2): tudo o que ele sabe da empresa vem destes textos e dos dados.
 */
public final class PromptsSlm {

	/** Separa as instruções do JSON com os dados na mensagem do usuário. */
	public static final String MARCADOR_DADOS = "DADOS (JSON):";

	/** Mensagem de sistema, igual em todos os envios (o Ollama reaproveita o trecho inicial igual). */
	public static final String INSTRUCOES = """
			Você é um especialista em marketing digital para pequenas e médias empresas brasileiras.
			Você recebe dados AGREGADOS de vendas de uma empresa (nunca dados pessoais de clientes) e responde \
			sempre em português do Brasil, somente com um JSON no formato pedido, sem nenhum texto fora do JSON.
			Baseie cada afirmação nos dados recebidos e cite números deles. Quando os dados não forem suficientes, \
			diga isso em vez de inventar números. Seja direto: textos curtos, sem repetir os dados.""";

	/**
	 * O id do produto serve só para o sistema saber qual produto o modelo escolheu (campo produtoId). Nos textos
	 * ele não significa nada para o cliente, e modelos pequenos tendem a copiá-lo ("o modelo 59").
	 */
	private static final String REGRA_NOME_PRODUTO = "Nos textos, chame o produto pelo nome "
			+ "(o nome dele na lista de candidatos). O id serve só para o campo produtoId: nunca escreva o id ou o número "
			+ "do produto em nenhum texto.";

	private PromptsSlm() {
	}

	/**
	 * A mensagem do usuário: primeiro os dados (JSON compacto, numa linha só) e depois a tarefa.
	 * Os dados vêm antes porque são a parte que se repete entre pedidos da mesma loja: o Ollama guarda o
	 * processamento do trecho inicial e, no pedido seguinte, só lê o que mudou (a tarefa e o fim dos dados).
	 */
	private static String mensagem(String dadosJson, String tarefa) {
		return MARCADOR_DADOS + "\n" + dadosJson + "\n\n" + tarefa;
	}

	/** RF46: diagnóstico do negócio no primeiro contato com os dados. */
	public static String cargaInicial(String dadosJson) {
		return mensagem(dadosJson, """
				Tarefa: este é o seu primeiro contato com os dados desta empresa. Faça um diagnóstico do negócio:
				- resumo: o que a empresa vende, para quem e como vão as vendas (até 4 frases);
				- pontosFortes: produtos, categorias, lojas e canais que mais vendem;
				- sazonalidade: meses, dias da semana e horários fortes e fracos (até 3 frases);
				- oportunidades: ideias de campanha que os dados sugerem;
				- alertas: pontos de atenção (ex.: poucas vendas identificadas, lojas ou canais fracos, \
				meses sem venda).
				Em pontosFortes, oportunidades e alertas, no máximo 4 itens de uma frase cada.
				Os percentuais em vendasIdentificadas dizem quanto do perfil de clientes é confiável: abaixo de \
				30%, avise que o perfil de gênero e idade representa poucas vendas.""");
	}

	/** RF48: até 3 sugestões de campanha para a loja. */
	public static String sugestoes(Confianca confianca, List<String> termosProibidos, String dadosJson) {
		return sugestoes(confianca, termosProibidos, false, dadosJson);
	}

	/** @param comPromocao o Administrador quer saber, para cada sugestão, se vale fazer promoção do produto */
	public static String sugestoes(Confianca confianca, List<String> termosProibidos, boolean comPromocao,
			String dadosJson) {
		return mensagem(dadosJson, """
				Tarefa: sugira de 1 a 3 campanhas de marketing para a loja em "loja".
				Regras:
				1. produtoId: use somente ids da lista produtosCandidatos, sem repetir produto.
				2. Priorize produtos parados (parado = true): eles têm saldo e não vendem há muito tempo.
				3. publico e objetivo: uma frase cada, baseada nos dados de vendas e de clientes.
				4. justificativa: até 2 frases, com números dos dados.
				5. %s
				6. %s
				7. Os percentuais em vendasIdentificadas dizem quanto do perfil de clientes é confiável: abaixo \
				de 30%%, dê menos peso a gênero e idade.
				8. %s%s""".formatted(regraTermos(termosProibidos), regraConfiancaSugestoes(confianca),
				REGRA_NOME_PRODUTO, comPromocao ? "\n9. promocaoRecomendada: true se uma promoção (desconto por "
						+ "tempo limitado) ajudaria a vender o produto agora, false se não; motivoPromocao: uma "
						+ "frase, com números dos dados (diasSemVenda, saldo, unidadesVendidas90Dias), dizendo por "
						+ "quê. O sistema não sabe o custo do produto: não fale em margem nem lucro." : ""));
	}

	/** RF49: o briefing de uma campanha. */
	public static String briefing(CanalAlvo canal, RedeSocialCampanha rede, FormatoCampanha formato,
			Long produtoEscolhido, String nomeProdutoEscolhido, Confianca confianca, boolean dataSemHistorico,
			String nomeData, List<String> termosProibidos, boolean comPromocao, String dadosJson) {
		// Com o produto já escolhido, o nome vai escrito: citar o caminho do campo fez um modelo pequeno copiar
		// "{produtosCandidatos.nome}" literalmente na mensagem
		String regraMensagem = nomeProdutoEscolhido != null
				? "A mensagemPrincipal deve citar o produto pelo nome: \"" + nomeProdutoEscolhido + "\"."
				: "A mensagemPrincipal deve citar pelo nome o produto escolhido (o nome dele na lista de candidatos).";
		String regraProduto = produtoEscolhido != null
				? "produtoId: use exatamente o id " + produtoEscolhido + ", do produto que o usuário escolheu."
				: "produtoId: escolha UM produto da lista produtosCandidatos (só ids dessa lista). Prefira "
						+ "produtos parados (parado = true) quando fizer sentido para a campanha.";
		String regraData = nomeData == null ? ""
				: "\nA campanha é para a data comemorativa \"" + nomeData + "\": use dataComemorativa e as "
						+ "categorias que mais venderam nela no ano anterior. O promptImagem descreve um cenário com "
						+ "elementos visuais típicos de \"" + nomeData + "\" (decoração, objetos, cores da data) e o "
						+ "tituloImagem e a mensagemPrincipal falam da data.";
		return mensagem(dadosJson, """
				Tarefa: crie o briefing de UMA campanha para %s, formato %s (imagem %s), canal-alvo %s.%s
				Regras:
				1. %s
				2. chamadaParaAcao: %s
				3. tomVoz: aplique o tom de voz da marca (empresa.tomVoz e empresa.tomVozDescricao).
				4. %s
				5. Só fale de promoção, desconto ou preço promocional se o produto escolhido tiver \
				precoPromocionalHoje (promoção valendo hoje) ou promocaoAgendada (promoção que ainda vai começar: \
				nesse caso, sempre informe a data de início, no formato dia/mês). Se não tiver nenhuma das duas, \
				não cite promoção, desconto, cupom nem percentual de desconto.
				6. promptImagem: até 3 frases descrevendo, em português, a imagem que uma IA de imagens deve \
				criar a partir da FOTO do produto, que será enviada junto: cenário, luz, composição e as cores da \
				marca (empresa.coresDaMarca), na proporção %s. Não descreva logo nem etiqueta de preço: o logo \
				original e a oferta são enviados à IA de imagens à parte. O único letreiro escrito na imagem será o \
				tituloImagem: não descreva outros textos, preços ou letreiros.
				7. publico: baseado nos dados de clientes. Os percentuais em vendasIdentificadas dizem quanto do \
				perfil é confiável: abaixo de 30%%, dê menos peso a gênero e idade e diga isso.
				8. justificativa: até 2 frases, com números dos dados, explicando o produto, o público e o objetivo.
				9. avisoDados: %s
				10. redeSocial deve ser "%s" e formato deve ser "%s".
				11. publico, objetivo, tomVoz, mensagemPrincipal e chamadaParaAcao: uma frase curta cada. %s
				12. %s
				13. Não deixe espaços para alguém preencher, como [link], [endereço] ou {plataforma}: escreva o \
				dado real que está nos dados (nome da plataforma, endereço da loja).
				14. tituloImagem: o letreiro escrito em destaque na imagem, para chamar a atenção de quem passa \
				pelo feed e levar à legenda. De 2 a 6 palavras em português, sem emojis, hashtags, preço, nome da \
				empresa ou nome completo do produto.%s""".formatted(
				nomeRede(rede), formato.name().toLowerCase(), proporcao(formato), nomeCanal(canal), regraData,
				regraProduto, regraCanal(canal), regraTermos(termosProibidos), proporcao(formato),
				regraAviso(confianca, dataSemHistorico), rede.name(), formato.name(), regraMensagem,
				REGRA_NOME_PRODUTO, comPromocao ? "\n15. " + REGRA_PROPOSTA_PROMOCAO : ""));
	}

	/**
	 * A proposta de promoção, quando o Administrador pede. A SLM decide se vale, por quê, o percentual e quando;
	 * o ERP transforma isso em preço e datas (PropostaPromocao.calculada). Os textos do post não citam a
	 * proposta: ela só vale depois que o Administrador a aplicar no produto.
	 */
	private static final String REGRA_PROPOSTA_PROMOCAO = "promocao: o administrador quer saber se vale fazer uma "
			+ "promoção deste produto para impulsionar as vendas. Analise os dados (diasSemVenda, saldo, "
			+ "unidadesVendidas90Dias, os meses e dias fortes, a data comemorativa, se houver) e preencha: "
			+ "recomendada (true ou false); motivo: até 2 frases, com números dos dados, dizendo por que fazer ou "
			+ "não fazer a promoção; comoFazer: até 2 frases sobre como fazer (ex.: desconto por tempo limitado, "
			+ "em que dias) e como divulgar; percentualDesconto: de " + PropostaPromocao.PERCENTUAL_MINIMO + " a "
			+ PropostaPromocao.PERCENTUAL_MAXIMO + "; inicioEmDias: em quantos dias, a partir de hoje, a promoção "
			+ "começa (0 = hoje; com data comemorativa, faça a promoção terminar na data); duracaoDias: de 1 a "
			+ PropostaPromocao.MAXIMO_DIAS + ". Em motivo e comoFazer, não escreva datas nem preços: o sistema "
			+ "calcula o preço e as datas a partir de percentualDesconto, inicioEmDias e duracaoDias. O sistema não "
			+ "sabe o custo do produto: não fale em margem nem lucro. Os outros campos (mensagemPrincipal, tituloImagem, chamadaParaAcao, promptImagem) NÃO citam "
			+ "esta promoção: ela só vale depois que o administrador aprovar.";

	/**
	 * Ao gerar de novo o briefing, o usuário pode dizer o que quer diferente ("fale com mães", "cite a Shopee").
	 * Vai no fim da mensagem, depois das regras: as regras continuam valendo e o validador continua conferindo.
	 */
	public static String comInstrucoesDoUsuario(String mensagem, String instrucoes) {
		return mensagem + "\n\nPEDIDO DO USUÁRIO para esta nova versão do briefing (siga estas orientações, desde "
				+ "que não contrariem as regras acima):\n" + instrucoes.strip();
	}

	/** Acrescentado na nova tentativa, para o modelo corrigir o que foi recusado. */
	public static String correcao(String mensagemOriginal, List<String> problemas) {
		return mensagemOriginal + "\n\nATENÇÃO: sua resposta anterior foi recusada por estes motivos: "
				+ String.join("; ", problemas) + ". Responda de novo corrigindo isso.";
	}

	/** RN30: feed 4:5 e stories 9:16. */
	public static String proporcao(FormatoCampanha formato) {
		return formato == FormatoCampanha.FEED ? "4:5 (vertical)" : "9:16 (vertical)";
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
		return aviso.isEmpty() ? "não há aviso para dar: responda com \"\" (nenhuma palavra)." : aviso.toString().strip();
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

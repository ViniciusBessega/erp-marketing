package erp_marketing.backend.slm.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import erp_marketing.backend.comum.texto.VerificadorTermos;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.DiagnosticoInicial;
import erp_marketing.backend.slm.dto.PropostaPromocao;
import erp_marketing.backend.slm.dto.SugestoesSlm;

/**
 * Confere a resposta da SLM depois de transformada em record. Cada método devolve a lista de problemas
 * encontrados (vazia = resposta aceita). Os problemas são escritos para o modelo ler na nova tentativa.
 */
public final class ValidadorRespostaSlm {

	/**
	 * Palavras que indicam que o texto fala de promoção (RN12), já sem acento. Inclui desconto, cupom e "off"
	 * ("10% off"): o modelo costuma inventar um desconto mesmo sem a palavra promoção ("ganhe 10% de desconto").
	 */
	private static final List<String> PALAVRAS_PROMOCAO = List.of("promocao", "promocoes", "promocional", "promo",
			"desconto", "descontos", "cupom", "cupons", "off", "liquidacao");

	/**
	 * Espaço deixado para alguém preencher, como "[Link da Loja]" ou "{endereço}": o modelo deveria ter usado o
	 * dado real (nome da plataforma, endereço), que vai nos dados enviados.
	 */
	private static final Pattern ESPACO_PARA_PREENCHER = Pattern.compile("\\[[^\\[\\]\\n]{1,60}\\]|\\{[^{}\\n]{1,60}\\}");

	/**
	 * Regras que o briefing precisa respeitar.
	 *
	 * @param produtosPermitidos  ids dos candidatos enviados (RN19, RN24)
	 * @param produtosSemPromocao ids dos candidatos sem promoção vigente hoje nem agendada (RN12)
	 * @param nomesProdutos       nome de cada candidato, para conferir que a mensagem fala do produto escolhido
	 * @param promocoesAgendadas  início da promoção de cada candidato cuja promoção ainda não começou
	 * @param comPromocao         o Administrador pediu a proposta de promoção: o campo promocao é obrigatório
	 */
	public record RegrasBriefing(Set<Long> produtosPermitidos, Set<Long> produtosSemPromocao,
			Map<Long, String> nomesProdutos, String redeSocial, String formato, List<String> termosProibidos,
			Map<Long, LocalDate> promocoesAgendadas, boolean comPromocao) {

		/** Sem promoção agendada e sem proposta de promoção. */
		public RegrasBriefing(Set<Long> produtosPermitidos, Set<Long> produtosSemPromocao,
				Map<Long, String> nomesProdutos, String redeSocial, String formato, List<String> termosProibidos) {
			this(produtosPermitidos, produtosSemPromocao, nomesProdutos, redeSocial, formato, termosProibidos,
					Map.of(), false);
		}
	}

	private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	/** Uma data ("15/10", "15/10/2026") ou um preço ("R$ 1.104,92") no texto. */
	private static final Pattern DATA_OU_PRECO = Pattern.compile("(?<!\\d)\\d{1,2}/\\d{1,2}(?!\\d)|R\\$\\s*\\d");

	/** Palavras que não identificam o produto ("Adaptador USB-C para HDMI": "para" não conta). */
	private static final Set<String> PALAVRAS_VAZIAS = Set.of("de", "da", "do", "das", "dos", "para", "com", "sem",
			"em", "no", "na", "por", "e", "o", "a", "os", "as", "um", "uma");

	/** O prompt pede de 2 a 6 palavras; a folga evita recusar (e gastar uma nova tentativa) por uma palavra. */
	private static final int MAXIMO_PALAVRAS_TITULO = 8;

	private ValidadorRespostaSlm() {
	}

	public static List<String> validar(BriefingSlm b, RegrasBriefing regras) {
		List<String> problemas = new ArrayList<>();
		if (b.produtoId() == null || !regras.produtosPermitidos().contains(b.produtoId())) {
			problemas.add("produtoId " + b.produtoId() + " não está na lista produtosCandidatos");
		}
		obrigatorio(problemas, "publico", b.publico());
		obrigatorio(problemas, "objetivo", b.objetivo());
		obrigatorio(problemas, "tomVoz", b.tomVoz());
		obrigatorio(problemas, "mensagemPrincipal", b.mensagemPrincipal());
		obrigatorio(problemas, "tituloImagem", b.tituloImagem());
		// Letreiro comprido não cabe na imagem e a IA de imagens erra mais as letras
		if (b.tituloImagem() != null && b.tituloImagem().strip().split("\\s+").length > MAXIMO_PALAVRAS_TITULO) {
			problemas.add("o tituloImagem deve ser curto, de 2 a 6 palavras");
		}
		obrigatorio(problemas, "chamadaParaAcao", b.chamadaParaAcao());
		obrigatorio(problemas, "promptImagem", b.promptImagem());
		obrigatorio(problemas, "justificativa", b.justificativa());
		if (!regras.redeSocial().equalsIgnoreCase(String.valueOf(b.redeSocial()))) {
			problemas.add("redeSocial deve ser " + regras.redeSocial());
		}
		if (!regras.formato().equalsIgnoreCase(String.valueOf(b.formato()))) {
			problemas.add("formato deve ser " + regras.formato());
		}
		String textos = String.join("\n", nulosVazios(b.publico(), b.objetivo(), b.tomVoz(), b.mensagemPrincipal(),
				b.tituloImagem(), b.chamadaParaAcao(), b.promptImagem(), b.justificativa()));
		termosProibidos(problemas, textos, regras.termosProibidos());
		idNoTexto(problemas, textos, b.produtoId());
		// Modelos pequenos às vezes trocam o produto no texto ("headset gamer" numa campanha do adaptador)
		String nome = b.produtoId() == null ? null : regras.nomesProdutos().get(b.produtoId());
		if (nome != null && b.mensagemPrincipal() != null && !b.mensagemPrincipal().isBlank()
				&& !citaProduto(b.mensagemPrincipal(), nome)) {
			problemas.add("a mensagemPrincipal não fala do produto escolhido: cite o produto pelo nome (\"" + nome
					+ "\")");
		}
		Matcher espaco = ESPACO_PARA_PREENCHER.matcher(textos);
		if (espaco.find()) {
			problemas.add("os textos têm um espaço para preencher (" + espaco.group() + "): escreva a informação "
					+ "real dos dados, como o nome da plataforma (loja.plataformasOnline) ou o endereço (loja.endereco)");
		}
		// RN12: fora do período da promoção, a campanha não pode citar promoção (salvo a agendada, com a data)
		if (b.produtoId() != null && regras.produtosPermitidos().contains(b.produtoId())) {
			String divulgado = String.join("\n", nulosVazios(b.mensagemPrincipal(), b.tituloImagem(),
					b.chamadaParaAcao(), b.promptImagem()));
			boolean vigente = !regras.produtosSemPromocao().contains(b.produtoId())
					&& !regras.promocoesAgendadas().containsKey(b.produtoId());
			String problema = problemaPromocao(divulgado, vigente, regras.promocoesAgendadas().get(b.produtoId()));
			if (problema != null) {
				problemas.add(problema);
			}
		}
		if (regras.comPromocao()) {
			validarProposta(problemas, b.promocao());
		}
		return problemas;
	}

	/** A proposta de promoção pedida pelo Administrador: completa e dentro dos limites. */
	private static void validarProposta(List<String> problemas, PropostaPromocao p) {
		if (p == null) {
			problemas.add("o campo promocao veio vazio");
			return;
		}
		if (p.recomendada() == null) {
			problemas.add("o campo promocao.recomendada veio vazio");
		}
		obrigatorio(problemas, "promocao.motivo", p.motivo());
		obrigatorio(problemas, "promocao.comoFazer", p.comoFazer());
		// O ERP calcula preço e datas (RN22: o ERP decide quando). Um modelo real escreveu "com início em
		// 15/10/2026" ao propor começar em 15 dias: a data no texto não batia com a calculada
		String textos = String.join("\n", nulosVazios(p.motivo(), p.comoFazer()));
		if (DATA_OU_PRECO.matcher(textos).find()) {
			problemas.add("não escreva datas nem preços em promocao.motivo e promocao.comoFazer: o sistema calcula "
					+ "o preço e as datas a partir de percentualDesconto, inicioEmDias e duracaoDias");
		}
		if (p.percentualDesconto() == null || p.percentualDesconto() < PropostaPromocao.PERCENTUAL_MINIMO
				|| p.percentualDesconto() > PropostaPromocao.PERCENTUAL_MAXIMO) {
			problemas.add("promocao.percentualDesconto deve ficar entre " + PropostaPromocao.PERCENTUAL_MINIMO
					+ " e " + PropostaPromocao.PERCENTUAL_MAXIMO);
		}
		if (p.inicioEmDias() == null || p.inicioEmDias() < 0 || p.inicioEmDias() > PropostaPromocao.MAXIMO_DIAS) {
			problemas.add("promocao.inicioEmDias deve ficar entre 0 e " + PropostaPromocao.MAXIMO_DIAS);
		}
		if (p.duracaoDias() == null || p.duracaoDias() < 1 || p.duracaoDias() > PropostaPromocao.MAXIMO_DIAS) {
			problemas.add("promocao.duracaoDias deve ficar entre 1 e " + PropostaPromocao.MAXIMO_DIAS);
		}
	}

	/**
	 * RN12, com a exceção da promoção agendada: o texto pode citar promoção se ela vale hoje; se ela ainda vai
	 * começar, pode anunciá-la desde que diga a data de início ("a partir de 01/11"); sem promoção, não pode.
	 *
	 * @param vigente        o produto está em promoção hoje
	 * @param inicioAgendada início da promoção que ainda não começou; nulo se não houver
	 * @return o problema, escrito para quem vai corrigir o texto, ou nulo se o texto está de acordo
	 */
	public static String problemaPromocao(String texto, boolean vigente, LocalDate inicioAgendada) {
		if (texto == null || vigente || !citaPromocao(texto)) {
			return null;
		}
		if (inicioAgendada == null) {
			return "o produto não está em promoção hoje, então não cite promoção, desconto nem cupom";
		}
		if (citaData(texto, inicioAgendada)) {
			return null;
		}
		return "a promoção do produto só começa em " + DATA.format(inicioAgendada) + ": ao citar a promoção, "
				+ "informe a data de início (" + DATA.format(inicioAgendada).substring(0, 5) + ")";
	}

	/** O texto traz a data no formato dia/mês, com ou sem zero e com ou sem o ano ("1/11", "01/11/2026"). */
	static boolean citaData(String texto, LocalDate data) {
		return Pattern.compile("(?<!\\d)0?" + data.getDayOfMonth() + "/0?" + data.getMonthValue() + "(?!\\d)")
				.matcher(texto).find();
	}

	/** RN12: o texto fala de promoção, desconto ou cupom? Usado também na edição do briefing pelo usuário. */
	public static boolean citaPromocao(String texto) {
		return !VerificadorTermos.encontrar(texto, PALAVRAS_PROMOCAO).isEmpty();
	}

	public static List<String> validar(SugestoesSlm s, Set<Long> produtosPermitidos, List<String> termosProibidos) {
		return validar(s, produtosPermitidos, termosProibidos, false);
	}

	/** @param comPromocao o Administrador pediu a análise de promoção: cada sugestão precisa dizer se vale e por quê */
	public static List<String> validar(SugestoesSlm s, Set<Long> produtosPermitidos, List<String> termosProibidos,
			boolean comPromocao) {
		List<String> problemas = new ArrayList<>();
		if (s.sugestoes() == null || s.sugestoes().isEmpty()) {
			problemas.add("nenhuma sugestão foi devolvida");
			return problemas;
		}
		Set<Long> usados = new HashSet<>();
		for (SugestoesSlm.Sugestao sugestao : s.sugestoes()) {
			if (sugestao.produtoId() == null || !produtosPermitidos.contains(sugestao.produtoId())) {
				problemas.add("produtoId " + sugestao.produtoId() + " não está na lista produtosCandidatos");
			} else if (!usados.add(sugestao.produtoId())) {
				problemas.add("o produto " + sugestao.produtoId() + " foi sugerido mais de uma vez");
			}
			obrigatorio(problemas, "publico", sugestao.publico());
			obrigatorio(problemas, "objetivo", sugestao.objetivo());
			obrigatorio(problemas, "justificativa", sugestao.justificativa());
			String textos = String.join("\n",
					nulosVazios(sugestao.publico(), sugestao.objetivo(), sugestao.justificativa()));
			termosProibidos(problemas, textos, termosProibidos);
			idNoTexto(problemas, textos, sugestao.produtoId());
			if (comPromocao) {
				if (sugestao.promocaoRecomendada() == null) {
					problemas.add("o campo promocaoRecomendada veio vazio");
				}
				obrigatorio(problemas, "motivoPromocao", sugestao.motivoPromocao());
			}
		}
		return problemas;
	}

	public static List<String> validar(DiagnosticoInicial d) {
		List<String> problemas = new ArrayList<>();
		obrigatorio(problemas, "resumo", d.resumo());
		return problemas;
	}

	private static void obrigatorio(List<String> problemas, String campo, String valor) {
		if (valor == null || valor.isBlank()) {
			problemas.add("o campo " + campo + " veio vazio");
		}
	}

	/** RN21: termos proibidos, sem diferenciar maiúsculas e acentos. */
	private static void termosProibidos(List<String> problemas, String texto, List<String> termos) {
		for (String termo : VerificadorTermos.encontrar(texto, termos)) {
			problemas.add("usou o termo proibido \"" + termo + "\"");
		}
	}

	/**
	 * O texto cita o produto? Basta trazer duas palavras importantes do nome (ou a única, se o nome tiver uma),
	 * sem diferenciar maiúsculas e acentos: "o adaptador USB-C" vale para "Adaptador USB-C para HDMI". Exigir o
	 * nome inteiro recusaria abreviações normais ("Memória RAM" para "Memória RAM DDR4 8GB 3200MHz").
	 */
	static boolean citaProduto(String texto, String nomeProduto) {
		List<String> palavras = Arrays.stream(VerificadorTermos.normalizar(nomeProduto).split("[^\\p{L}\\p{N}]+"))
				.filter(p -> p.length() >= 2 && !PALAVRAS_VAZIAS.contains(p))
				.distinct()
				.toList();
		if (palavras.isEmpty()) {
			return true;
		}
		return VerificadorTermos.encontrar(texto, palavras).size() >= Math.min(2, palavras.size());
	}

	/**
	 * O id do produto não pode aparecer nos textos ("o modelo 59", "produto 59", "id 59", "#59"): para quem lê a
	 * campanha ele não significa nada. Só conta o número logo depois dessas palavras, para não confundir o id com
	 * outros números do texto (ex.: "59 vendas").
	 */
	private static void idNoTexto(List<String> problemas, String texto, Long produtoId) {
		if (produtoId == null) {
			return;
		}
		Pattern citacao = Pattern.compile("(?iu)(\\b(produto|modelo|item|id|c[oó]digo)\\s*(n[º°o]\\.?|#)?|#|\\bn[º°])\\s*"
				+ produtoId + "(?!\\d)");
		if (citacao.matcher(texto).find()) {
			problemas.add("os textos citam o número (id " + produtoId + ") do produto: chame o produto só pelo nome");
		}
	}

	private static List<String> nulosVazios(String... textos) {
		List<String> lista = new ArrayList<>();
		for (String t : textos) {
			lista.add(t == null ? "" : t);
		}
		return lista;
	}

}

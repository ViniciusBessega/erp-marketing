package erp_marketing.backend.slm.service;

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
	 * @param produtosSemPromocao ids dos candidatos sem promoção vigente hoje (RN12)
	 * @param nomesProdutos       nome de cada candidato, para conferir que a mensagem fala do produto escolhido
	 */
	public record RegrasBriefing(Set<Long> produtosPermitidos, Set<Long> produtosSemPromocao,
			Map<Long, String> nomesProdutos, String redeSocial, String formato, List<String> termosProibidos) {
	}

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
		// RN12: fora do período da promoção, a campanha não pode citar promoção
		if (b.produtoId() != null && regras.produtosSemPromocao().contains(b.produtoId())) {
			String divulgado = String.join("\n", nulosVazios(b.mensagemPrincipal(), b.tituloImagem(),
					b.chamadaParaAcao(), b.promptImagem()));
			if (citaPromocao(divulgado)) {
				problemas.add("o produto não está em promoção hoje, então não cite promoção, desconto nem cupom");
			}
		}
		return problemas;
	}

	/** RN12: o texto fala de promoção, desconto ou cupom? Usado também na edição do briefing pelo usuário. */
	public static boolean citaPromocao(String texto) {
		return !VerificadorTermos.encontrar(texto, PALAVRAS_PROMOCAO).isEmpty();
	}

	public static List<String> validar(SugestoesSlm s, Set<Long> produtosPermitidos, List<String> termosProibidos) {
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

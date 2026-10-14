package erp_marketing.backend.slm.service;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import erp_marketing.backend.comum.texto.VerificadorTermos;
import erp_marketing.backend.slm.dto.BriefingSlm;
import erp_marketing.backend.slm.dto.DiagnosticoInicial;
import erp_marketing.backend.slm.dto.SugestoesSlm;

/**
 * Confere a resposta da SLM depois de transformada em record. Cada método devolve a lista de problemas
 * encontrados (vazia = resposta aceita). Os problemas são escritos para o modelo ler na nova tentativa.
 */
public final class ValidadorRespostaSlm {

	/** Palavras que indicam que o texto fala de promoção (RN12), já sem acento. */
	private static final List<String> PALAVRAS_PROMOCAO = List.of("promocao", "promocoes", "promocional");

	/**
	 * Regras que o briefing precisa respeitar.
	 *
	 * @param produtosPermitidos  ids dos candidatos enviados (RN19, RN24)
	 * @param produtosSemPromocao ids dos candidatos sem promoção vigente hoje (RN12)
	 */
	public record RegrasBriefing(Set<Long> produtosPermitidos, Set<Long> produtosSemPromocao, String redeSocial,
			String formato, List<String> termosProibidos) {
	}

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
				b.chamadaParaAcao(), b.promptImagem(), b.justificativa()));
		termosProibidos(problemas, textos, regras.termosProibidos());
		// RN12: fora do período da promoção, a campanha não pode citar promoção
		if (b.produtoId() != null && regras.produtosSemPromocao().contains(b.produtoId())) {
			String divulgado = String.join("\n", nulosVazios(b.mensagemPrincipal(), b.chamadaParaAcao(),
					b.promptImagem()));
			if (!VerificadorTermos.encontrar(divulgado, PALAVRAS_PROMOCAO).isEmpty()) {
				problemas.add("o produto não está em promoção hoje, então não cite promoção");
			}
		}
		return problemas;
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
			termosProibidos(problemas, String.join("\n",
					nulosVazios(sugestao.publico(), sugestao.objetivo(), sugestao.justificativa())), termosProibidos);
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

	private static List<String> nulosVazios(String... textos) {
		List<String> lista = new ArrayList<>();
		for (String t : textos) {
			lista.add(t == null ? "" : t);
		}
		return lista;
	}

}

package erp_marketing.backend.slm.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import erp_marketing.backend.slm.dto.PropostaPromocao;

/**
 * JSON Schema de cada resposta da SLM. Vai no campo "format" do Ollama (saída estruturada): o modelo só consegue
 * gerar texto que siga o esquema. Mesmo assim a resposta é validada, porque o esquema não garante o conteúdo
 * (ex.: o produto escolhido estar entre os candidatos).
 * <p>
 * Os limites de tamanho (maxLength, maxItems) também são respeitados pelo Ollama durante a geração. Em CPU o
 * modelo gera ~5 tokens por segundo, então eles impedem uma resposta comprida demais de estourar o tempo. Os
 * limites têm folga em relação ao que o prompt pede ("uma frase curta"), porque o Ollama corta o texto no meio
 * da frase ao chegar neles: servem de trava de segurança, não de régua.
 */
public final class EsquemasJson {

	/** Campo de uma frase (público, objetivo, chamada para ação...). */
	private static final int FRASE = 250;
	/** Letreiro da imagem: poucas palavras (o prompt pede até 6). */
	private static final int TITULO = 80;
	/** Campo de 2 ou 3 frases (justificativa, prompt da imagem). */
	private static final int PARAGRAFO = 500;
	private static final int ITENS_LISTA = 5;

	private EsquemasJson() {
	}

	/**
	 * RF49 — formato do record BriefingSlm. Com comPromocao, o briefing traz também a proposta de promoção
	 * (record PropostaPromocao, só os campos que a SLM preenche; preço e datas o ERP calcula).
	 */
	public static Map<String, Object> briefing(boolean comPromocao) {
		Map<String, Object> campos = new LinkedHashMap<>();
		campos.put("produtoId", inteiro());
		campos.put("publico", texto(FRASE));
		campos.put("objetivo", texto(FRASE));
		campos.put("tomVoz", texto(FRASE));
		campos.put("mensagemPrincipal", texto(FRASE));
		campos.put("tituloImagem", texto(TITULO));
		campos.put("chamadaParaAcao", texto(FRASE));
		campos.put("redeSocial", Map.of("type", "string", "enum", List.of("INSTAGRAM", "FACEBOOK")));
		campos.put("formato", Map.of("type", "string", "enum", List.of("FEED", "STORIES")));
		campos.put("promptImagem", texto(PARAGRAFO));
		campos.put("justificativa", texto(PARAGRAFO));
		campos.put("avisoDados", texto(FRASE));
		if (comPromocao) {
			Map<String, Object> promocao = new LinkedHashMap<>();
			promocao.put("recomendada", Map.of("type", "boolean"));
			promocao.put("motivo", texto(PARAGRAFO));
			promocao.put("comoFazer", texto(PARAGRAFO));
			promocao.put("percentualDesconto", inteiro(PropostaPromocao.PERCENTUAL_MINIMO,
					PropostaPromocao.PERCENTUAL_MAXIMO));
			promocao.put("inicioEmDias", inteiro(0, PropostaPromocao.MAXIMO_DIAS));
			promocao.put("duracaoDias", inteiro(1, PropostaPromocao.MAXIMO_DIAS));
			campos.put("promocao", objeto(promocao));
		}
		return objeto(campos);
	}

	/**
	 * RF48 — formato do record SugestoesSlm: de 1 a 3 sugestões. Com comPromocao, cada sugestão diz se vale fazer
	 * promoção do produto e por quê.
	 */
	public static Map<String, Object> sugestoes(boolean comPromocao) {
		Map<String, Object> sugestao = new LinkedHashMap<>();
		sugestao.put("produtoId", inteiro());
		sugestao.put("publico", texto(FRASE));
		sugestao.put("objetivo", texto(FRASE));
		sugestao.put("justificativa", texto(PARAGRAFO));
		if (comPromocao) {
			sugestao.put("promocaoRecomendada", Map.of("type", "boolean"));
			sugestao.put("motivoPromocao", texto(FRASE));
		}
		Map<String, Object> lista = Map.of("type", "array", "minItems", 1, "maxItems", 3, "items", objeto(sugestao));
		return objeto(Map.of("sugestoes", lista));
	}

	/** RF46 — formato do record DiagnosticoInicial. */
	public static Map<String, Object> diagnostico() {
		Map<String, Object> campos = new LinkedHashMap<>();
		campos.put("resumo", texto(PARAGRAFO));
		campos.put("pontosFortes", listaDeTextos());
		campos.put("sazonalidade", texto(PARAGRAFO));
		campos.put("oportunidades", listaDeTextos());
		campos.put("alertas", listaDeTextos());
		return objeto(campos);
	}

	/** Objeto com todos os campos obrigatórios. */
	private static Map<String, Object> objeto(Map<String, Object> propriedades) {
		Map<String, Object> esquema = new LinkedHashMap<>();
		esquema.put("type", "object");
		esquema.put("properties", propriedades);
		esquema.put("required", List.copyOf(propriedades.keySet()));
		return esquema;
	}

	private static Map<String, Object> texto(int tamanhoMaximo) {
		return Map.of("type", "string", "maxLength", tamanhoMaximo);
	}

	private static Map<String, Object> inteiro() {
		return Map.of("type", "integer");
	}

	private static Map<String, Object> inteiro(int minimo, int maximo) {
		return Map.of("type", "integer", "minimum", minimo, "maximum", maximo);
	}

	private static Map<String, Object> listaDeTextos() {
		return Map.of("type", "array", "maxItems", ITENS_LISTA, "items", texto(FRASE));
	}

}

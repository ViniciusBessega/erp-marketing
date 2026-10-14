package erp_marketing.backend.slm.service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * JSON Schema de cada resposta da SLM. Vai no campo "format" do Ollama (saída estruturada): o modelo só consegue
 * gerar texto que siga o esquema. Mesmo assim a resposta é validada, porque o esquema não garante o conteúdo
 * (ex.: o produto escolhido estar entre os candidatos).
 */
public final class EsquemasJson {

	private EsquemasJson() {
	}

	/** RF49 — formato do record BriefingSlm. */
	public static Map<String, Object> briefing() {
		Map<String, Object> campos = new LinkedHashMap<>();
		campos.put("produtoId", inteiro());
		campos.put("publico", texto());
		campos.put("objetivo", texto());
		campos.put("tomVoz", texto());
		campos.put("mensagemPrincipal", texto());
		campos.put("chamadaParaAcao", texto());
		campos.put("redeSocial", Map.of("type", "string", "enum", List.of("INSTAGRAM", "FACEBOOK")));
		campos.put("formato", Map.of("type", "string", "enum", List.of("FEED", "STORIES")));
		campos.put("promptImagem", texto());
		campos.put("justificativa", texto());
		campos.put("avisoDados", texto());
		return objeto(campos);
	}

	/** RF48 — formato do record SugestoesSlm: de 1 a 3 sugestões. */
	public static Map<String, Object> sugestoes() {
		Map<String, Object> sugestao = new LinkedHashMap<>();
		sugestao.put("produtoId", inteiro());
		sugestao.put("publico", texto());
		sugestao.put("objetivo", texto());
		sugestao.put("justificativa", texto());
		Map<String, Object> lista = Map.of("type", "array", "minItems", 1, "maxItems", 3, "items", objeto(sugestao));
		return objeto(Map.of("sugestoes", lista));
	}

	/** RF46 — formato do record DiagnosticoInicial. */
	public static Map<String, Object> diagnostico() {
		Map<String, Object> campos = new LinkedHashMap<>();
		campos.put("resumo", texto());
		campos.put("pontosFortes", listaDeTextos());
		campos.put("sazonalidade", texto());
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

	private static Map<String, Object> texto() {
		return Map.of("type", "string");
	}

	private static Map<String, Object> inteiro() {
		return Map.of("type", "integer");
	}

	private static Map<String, Object> listaDeTextos() {
		return Map.of("type", "array", "items", texto());
	}

}

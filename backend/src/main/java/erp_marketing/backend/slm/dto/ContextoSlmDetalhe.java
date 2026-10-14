package erp_marketing.backend.slm.dto;

import tools.jackson.databind.JsonNode;

/**
 * Um envio completo: o corpo exato mandado ao Ollama (conteudo) e o texto devolvido (resposta).
 * dadosEnviados é o JSON de dados que estava dentro da mensagem, separado para a tela mostrar com recuo.
 */
public record ContextoSlmDetalhe(ContextoSlmResumo resumo, JsonNode conteudo, String instrucoes, String pedido,
		JsonNode dadosEnviados, String resposta) {
}

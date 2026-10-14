package erp_marketing.backend.slm.dto;

import java.util.List;

import tools.jackson.databind.JsonNode;

/**
 * Comparação completa: os parâmetros, o conteúdo enviado (igual para todos os modelos), o resumo por modelo e
 * cada execução.
 */
public record ComparacaoResponse(ComparacaoResumo comparacao, String criadaPorNome, int numCtx,
		String mensagemErro, JsonNode conteudo, List<ResumoModelo> resumo, List<ResultadoModeloResponse> resultados) {
}

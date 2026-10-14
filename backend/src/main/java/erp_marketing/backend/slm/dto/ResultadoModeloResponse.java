package erp_marketing.backend.slm.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Uma execução da comparação (um modelo numa repetição).
 *
 * @param briefing       a resposta lida como briefing, quando ela é um JSON legível (mesmo que tenha sido recusada)
 * @param alertaContexto tokens de entrada acima de 90% do num_ctx
 */
public record ResultadoModeloResponse(Long id, String modelo, int repeticao, int seed, LocalDateTime executadoEm,
		boolean jsonValido, int duracaoMs, Integer cargaMs, Integer tokensEntrada, Integer tokensSaida,
		BigDecimal tokensPorSegundo, boolean alertaContexto, BriefingSlm briefing, String resposta, String erro,
		Short notaAderenciaDados, Short notaCoerenciaCanal, Short notaQualidadeTexto, String observacao) {
}

package erp_marketing.backend.slm.dto;

import java.math.BigDecimal;

/**
 * Médias de um modelo na comparação.
 *
 * @param duracaoMediaSemCargaMs duração menos o tempo de carregar o modelo: compara só a geração
 * @param mediaGeral             média das três notas, considerando só as execuções avaliadas
 * @param avaliadas              quantas execuções têm ao menos uma nota
 */
public record ResumoModelo(String modelo, int execucoes, int jsonValidos, BigDecimal percentualValidos,
		Long duracaoMediaMs, Long duracaoMediaSemCargaMs, BigDecimal tokensPorSegundoMedio, Long tokensEntradaMedio,
		int alertasContexto, BigDecimal mediaAderenciaDados, BigDecimal mediaCoerenciaCanal,
		BigDecimal mediaQualidadeTexto, BigDecimal mediaGeral, int avaliadas) {
}

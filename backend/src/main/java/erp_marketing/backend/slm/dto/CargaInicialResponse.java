package erp_marketing.backend.slm.dto;

/**
 * Situação da carga inicial: o progresso da execução atual (em memória) e a última carga que deu certo (no banco),
 * com o diagnóstico devolvido pela SLM.
 *
 * @param diasParaAtualizar      depois de quantos dias a tela sugere refazer a carga (app.slm.dias-atualizar-carga)
 * @param atualizacaoRecomendada a última carga que deu certo passou desse prazo: o diagnóstico pode estar velho
 */
public record CargaInicialResponse(ProgressoCarga progresso, ContextoSlmResumo ultimaCarga,
		DiagnosticoInicial diagnostico, int diasParaAtualizar, boolean atualizacaoRecomendada) {
}

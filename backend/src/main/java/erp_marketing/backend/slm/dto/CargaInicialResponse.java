package erp_marketing.backend.slm.dto;

/**
 * Situação da carga inicial: o progresso da execução atual (em memória) e a última carga que deu certo (no banco),
 * com o diagnóstico devolvido pela SLM.
 */
public record CargaInicialResponse(ProgressoCarga progresso, ContextoSlmResumo ultimaCarga,
		DiagnosticoInicial diagnostico) {
}

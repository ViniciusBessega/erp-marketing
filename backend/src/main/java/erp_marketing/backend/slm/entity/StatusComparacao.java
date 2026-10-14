package erp_marketing.backend.slm.entity;

/** Situação de uma comparação de modelos. Valores idênticos ao CHECK ck_comparacao_status (V6). */
public enum StatusComparacao {
	EM_ANDAMENTO,
	CONCLUIDA,
	/** O sistema foi desligado no meio da comparação: os resultados já gravados continuam valendo. */
	INTERROMPIDA
}

package erp_marketing.backend.slm.entity;

/** Para que o contexto foi enviado. Valores idênticos ao CHECK ck_contexto_slm_finalidade (V6). */
public enum FinalidadeContexto {
	/** RF46: diagnóstico inicial do negócio. */
	CARGA_INICIAL,
	/** RF48: sugestões de campanha. */
	SUGESTOES,
	/** RF49: briefing de uma campanha. */
	BRIEFING
}

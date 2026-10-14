package erp_marketing.backend.slm.entity;

/** Tipo do envio à SLM. Valores idênticos ao CHECK ck_contexto_slm_tipo. */
public enum TipoContexto {
	/** A carga inicial de conhecimento (RF46), com o histórico completo. */
	CARGA_INICIAL,
	/** Todos os outros envios, sempre com os dados atualizados na hora (RF47). */
	ATUALIZACAO
}

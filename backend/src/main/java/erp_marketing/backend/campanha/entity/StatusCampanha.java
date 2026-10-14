package erp_marketing.backend.campanha.entity;

/** Situação da campanha (RF57). Valores idênticos ao CHECK ck_campanha_status. */
public enum StatusCampanha {
	/** Tem o briefing da SLM, ainda sem imagem e legenda da IA externa. */
	RASCUNHO,
	GERADA,
	APROVADA,
	PUBLICADA,
	DESCARTADA
}

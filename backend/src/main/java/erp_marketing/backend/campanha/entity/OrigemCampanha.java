package erp_marketing.backend.campanha.entity;

/** De onde a campanha veio. Valores idênticos ao CHECK ck_campanha_origem. */
public enum OrigemCampanha {
	/** O usuário escolheu loja, canal, rede, formato e, se quis, produto ou categoria (RF50). */
	MANUAL,
	/** O usuário escolheu uma das sugestões da SLM (RF48). */
	SUGESTAO_SLM,
	/** Criada pela rotina das datas comemorativas ou a partir de uma oportunidade do calendário (RF44). */
	DATA_COMEMORATIVA
}

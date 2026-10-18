package erp_marketing.backend.iaexterna;

/**
 * Situação do Gemini que o {@link GeradorFalso} imita (app.ia-externa.falso.simular). No properties o valor é
 * escrito com hífen e em minúsculas ("erro-transitorio"); o Spring converte para o enum.
 */
public enum SimulacaoFalso {
	/** Funciona normalmente: placeholder e legenda fixa. */
	NENHUM,
	/** Servidor do Gemini fora do ar (HTTP 503): passageira, ganha novas tentativas. */
	ERRO_TRANSITORIO,
	/** A resposta passa do tempo limite: passageira. */
	TIMEOUT,
	/** Responde com sucesso, mas sem imagem: passageira. */
	SEM_IMAGEM,
	/** HTTP 429, cota esgotada: definitiva. */
	COTA_ESGOTADA,
	/** HTTP 400 API_KEY_INVALID: definitiva. */
	CHAVE_INVALIDA
}

package erp_marketing.backend.slm.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Situação da IA interna para a tela: o Ollama responde? o modelo configurado está instalado?
 *
 * @param mensagem explicação em português quando algo não está pronto (vazia se estiver tudo certo)
 */
public record SituacaoSlmResponse(String url, boolean ollamaAcessivel, String modeloConfigurado,
		boolean modeloInstalado, List<String> modelosInstalados, int numCtx, BigDecimal temperatura,
		int timeoutSegundos, String mensagem) {
}

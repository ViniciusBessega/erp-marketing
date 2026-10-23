package erp_marketing.backend.campanha.dto;

import java.util.List;

/**
 * Sugestões da SLM (RF48), com o envio que as produziu e o aviso de baixa confiança (RN15).
 *
 * @param alertaContexto os dados enviados ocuparam mais de 90% da janela de contexto do modelo
 */
public record SugestoesResponse(Long contextoSlmId, boolean baixaConfianca, long vendasNoPeriodo,
		int minimoVendasAnalise, boolean alertaContexto, List<Sugestao> sugestoes) {

	/** Uma sugestão, já com os dados do produto para a tela. */
	public record Sugestao(Long produtoId, String produtoNome, String categoria, int saldo, boolean parado,
			Long diasSemVenda, String publico, String objetivo, String justificativa, Boolean promocaoRecomendada,
			String motivoPromocao) {
	}

}

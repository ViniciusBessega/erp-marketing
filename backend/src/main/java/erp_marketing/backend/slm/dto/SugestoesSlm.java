package erp_marketing.backend.slm.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Resposta da SLM ao pedido de sugestões de campanha (RF48). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record SugestoesSlm(List<Sugestao> sugestoes) {

	/**
	 * Uma sugestão: produto (entre os candidatos), público, objetivo e a justificativa pelos dados. Os dois
	 * campos de promoção só vêm quando o Administrador pediu a análise de promoção (nulos nos outros casos).
	 */
	@JsonIgnoreProperties(ignoreUnknown = true)
	public record Sugestao(Long produtoId, String publico, String objetivo, String justificativa,
			Boolean promocaoRecomendada, String motivoPromocao) {
	}

}

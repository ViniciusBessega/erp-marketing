package erp_marketing.backend.configuracao.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.configuracao.entity.Configuracao;
import erp_marketing.backend.configuracao.entity.PosicaoLogo;

/** A chave da IA externa nunca é devolvida: só se ela está configurada (RNF05). */
public record ConfiguracaoResponse(String modeloSlm, Integer diasProdutoParado, Integer minimoVendasAnalise,
		Integer janelaResultadoDias, PosicaoLogo posicaoLogo, LocalDateTime atualizadoEm,
		boolean chaveIaExternaConfigurada) {

	public static ConfiguracaoResponse de(Configuracao c, boolean chaveIaExternaConfigurada) {
		return new ConfiguracaoResponse(c.getModeloSlm(), c.getDiasProdutoParado(), c.getMinimoVendasAnalise(),
				c.getJanelaResultadoDias(), c.getPosicaoLogo(), c.getAtualizadoEm(), chaveIaExternaConfigurada);
	}

}

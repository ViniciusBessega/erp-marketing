package erp_marketing.backend.slm.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import erp_marketing.backend.slm.entity.ContextoSlm;
import erp_marketing.backend.slm.entity.FinalidadeContexto;
import erp_marketing.backend.slm.entity.TipoContexto;
import erp_marketing.backend.slm.service.SlmService;

/**
 * Um envio à SLM na listagem (sem o JSON enviado). alertaContexto = os tokens de entrada passaram de 90% do
 * num_ctx: o Ollama pode ter cortado o início do contexto sem avisar.
 */
public record ContextoSlmResumo(Long id, LocalDateTime geradoEm, TipoContexto tipo, FinalidadeContexto finalidade,
		short tentativa, String modeloSlm, BigDecimal temperatura, int numCtx, LocalDate periodoInicio,
		LocalDate periodoFim, Integer duracaoMs, Integer tokensEntrada, boolean alertaContexto, boolean aceito,
		String erro, String usuarioNome) {

	/** Precisa da sessão aberta se o usuário for lido (associação LAZY). */
	public static ContextoSlmResumo de(ContextoSlm c) {
		return new ContextoSlmResumo(c.getId(), c.getGeradoEm(), c.getTipo(), c.getFinalidade(), c.getTentativa(),
				c.getModeloSlm(), c.getTemperatura(), c.getNumCtx(), c.getPeriodoInicio(), c.getPeriodoFim(),
				c.getDuracaoMs(), c.getTokensEntrada(), SlmService.alertaContexto(c.getTokensEntrada(), c.getNumCtx()),
				c.aceito(), c.getErro(), c.getUsuario() == null ? null : c.getUsuario().getNome());
	}

}

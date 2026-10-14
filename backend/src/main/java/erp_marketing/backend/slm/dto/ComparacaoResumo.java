package erp_marketing.backend.slm.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import erp_marketing.backend.slm.entity.StatusComparacao;

/** Comparação de modelos na listagem. */
public record ComparacaoResumo(Long id, LocalDateTime criadaEm, LocalDateTime concluidaEm, StatusComparacao status,
		List<String> modelos, int repeticoes, BigDecimal temperatura, int totalExecucoes, int executadas,
		PedidoComparacao pedido) {
}

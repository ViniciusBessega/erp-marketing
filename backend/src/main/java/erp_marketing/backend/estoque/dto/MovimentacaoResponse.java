package erp_marketing.backend.estoque.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.estoque.entity.TipoMovimentacao;

/** Uma linha do histórico de movimentações (RF23, RF25). */
public record MovimentacaoResponse(Long id, TipoMovimentacao tipo, int quantidade, LocalDateTime dataHora,
		String usuarioNome, Long vendaId, String observacao) {
}

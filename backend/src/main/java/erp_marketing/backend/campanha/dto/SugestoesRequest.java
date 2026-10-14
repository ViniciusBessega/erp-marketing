package erp_marketing.backend.campanha.dto;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import jakarta.validation.constraints.NotNull;

/** Pedido de sugestões à SLM (RF48). Sem canal, vale o padrão da loja; com categoria, só produtos dela. */
public record SugestoesRequest(
		@NotNull(message = "Escolha a loja.") Long lojaId,
		CanalAlvo canalAlvo,
		Long categoriaId) {
}

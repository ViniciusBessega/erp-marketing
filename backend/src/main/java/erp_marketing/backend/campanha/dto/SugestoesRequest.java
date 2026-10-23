package erp_marketing.backend.campanha.dto;

import erp_marketing.backend.campanha.entity.CanalAlvo;
import jakarta.validation.constraints.NotNull;

/**
 * Pedido de sugestões à SLM (RF48). Sem canal, vale o padrão da loja; com categoria, só produtos dela.
 *
 * @param comPromocao opcional: true = cada sugestão diz também se vale fazer promoção do produto e por quê
 */
public record SugestoesRequest(
		@NotNull(message = "Escolha a loja.") Long lojaId,
		CanalAlvo canalAlvo,
		Long categoriaId,
		Boolean comPromocao) {

	public boolean pedePromocao() {
		return Boolean.TRUE.equals(comPromocao);
	}

}

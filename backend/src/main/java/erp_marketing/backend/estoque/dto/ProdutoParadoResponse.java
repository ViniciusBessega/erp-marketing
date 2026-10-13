package erp_marketing.backend.estoque.dto;

import java.time.LocalDateTime;

/**
 * Produto parado (RF26): tem saldo na loja e não vende há "diasParado" dias.
 * ultimaVenda nula = nunca vendeu naquela loja (os dias contam da primeira movimentação).
 */
public record ProdutoParadoResponse(Long produtoId, String produtoNome, Long lojaId, String lojaNome, int saldo,
		LocalDateTime ultimaVenda, long diasParado) {
}

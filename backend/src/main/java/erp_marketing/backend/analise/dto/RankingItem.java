package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;

/** Produto ou categoria no ranking dos mais vendidos. Para categoria, "nome" é o caminho completo. */
public record RankingItem(Long id, String nome, long quantidade, BigDecimal receita) {
}

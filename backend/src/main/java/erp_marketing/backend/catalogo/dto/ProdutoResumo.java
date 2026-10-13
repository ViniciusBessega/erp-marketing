package erp_marketing.backend.catalogo.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Linha da listagem de produtos (sem imagens, RNF09). "saldo" é o saldo na loja filtrada ou,
 * sem filtro de loja, a soma das lojas que o usuário pode ver. "imagemPrincipalId" (nulo se não houver)
 * serve para a tela pedir a miniatura em /api/produtos/{id}/imagens/{imagemId}/miniatura.
 */
public record ProdutoResumo(Long id, String nome, Long categoriaId, String categoriaCaminho, BigDecimal preco,
		BigDecimal precoPromocional, LocalDate promocaoInicio, LocalDate promocaoFim, boolean emPromocao,
		boolean ativo, long saldo, Long imagemPrincipalId) {
}

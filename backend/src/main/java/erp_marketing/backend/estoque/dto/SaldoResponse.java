package erp_marketing.backend.estoque.dto;

import erp_marketing.backend.estoque.entity.Estoque;

/** Saldo de um produto numa loja (RF21, RF22, RF25). */
public record SaldoResponse(Long produtoId, String produtoNome, String categoriaCaminho, boolean produtoAtivo,
		Long lojaId, String lojaNome, int quantidade, int estoqueMinimo, boolean abaixoMinimo) {

	public static SaldoResponse de(Estoque e, String categoriaCaminho) {
		return new SaldoResponse(e.getProduto().getId(), e.getProduto().getNome(), categoriaCaminho,
				e.getProduto().isAtivo(), e.getLoja().getId(), e.getLoja().getNome(), e.getQuantidade(),
				e.getEstoqueMinimo(), e.abaixoDoMinimo());
	}

}

package erp_marketing.backend.venda.dto;

import java.math.BigDecimal;

import erp_marketing.backend.venda.entity.ItemVenda;
import erp_marketing.backend.venda.service.CalculadoraVenda;

/** Item da venda com o subtotal da linha (quantidade × preço − desconto). */
public record ItemVendaResponse(Long id, Long produtoId, String produtoNome, int quantidade, BigDecimal precoUnitario,
		BigDecimal desconto, BigDecimal subtotal) {

	public static ItemVendaResponse de(ItemVenda i) {
		return new ItemVendaResponse(i.getId(), i.getProduto().getId(), i.getProduto().getNome(), i.getQuantidade(),
				i.getPrecoUnitario(), i.getDesconto(),
				CalculadoraVenda.subtotal(i.getQuantidade(), i.getPrecoUnitario(), i.getDesconto()));
	}

}

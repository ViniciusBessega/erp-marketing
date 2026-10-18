package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import erp_marketing.backend.venda.entity.CanalVenda;
import erp_marketing.backend.venda.entity.StatusVenda;

/**
 * Uma linha do histórico de vendas de um produto: o item da venda, com a data, a loja e o canal da venda.
 * O histórico mostra também as vendas canceladas (com o status), para o usuário entender o que aconteceu;
 * elas nunca entram nos totais (RN07).
 *
 * @param total quantidade × preço unitário − desconto da linha
 */
public record ItemVendido(Long itemId, Long vendaId, LocalDateTime dataHora, Long lojaId, String lojaNome, CanalVenda canal,
		StatusVenda status, int quantidade, BigDecimal precoUnitario, BigDecimal desconto, BigDecimal total) {
}

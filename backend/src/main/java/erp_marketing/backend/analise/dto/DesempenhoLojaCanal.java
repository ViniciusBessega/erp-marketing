package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;

import erp_marketing.backend.venda.entity.CanalVenda;

/** Desempenho de uma loja num canal (RF37). */
public record DesempenhoLojaCanal(Long lojaId, String lojaNome, CanalVenda canal, long vendas, BigDecimal receita,
		BigDecimal ticketMedio) {
}

package erp_marketing.backend.analise.dto;

import java.math.BigDecimal;

/** Totais do período: número de vendas, unidades vendidas, receita e ticket médio (receita / vendas). */
public record ResumoVendas(long vendas, long quantidade, BigDecimal receita, BigDecimal ticketMedio) {
}

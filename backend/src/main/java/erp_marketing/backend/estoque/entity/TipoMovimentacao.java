package erp_marketing.backend.estoque.entity;

/**
 * Tipos de movimentação de estoque (RF23). Valores idênticos ao CHECK ck_movimentacao_tipo.
 * Sinal da quantidade: ENTRADA e DEVOLUCAO_CANCELAMENTO positivas, SAIDA_VENDA negativa, AJUSTE qualquer.
 */
public enum TipoMovimentacao {
	ENTRADA,
	SAIDA_VENDA,
	AJUSTE,
	DEVOLUCAO_CANCELAMENTO
}

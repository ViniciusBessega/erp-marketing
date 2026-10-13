package erp_marketing.backend.venda.entity;

/** Forma de pagamento (RF31). Valores idênticos ao CHECK ck_venda_forma_pagamento. */
public enum FormaPagamento {
	DINHEIRO,
	PIX,
	DEBITO,
	CREDITO,
	BOLETO,
	OUTRO
}

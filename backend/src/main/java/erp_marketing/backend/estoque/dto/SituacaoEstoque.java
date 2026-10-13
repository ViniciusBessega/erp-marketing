package erp_marketing.backend.estoque.dto;

/** Filtro de situação de estoque numa loja (RF20, RF22). */
public enum SituacaoEstoque {
	/** Sem saldo (zero ou sem linha de estoque). */
	SEM_SALDO,
	/** Saldo abaixo do estoque mínimo definido. */
	ABAIXO_MINIMO,
	/** Saldo maior que zero. */
	COM_SALDO
}

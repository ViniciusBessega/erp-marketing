package erp_marketing.backend.comum.erro;

/**
 * Regra de negócio violada. Vira HTTP 422 com a mensagem em português.
 */
public class NegocioException extends RuntimeException {

	public NegocioException(String mensagem) {
		super(mensagem);
	}

}

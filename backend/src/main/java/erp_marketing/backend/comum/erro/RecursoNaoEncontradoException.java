package erp_marketing.backend.comum.erro;

/**
 * Registro procurado não existe. Vira HTTP 404.
 */
public class RecursoNaoEncontradoException extends RuntimeException {

	public RecursoNaoEncontradoException(String mensagem) {
		super(mensagem);
	}

}

package erp_marketing.backend.slm.cliente;

import org.springframework.http.HttpStatus;

/**
 * A SLM não deu uma resposta aproveitável: Ollama fora do ar, tempo esgotado, modelo não instalado ou resposta
 * fora do formato mesmo depois da nova tentativa. O status HTTP vai junto para o tratador de erros.
 */
public class FalhaSlmException extends RuntimeException {

	private final HttpStatus status;

	public FalhaSlmException(HttpStatus status, String mensagem) {
		super(mensagem);
		this.status = status;
	}

	public HttpStatus getStatus() {
		return status;
	}

}

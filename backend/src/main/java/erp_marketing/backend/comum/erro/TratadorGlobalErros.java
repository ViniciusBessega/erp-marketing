package erp_marketing.backend.comum.erro;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import erp_marketing.backend.iaexterna.FalhaIaExternaException;
import erp_marketing.backend.slm.cliente.FalhaSlmException;

/**
 * Converte as exceções em respostas no formato ProblemDetail (RFC 9457), com mensagens em português.
 * Herda de ResponseEntityExceptionHandler, que já trata os erros padrão do Spring MVC.
 */
@RestControllerAdvice
public class TratadorGlobalErros extends ResponseEntityExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(TratadorGlobalErros.class);

	@ExceptionHandler(NegocioException.class)
	ProblemDetail negocio(NegocioException ex) {
		return problema(HttpStatus.UNPROCESSABLE_CONTENT, "Regra de negócio", ex.getMessage());
	}

	@ExceptionHandler(RecursoNaoEncontradoException.class)
	ProblemDetail naoEncontrado(RecursoNaoEncontradoException ex) {
		return problema(HttpStatus.NOT_FOUND, "Não encontrado", ex.getMessage());
	}

	/** A IA interna (Ollama) não respondeu, demorou demais ou devolveu respostas fora do formato. */
	@ExceptionHandler(FalhaSlmException.class)
	ProblemDetail slm(FalhaSlmException ex) {
		return problema(ex.getStatus(), "IA interna", ex.getMessage());
	}

	/** A IA externa não entregou o conteúdo (chave, cota, tempo esgotado...). */
	@ExceptionHandler(FalhaIaExternaException.class)
	ProblemDetail iaExterna(FalhaIaExternaException ex) {
		return problema(ex.getStatus(), "IA externa", ex.getMessage());
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ProblemDetail integridade(DataIntegrityViolationException ex) {
		return problema(HttpStatus.CONFLICT, "Conflito com os dados existentes", TradutorConstraint.traduzir(ex));
	}

	@ExceptionHandler(AuthenticationException.class)
	ProblemDetail autenticacao(AuthenticationException ex) {
		return problema(HttpStatus.UNAUTHORIZED, "Não autenticado", ex.getMessage());
	}

	// Necessário porque o @PreAuthorize lança a exceção dentro do controller,
	// e sem este handler ela cairia no tratamento genérico (500).
	@ExceptionHandler(AccessDeniedException.class)
	ProblemDetail acessoNegado(AccessDeniedException ex) {
		return problema(HttpStatus.FORBIDDEN, "Acesso negado", "Você não tem permissão para esta operação.");
	}

	@ExceptionHandler(Exception.class)
	ProblemDetail inesperado(Exception ex) {
		log.error("Erro inesperado", ex);
		return problema(HttpStatus.INTERNAL_SERVER_ERROR, "Erro inesperado",
				"Ocorreu um erro inesperado. Tente novamente ou contate o suporte.");
	}

	/** Erros de Bean Validation (@Valid): devolve a lista de campos com problema. */
	@Override
	protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		List<Map<String, String>> erros = ex.getBindingResult().getFieldErrors().stream()
				.map(e -> Map.of("campo", e.getField(), "mensagem", String.valueOf(e.getDefaultMessage())))
				.toList();
		ProblemDetail problema = problema(HttpStatus.BAD_REQUEST, "Dados inválidos",
				"Verifique os campos informados.");
		problema.setProperty("errors", erros);
		return ResponseEntity.badRequest().body(problema);
	}

	@Override
	protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return ResponseEntity.badRequest().body(problema(HttpStatus.BAD_REQUEST, "Dados inválidos",
				"O corpo da requisição está mal formado ou contém um valor não permitido."));
	}

	@Override
	protected ResponseEntity<Object> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex,
			HttpHeaders headers, HttpStatusCode status, WebRequest request) {
		return ResponseEntity.status(HttpStatus.CONTENT_TOO_LARGE).body(problema(HttpStatus.CONTENT_TOO_LARGE,
				"Arquivo muito grande", "A imagem deve ter no máximo 5 MB."));
	}

	private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
		ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
		problema.setTitle(titulo);
		return problema;
	}

}

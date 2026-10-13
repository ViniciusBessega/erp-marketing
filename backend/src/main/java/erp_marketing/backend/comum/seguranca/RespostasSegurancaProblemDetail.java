package erp_marketing.backend.comum.seguranca;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import tools.jackson.databind.json.JsonMapper;

/**
 * Respostas 401 e 403 geradas pelos filtros do Spring Security (antes de chegar aos controllers),
 * no mesmo formato ProblemDetail usado no resto da API.
 */
@Component
public class RespostasSegurancaProblemDetail implements AuthenticationEntryPoint, AccessDeniedHandler {

	private final JsonMapper jsonMapper;

	public RespostasSegurancaProblemDetail(JsonMapper jsonMapper) {
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		escrever(request, response, HttpStatus.UNAUTHORIZED, "Não autenticado",
				"Faça login para acessar este recurso. A sessão pode ter expirado.");
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		escrever(request, response, HttpStatus.FORBIDDEN, "Acesso negado",
				"Você não tem permissão para esta operação.");
	}

	private void escrever(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
			String titulo, String detalhe) throws IOException {
		Map<String, Object> corpo = new LinkedHashMap<>();
		corpo.put("type", "about:blank");
		corpo.put("title", titulo);
		corpo.put("status", status.value());
		corpo.put("detail", detalhe);
		corpo.put("instance", request.getRequestURI());
		response.setStatus(status.value());
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		response.setCharacterEncoding("UTF-8");
		jsonMapper.writeValue(response.getOutputStream(), corpo);
	}

}

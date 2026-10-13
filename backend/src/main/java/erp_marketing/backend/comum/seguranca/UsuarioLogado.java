package erp_marketing.backend.comum.seguranca;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Acesso ao usuário autenticado na requisição atual (o id está no claim "sub" do JWT).
 */
public final class UsuarioLogado {

	private UsuarioLogado() {
	}

	public static Long id() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		if (auth instanceof JwtAuthenticationToken token) {
			return Long.valueOf(token.getToken().getSubject());
		}
		throw new IllegalStateException("Nenhum usuário autenticado na requisição.");
	}

}

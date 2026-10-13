package erp_marketing.backend.comum.seguranca;

import java.util.List;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.acesso.repository.UsuarioRepository;

/**
 * Transforma o JWT recebido em uma autenticação do Spring Security.
 * A cada requisição o usuário é lido do banco: se foi desativado, perde o acesso na hora,
 * e o perfil usado é o do banco (não o do token), então um rebaixamento também vale na hora.
 */
@Component
public class ConversorJwtUsuario implements Converter<Jwt, AbstractAuthenticationToken> {

	private final UsuarioRepository usuarioRepository;

	public ConversorJwtUsuario(UsuarioRepository usuarioRepository) {
		this.usuarioRepository = usuarioRepository;
	}

	@Override
	public AbstractAuthenticationToken convert(Jwt jwt) {
		Long id = Long.valueOf(jwt.getSubject());
		Usuario usuario = usuarioRepository.findById(id)
				.filter(Usuario::isAtivo)
				.orElseThrow(() -> new DisabledException("Usuário inexistente ou desativado."));
		var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getPerfil().name()));
		return new JwtAuthenticationToken(jwt, authorities, usuario.getLogin());
	}

}

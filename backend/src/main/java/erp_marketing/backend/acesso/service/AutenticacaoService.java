package erp_marketing.backend.acesso.service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.dto.LoginRequest;
import erp_marketing.backend.acesso.dto.LoginResponse;
import erp_marketing.backend.acesso.dto.UsuarioResponse;
import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.acesso.repository.UsuarioRepository;

/** Login (RF01): confere a senha com BCrypt e emite o JWT. */
@Service
public class AutenticacaoService {

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final JwtEncoder jwtEncoder;
	private final long expiracaoHoras;

	public AutenticacaoService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
			JwtEncoder jwtEncoder, @Value("${app.jwt.expiracao-horas}") long expiracaoHoras) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.jwtEncoder = jwtEncoder;
		this.expiracaoHoras = expiracaoHoras;
	}

	@Transactional(readOnly = true)
	public LoginResponse login(LoginRequest request) {
		// Mesma mensagem para login inexistente, senha errada ou usuário desativado,
		// para não revelar quais logins existem.
		Usuario usuario = usuarioRepository.findByLogin(request.login())
				.filter(Usuario::isAtivo)
				.filter(u -> passwordEncoder.matches(request.senha(), u.getSenhaHash()))
				.orElseThrow(() -> new BadCredentialsException("Login ou senha inválidos, ou usuário desativado."));

		Instant agora = Instant.now();
		Instant expiraEm = agora.plus(expiracaoHoras, ChronoUnit.HOURS);
		JwtClaimsSet claims = JwtClaimsSet.builder()
				.issuer("erp-marketing")
				.subject(usuario.getId().toString())
				.issuedAt(agora)
				.expiresAt(expiraEm)
				.claim("login", usuario.getLogin())
				.claim("nome", usuario.getNome())
				// informativo para o front; a autorização usa o perfil lido do banco (ConversorJwtUsuario)
				.claim("perfil", usuario.getPerfil().name())
				.build();
		JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
		String token = jwtEncoder.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
		return new LoginResponse(token, expiraEm, UsuarioResponse.de(usuario));
	}

}

package erp_marketing.backend.comum.seguranca;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Segurança da API: sem sessão (stateless), autenticação por JWT HS256 emitido pelo próprio back
 * e controle por perfil com @PreAuthorize nos controllers (RNF06).
 */
@Configuration
@EnableMethodSecurity
public class SegurancaConfig {

	private static final int TAMANHO_MINIMO_SEGREDO = 32; // 256 bits, exigido pelo HS256

	@Bean
	SecurityFilterChain filtroSeguranca(HttpSecurity http, ConversorJwtUsuario conversor,
			RespostasSegurancaProblemDetail respostas) throws Exception {
		http
				.csrf(csrf -> csrf.disable()) // API sem cookies: o token vai no cabeçalho Authorization
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.authorizeHttpRequests(rotas -> rotas
						.requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
						.requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
						// Ícones do site e manifest: o navegador os busca sem token (IconeController)
						.requestMatchers(HttpMethod.GET, "/api/publico/**").permitAll()
						.requestMatchers("/api/**").authenticated()
						.anyRequest().permitAll()) // páginas do front (etapa 10) e /error
				.oauth2ResourceServer(rs -> rs
						.jwt(jwt -> jwt.jwtAuthenticationConverter(conversor))
						.authenticationEntryPoint(respostas))
				.exceptionHandling(e -> e
						.authenticationEntryPoint(respostas)
						.accessDeniedHandler(respostas));
		return http.build();
	}

	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

	@Bean
	SecretKey chaveJwt(@Value("${app.jwt.secret}") String segredo) {
		if (segredo == null || segredo.getBytes(StandardCharsets.UTF_8).length < TAMANHO_MINIMO_SEGREDO) {
			throw new IllegalStateException("A variável de ambiente JWT_SECRET não está definida ou tem menos de "
					+ TAMANHO_MINIMO_SEGREDO + " caracteres. Defina-a no arquivo .env ou no ambiente.");
		}
		return new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
	}

	@Bean
	JwtEncoder jwtEncoder(SecretKey chaveJwt) {
		return NimbusJwtEncoder.withSecretKey(chaveJwt).algorithm(MacAlgorithm.HS256).build();
	}

	@Bean
	JwtDecoder jwtDecoder(SecretKey chaveJwt) {
		return NimbusJwtDecoder.withSecretKey(chaveJwt).macAlgorithm(MacAlgorithm.HS256).build();
	}

}

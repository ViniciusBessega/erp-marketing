package erp_marketing.backend.acesso;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.entity.Perfil;
import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.acesso.repository.UsuarioRepository;

/**
 * Na inicialização, se não existir nenhum usuário, cria um Administrador com o login e a senha
 * de app.admin.login / app.admin.senha (variáveis ADMIN_LOGIN / ADMIN_SENHA).
 */
@Component
public class AdminInicial implements ApplicationRunner {

	private static final Logger log = LoggerFactory.getLogger(AdminInicial.class);

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;
	private final String login;
	private final String senha;

	public AdminInicial(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
			@Value("${app.admin.login}") String login, @Value("${app.admin.senha}") String senha) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
		this.login = login;
		this.senha = senha;
	}

	@Override
	@Transactional
	public void run(ApplicationArguments args) {
		if (usuarioRepository.count() > 0) {
			return;
		}
		Usuario admin = new Usuario();
		admin.setNome("Administrador");
		admin.setLogin(login);
		admin.setSenhaHash(passwordEncoder.encode(senha));
		admin.setPerfil(Perfil.ADMINISTRADOR);
		usuarioRepository.save(admin);
		// A senha nunca vai para o log
		log.warn("Usuário administrador inicial '{}' criado. TROQUE A SENHA no primeiro acesso (menu Minha senha).",
				login);
	}

}

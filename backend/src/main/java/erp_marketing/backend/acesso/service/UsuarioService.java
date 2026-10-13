package erp_marketing.backend.acesso.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.dto.UsuarioCriacaoRequest;
import erp_marketing.backend.acesso.dto.UsuarioEdicaoRequest;
import erp_marketing.backend.acesso.dto.UsuarioResponse;
import erp_marketing.backend.acesso.entity.Perfil;
import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.comum.erro.NegocioException;
import erp_marketing.backend.comum.erro.RecursoNaoEncontradoException;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import jakarta.persistence.criteria.Predicate;

/** Cadastro de usuários (RF02) e senhas (RF05). */
@Service
public class UsuarioService {

	private final UsuarioRepository usuarioRepository;
	private final PasswordEncoder passwordEncoder;

	public UsuarioService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
		this.usuarioRepository = usuarioRepository;
		this.passwordEncoder = passwordEncoder;
	}

	@Transactional(readOnly = true)
	public Page<UsuarioResponse> listar(String nome, Perfil perfil, Boolean ativo, Pageable pageable) {
		// Monta o WHERE só com os filtros informados
		Specification<Usuario> filtro = (root, query, cb) -> {
			List<Predicate> condicoes = new ArrayList<>();
			if (nome != null && !nome.isBlank()) {
				condicoes.add(cb.like(cb.lower(root.get("nome")), "%" + nome.trim().toLowerCase() + "%"));
			}
			if (perfil != null) {
				condicoes.add(cb.equal(root.get("perfil"), perfil));
			}
			if (ativo != null) {
				condicoes.add(cb.equal(root.get("ativo"), ativo));
			}
			return cb.and(condicoes.toArray(Predicate[]::new));
		};
		return usuarioRepository.findAll(filtro, pageable).map(UsuarioResponse::de);
	}

	@Transactional(readOnly = true)
	public UsuarioResponse buscar(Long id) {
		return UsuarioResponse.de(obter(id));
	}

	@Transactional
	public UsuarioResponse criar(UsuarioCriacaoRequest request) {
		Usuario usuario = new Usuario();
		usuario.setNome(request.nome().trim());
		usuario.setLogin(request.login().trim());
		usuario.setSenhaHash(passwordEncoder.encode(request.senha()));
		usuario.setPerfil(request.perfil());
		// saveAndFlush: o INSERT acontece aqui, e um login repetido (uk_usuario_login)
		// vira DataIntegrityViolationException, traduzida pelo TratadorGlobalErros
		return UsuarioResponse.de(usuarioRepository.saveAndFlush(usuario));
	}

	@Transactional
	public UsuarioResponse editar(Long id, UsuarioEdicaoRequest request) {
		Usuario usuario = obter(id);
		boolean deixaDeSerAdmin = usuario.getPerfil() == Perfil.ADMINISTRADOR
				&& request.perfil() != Perfil.ADMINISTRADOR;
		if (deixaDeSerAdmin && usuario.isAtivo()) {
			garantirOutroAdministradorAtivo();
		}
		usuario.setNome(request.nome().trim());
		usuario.setLogin(request.login().trim());
		usuario.setPerfil(request.perfil());
		return UsuarioResponse.de(usuarioRepository.saveAndFlush(usuario));
	}

	@Transactional
	public UsuarioResponse desativar(Long id) {
		Usuario usuario = obter(id);
		if (usuario.getId().equals(UsuarioLogado.id())) {
			throw new NegocioException("Você não pode desativar o seu próprio usuário.");
		}
		if (usuario.isAtivo() && usuario.getPerfil() == Perfil.ADMINISTRADOR) {
			garantirOutroAdministradorAtivo();
		}
		usuario.setAtivo(false);
		return UsuarioResponse.de(usuario);
	}

	@Transactional
	public UsuarioResponse ativar(Long id) {
		Usuario usuario = obter(id);
		usuario.setAtivo(true);
		return UsuarioResponse.de(usuario);
	}

	/** RF05: o Administrador redefine a senha de qualquer usuário. */
	@Transactional
	public void redefinirSenha(Long id, String novaSenha) {
		obter(id).setSenhaHash(passwordEncoder.encode(novaSenha));
	}

	/** RF05: cada usuário troca a própria senha, informando a atual. */
	@Transactional
	public void trocarPropriaSenha(String senhaAtual, String novaSenha) {
		Usuario usuario = obter(UsuarioLogado.id());
		if (!passwordEncoder.matches(senhaAtual, usuario.getSenhaHash())) {
			throw new NegocioException("A senha atual está incorreta.");
		}
		usuario.setSenhaHash(passwordEncoder.encode(novaSenha));
	}

	@Transactional(readOnly = true)
	public UsuarioResponse usuarioLogado() {
		return UsuarioResponse.de(obter(UsuarioLogado.id()));
	}

	private Usuario obter(Long id) {
		return usuarioRepository.findById(id)
				.orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + id + " não encontrado."));
	}

	/** O sistema nunca pode ficar sem nenhum Administrador ativo. */
	private void garantirOutroAdministradorAtivo() {
		if (usuarioRepository.countByPerfilAndAtivoTrue(Perfil.ADMINISTRADOR) <= 1) {
			throw new NegocioException("O sistema precisa ter ao menos um Administrador ativo.");
		}
	}

}

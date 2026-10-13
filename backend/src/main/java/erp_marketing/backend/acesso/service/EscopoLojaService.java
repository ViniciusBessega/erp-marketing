package erp_marketing.backend.acesso.service;

import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import erp_marketing.backend.acesso.repository.UsuarioRepository;
import erp_marketing.backend.comum.seguranca.UsuarioLogado;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.repository.LojaRepository;

/**
 * Escopo de lojas do usuário logado (RF04, RN25): o Administrador acessa todas as lojas;
 * o Operador só as lojas vinculadas a ele em usuario_loja.
 */
@Service
public class EscopoLojaService {

	private final UsuarioRepository usuarioRepository;
	private final LojaRepository lojaRepository;

	public EscopoLojaService(UsuarioRepository usuarioRepository, LojaRepository lojaRepository) {
		this.usuarioRepository = usuarioRepository;
		this.lojaRepository = lojaRepository;
	}

	public boolean acessaTodasAsLojas() {
		Authentication auth = SecurityContextHolder.getContext().getAuthentication();
		return auth != null && auth.getAuthorities().stream()
				.anyMatch(a -> "ROLE_ADMINISTRADOR".equals(a.getAuthority()));
	}

	/** Ids das lojas vinculadas ao Operador logado. Só faz sentido quando acessaTodasAsLojas() é false. */
	@Transactional(readOnly = true)
	public Set<Long> lojasDoOperador() {
		return usuarioRepository.findById(UsuarioLogado.id())
				.map(u -> u.getLojas().stream().map(Loja::getId).collect(Collectors.toSet()))
				.orElse(Set.of());
	}

	/** Ids de todas as lojas que o usuário pode ver (Administrador: todas; Operador: as vinculadas). */
	@Transactional(readOnly = true)
	public Set<Long> lojasVisiveis() {
		if (!acessaTodasAsLojas()) {
			return lojasDoOperador();
		}
		return lojaRepository.findAll().stream().map(Loja::getId).collect(Collectors.toSet());
	}

	/** Recusa (403) o acesso a uma loja que não está no escopo do usuário. */
	public void verificarAcesso(Long lojaId) {
		if (!acessaTodasAsLojas() && !lojasDoOperador().contains(lojaId)) {
			throw new AccessDeniedException("Você não tem acesso a esta loja.");
		}
	}

}

package erp_marketing.backend.acesso.dto;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import erp_marketing.backend.acesso.entity.Perfil;
import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.loja.dto.LojaResumo;

/** Usuário com as lojas vinculadas (só relevantes para o Operador; o Administrador acessa todas). */
public record UsuarioResponse(Long id, String nome, String login, Perfil perfil, boolean ativo,
		LocalDateTime criadoEm, List<LojaResumo> lojas) {

	public static UsuarioResponse de(Usuario u) {
		List<LojaResumo> lojas = u.getLojas().stream()
				.map(LojaResumo::de)
				.sorted(Comparator.comparing(LojaResumo::nome))
				.toList();
		return new UsuarioResponse(u.getId(), u.getNome(), u.getLogin(), u.getPerfil(), u.isAtivo(), u.getCriadoEm(),
				lojas);
	}

}

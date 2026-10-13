package erp_marketing.backend.acesso.dto;

import java.time.LocalDateTime;

import erp_marketing.backend.acesso.entity.Perfil;
import erp_marketing.backend.acesso.entity.Usuario;

public record UsuarioResponse(Long id, String nome, String login, Perfil perfil, boolean ativo,
		LocalDateTime criadoEm) {

	public static UsuarioResponse de(Usuario u) {
		return new UsuarioResponse(u.getId(), u.getNome(), u.getLogin(), u.getPerfil(), u.isAtivo(), u.getCriadoEm());
	}

}

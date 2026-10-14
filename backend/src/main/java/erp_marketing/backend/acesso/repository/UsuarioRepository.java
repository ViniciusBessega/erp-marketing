package erp_marketing.backend.acesso.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import erp_marketing.backend.acesso.entity.Perfil;
import erp_marketing.backend.acesso.entity.Usuario;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>, JpaSpecificationExecutor<Usuario> {

	Optional<Usuario> findByLogin(String login);

	long countByPerfilAndAtivoTrue(Perfil perfil);

	/** O usuário ativo mais antigo do perfil (a rotina das datas comemorativas cria as campanhas em nome dele). */
	Optional<Usuario> findFirstByPerfilAndAtivoTrueOrderByIdAsc(Perfil perfil);

}

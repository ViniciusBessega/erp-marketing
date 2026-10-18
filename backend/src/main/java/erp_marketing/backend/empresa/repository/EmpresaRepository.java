package erp_marketing.backend.empresa.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.empresa.entity.Empresa;

public interface EmpresaRepository extends JpaRepository<Empresa, Short> {

	/** A empresa tem logo cadastrado? Sem carregar os bytes. */
	@Query("select count(e) > 0 from Empresa e where e.logoMime is not null")
	boolean temLogo();

}

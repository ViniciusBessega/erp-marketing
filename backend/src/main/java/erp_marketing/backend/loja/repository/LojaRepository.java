package erp_marketing.backend.loja.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import erp_marketing.backend.loja.entity.Loja;

public interface LojaRepository extends JpaRepository<Loja, Long>, JpaSpecificationExecutor<Loja> {

	List<Loja> findByAtivoTrueOrderByNome();

	List<Loja> findByAtivoTrueAndIdInOrderByNome(Collection<Long> ids);

}

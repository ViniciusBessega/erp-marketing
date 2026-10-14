package erp_marketing.backend.slm.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import erp_marketing.backend.slm.entity.ContextoSlm;
import erp_marketing.backend.slm.entity.FinalidadeContexto;

public interface ContextoSlmRepository extends JpaRepository<ContextoSlm, Long>, JpaSpecificationExecutor<ContextoSlm> {

	/** O envio aceito mais recente de uma finalidade (ex.: a última carga inicial que deu certo). */
	Optional<ContextoSlm> findFirstByFinalidadeAndRespostaIsNotNullAndErroIsNullOrderByIdDesc(
			FinalidadeContexto finalidade);

	/** Se já houve algum envio desta finalidade, com sucesso ou não. */
	boolean existsByFinalidade(FinalidadeContexto finalidade);

}

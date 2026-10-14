package erp_marketing.backend.slm.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import erp_marketing.backend.slm.entity.ComparacaoSlmResultado;

public interface ComparacaoSlmResultadoRepository extends JpaRepository<ComparacaoSlmResultado, Long> {

	Optional<ComparacaoSlmResultado> findByIdAndComparacaoId(Long id, Long comparacaoId);

}

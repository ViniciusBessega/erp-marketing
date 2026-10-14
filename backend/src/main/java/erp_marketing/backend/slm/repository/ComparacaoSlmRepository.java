package erp_marketing.backend.slm.repository;

import java.time.LocalDateTime;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.slm.entity.ComparacaoSlm;

public interface ComparacaoSlmRepository extends JpaRepository<ComparacaoSlm, Long> {

	/** Ao ligar o sistema: comparações que rodavam quando ele foi desligado passam a "interrompida". */
	@Modifying
	@Query("""
			update ComparacaoSlm c set c.status = erp_marketing.backend.slm.entity.StatusComparacao.INTERROMPIDA,
			c.concluidaEm = :agora where c.status = erp_marketing.backend.slm.entity.StatusComparacao.EM_ANDAMENTO""")
	int interromperEmAndamento(LocalDateTime agora);

}

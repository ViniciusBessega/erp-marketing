package erp_marketing.backend.campanha.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.campanha.dto.ChamadaApiResumo;
import erp_marketing.backend.campanha.entity.ChamadaApiExterna;

public interface ChamadaApiExternaRepository extends JpaRepository<ChamadaApiExterna, Long> {

	/** RF58: chamadas da campanha, da mais nova para a mais antiga. */
	@Query("""
			select new erp_marketing.backend.campanha.dto.ChamadaApiResumo(c.id, c.dataHora, c.provedor, c.duracaoMs,
			c.sucesso, c.mensagemErro)
			from ChamadaApiExterna c where c.campanha.id = :campanhaId order by c.dataHora desc, c.id desc""")
	List<ChamadaApiResumo> listar(Long campanhaId);

	long countByCampanhaId(Long campanhaId);

}

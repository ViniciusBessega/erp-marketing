package erp_marketing.backend.campanha.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.campanha.entity.Campanha;
import erp_marketing.backend.campanha.entity.ResultadoCampanha;

public interface ResultadoCampanhaRepository extends JpaRepository<ResultadoCampanha, Long> {

	/** RF61: todos os resultados, já com a campanha, a loja, o produto e a categoria dele. */
	@Query("""
			select r from ResultadoCampanha r join fetch r.campanha c join fetch c.loja
			join fetch c.produto p join fetch p.categoria
			order by c.publicadaEm desc""")
	List<ResultadoCampanha> listarComCampanha();

	/** Campanhas publicadas ainda sem resultado: a janela pode não ter acabado ou a rotina ainda não passou. */
	@Query("""
			select c from Campanha c join fetch c.loja
			where c.status = erp_marketing.backend.campanha.entity.StatusCampanha.PUBLICADA
			  and not exists (select 1 from ResultadoCampanha r where r.campanha = c)
			order by c.publicadaEm""")
	List<Campanha> listarPublicadasSemResultado();

}

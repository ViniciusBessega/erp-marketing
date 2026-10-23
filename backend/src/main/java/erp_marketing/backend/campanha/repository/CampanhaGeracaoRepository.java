package erp_marketing.backend.campanha.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.campanha.dto.GeracaoResumo;
import erp_marketing.backend.campanha.entity.CampanhaGeracao;

public interface CampanhaGeracaoRepository extends JpaRepository<CampanhaGeracao, Long> {

	/** Gerações da campanha SEM os bytes da imagem (RNF09), da mais nova para a mais antiga. */
	@Query("""
			select new erp_marketing.backend.campanha.dto.GeracaoResumo(g.id, g.criadaEm, g.promptEnviado,
			g.legendaGerada, g.imagemMime, g.selecionada, g.chamadaApi.id,
			case when g.imagemSemLogo is not null then true else false end, g.logoPosicao, g.logoTamanho,
			g.logoVariante, g.etiquetaPosicao)
			from CampanhaGeracao g where g.campanha.id = :campanhaId order by g.criadaEm desc, g.id desc""")
	List<GeracaoResumo> listar(Long campanhaId);

	/** Com os bytes: só para devolver a imagem. */
	Optional<CampanhaGeracao> findByIdAndCampanhaId(Long id, Long campanhaId);

	boolean existsByIdAndCampanhaId(Long id, Long campanhaId);

	/** Com os bytes: só para o download (RF56). */
	Optional<CampanhaGeracao> findByCampanhaIdAndSelecionadaTrue(Long campanhaId);

	/**
	 * Tira a seleção da campanha. Fica num UPDATE separado do que marca a nova porque o PostgreSQL confere o índice
	 * único parcial linha a linha: trocar as duas num comando só poderia acusar duas selecionadas no meio do caminho.
	 */
	@Modifying(flushAutomatically = true)
	@Query("update CampanhaGeracao g set g.selecionada = false where g.campanha.id = :campanhaId and g.selecionada = true")
	int desmarcar(Long campanhaId);

	@Modifying(flushAutomatically = true)
	@Query("update CampanhaGeracao g set g.selecionada = true where g.id = :id and g.campanha.id = :campanhaId")
	int marcar(Long id, Long campanhaId);

}

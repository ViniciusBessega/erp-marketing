package erp_marketing.backend.campanha.repository;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.campanha.entity.Campanha;

public interface CampanhaRepository extends JpaRepository<Campanha, Long>, JpaSpecificationExecutor<Campanha> {

	/** Listagem: já traz loja, produto e data comemorativa, para não fazer uma consulta por linha. */
	@Override
	@EntityGraph(attributePaths = { "loja", "produto", "dataComemorativa" })
	Page<Campanha> findAll(Specification<Campanha> especificacao, Pageable pageable);

	/** Detalhe: tudo o que a tela mostra. */
	@Query("""
			select c from Campanha c join fetch c.loja join fetch c.produto join fetch c.criadaPor
			left join fetch c.categoria left join fetch c.dataComemorativa left join fetch c.contextoSlm
			left join fetch c.aprovadaPor
			where c.id = :id""")
	Optional<Campanha> buscarDetalhe(Long id);

	/**
	 * RF44 sem duplicar: já existe campanha desta data comemorativa nesta loja criada desde o início da janela da
	 * ocorrência? Conta qualquer situação, inclusive descartada (o usuário já decidiu sobre ela).
	 */
	boolean existsByDataComemorativaIdAndLojaIdAndCriadaEmGreaterThanEqual(Long dataComemorativaId, Long lojaId,
			LocalDateTime desde);

}

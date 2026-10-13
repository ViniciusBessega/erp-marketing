package erp_marketing.backend.importacao.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.importacao.entity.Importacao;
import erp_marketing.backend.importacao.entity.StatusImportacao;
import erp_marketing.backend.importacao.entity.TipoImportacao;
import jakarta.persistence.LockModeType;

public interface ImportacaoRepository extends JpaRepository<Importacao, Long> {

	/** Histórico com filtros opcionais (nulo = todos). O usuário vem na mesma consulta. */
	@EntityGraph(attributePaths = "usuario")
	@Query("""
			select i from Importacao i
			where (:tipo is null or i.tipo = :tipo) and (:status is null or i.status = :status)""")
	Page<Importacao> listar(TipoImportacao tipo, StatusImportacao status, Pageable pageable);

	/**
	 * Trava a importação até o fim da transação: duas confirmações simultâneas não gravam os dados duas vezes
	 * (a segunda espera e já encontra o status CONFIRMADA).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select i from Importacao i where i.id = :id")
	Optional<Importacao> buscarParaAtualizar(Long id);

}

package erp_marketing.backend.venda.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.venda.entity.Venda;
import jakarta.persistence.LockModeType;

public interface VendaRepository extends JpaRepository<Venda, Long>, JpaSpecificationExecutor<Venda> {

	/** Dos códigos informados, os que já pertencem a alguma venda importada (V4). */
	@Query("select v.codigoImportacao from Venda v where v.codigoImportacao in :codigos")
	List<String> codigosJaImportados(Collection<String> codigos);

	/**
	 * Listagem com filtros. O @EntityGraph traz loja, cliente, plataforma e usuário na mesma consulta,
	 * em vez de uma consulta extra por linha da página.
	 */
	@Override
	@EntityGraph(attributePaths = { "loja", "cliente", "plataformaOnline", "usuario" })
	Page<Venda> findAll(Specification<Venda> spec, Pageable pageable);

	/**
	 * Busca a venda travando a linha até o fim da transação: dois cancelamentos ao mesmo tempo não conseguem
	 * devolver o estoque duas vezes (o segundo espera e já encontra a venda cancelada).
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select v from Venda v where v.id = :id")
	Optional<Venda> buscarParaAtualizar(Long id);

}

package erp_marketing.backend.estoque.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.estoque.entity.Estoque;
import erp_marketing.backend.estoque.entity.EstoqueId;
import jakarta.persistence.LockModeType;

public interface EstoqueRepository extends JpaRepository<Estoque, EstoqueId>, JpaSpecificationExecutor<Estoque> {

	/**
	 * Lê a linha travada (SELECT ... FOR UPDATE) até o fim da transação: se duas vendas do mesmo produto
	 * acontecerem ao mesmo tempo, a segunda espera a primeira terminar e enxerga o saldo já baixado.
	 */
	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select e from Estoque e where e.id = :id")
	Optional<Estoque> buscarParaAtualizar(EstoqueId id);

	/** Saldos de um produto nas lojas, com a loja já carregada. */
	@Query("select e from Estoque e join fetch e.loja where e.id.produtoId = :produtoId order by e.loja.nome")
	List<Estoque> findByProdutoId(Long produtoId);

	/** Soma do saldo por produto, considerando só as lojas informadas: cada linha é [produtoId, soma]. */
	@Query("""
			select e.id.produtoId, sum(e.quantidade) from Estoque e
			where e.id.produtoId in :produtoIds and e.id.lojaId in :lojaIds group by e.id.produtoId""")
	List<Object[]> somarPorProduto(Collection<Long> produtoIds, Collection<Long> lojaIds);

	/** Quantos produtos estão abaixo do mínimo nas lojas informadas (RF22). */
	@Query("""
			select count(e) from Estoque e
			where e.id.lojaId in :lojaIds and e.estoqueMinimo > 0 and e.quantidade < e.estoqueMinimo
			and e.produto.ativo = true and e.loja.ativo = true""")
	long contarAbaixoDoMinimo(Collection<Long> lojaIds);

}

package erp_marketing.backend.catalogo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.catalogo.entity.Produto;

public interface ProdutoRepository extends JpaRepository<Produto, Long>, JpaSpecificationExecutor<Produto> {

	boolean existsByCategoriaId(Long categoriaId);

	/** Quantidade de produtos por categoria: cada linha é [categoriaId, quantidade]. */
	@Query("select p.categoria.id, count(p) from Produto p group by p.categoria.id")
	List<Object[]> contarPorCategoria();

	/** Nome e categoria de todos os produtos (importação CSV): cada linha é [nome, categoriaId]. */
	@Query("select p.nome, p.categoria.id from Produto p")
	List<Object[]> listarNomesECategorias();

}

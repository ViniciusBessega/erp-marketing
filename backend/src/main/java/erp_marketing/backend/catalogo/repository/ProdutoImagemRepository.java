package erp_marketing.backend.catalogo.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.catalogo.dto.ProdutoImagemResponse;
import erp_marketing.backend.catalogo.entity.ProdutoImagem;

public interface ProdutoImagemRepository extends JpaRepository<ProdutoImagem, Long> {

	/** Lista as imagens do produto SEM os bytes (RNF09): o "select new" escolhe só as colunas leves. */
	@Query("""
			select new erp_marketing.backend.catalogo.dto.ProdutoImagemResponse(i.id, i.mimeType, i.principal, i.criadoEm)
			from ProdutoImagem i where i.produto.id = :produtoId order by i.criadoEm, i.id""")
	List<ProdutoImagemResponse> listarSemConteudo(Long produtoId);

	long countByProdutoId(Long produtoId);

	/** Id da imagem principal de cada produto informado (sem bytes): cada linha é [produtoId, imagemId]. */
	@Query("select i.produto.id, i.id from ProdutoImagem i where i.principal = true and i.produto.id in :produtoIds")
	List<Object[]> idsDasPrincipais(Collection<Long> produtoIds);

	Optional<ProdutoImagem> findByIdAndProdutoId(Long id, Long produtoId);

	Optional<ProdutoImagem> findByProdutoIdAndPrincipalTrue(Long produtoId);

	boolean existsByProdutoIdAndPrincipalTrue(Long produtoId);

	/** Id da imagem mais antiga do produto (para promover a principal quando a atual é excluída). */
	@Query("select min(i.id) from ProdutoImagem i where i.produto.id = :produtoId")
	Long idMaisAntiga(Long produtoId);

}

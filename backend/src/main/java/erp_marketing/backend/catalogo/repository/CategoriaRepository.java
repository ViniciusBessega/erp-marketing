package erp_marketing.backend.catalogo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.catalogo.entity.Categoria;

public interface CategoriaRepository extends JpaRepository<Categoria, Long> {

	boolean existsByCategoriaPaiId(Long categoriaPaiId);

	/** Todas as categorias, com o id do pai já disponível (a árvore é montada em memória). */
	@Query("select c from Categoria c left join fetch c.categoriaPai order by c.nome")
	List<Categoria> findAllComPai();

}

package erp_marketing.backend.estoque.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.estoque.dto.MovimentacaoResponse;
import erp_marketing.backend.estoque.entity.MovimentacaoEstoque;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, Long> {

	/** Histórico de um produto numa loja, do mais recente para o mais antigo (RF25). */
	@Query(value = """
			select new erp_marketing.backend.estoque.dto.MovimentacaoResponse(
				m.id, m.tipo, m.quantidade, m.dataHora, m.usuario.nome, m.vendaId, m.observacao)
			from MovimentacaoEstoque m
			where m.produto.id = :produtoId and m.loja.id = :lojaId
			order by m.dataHora desc, m.id desc""",
			countQuery = "select count(m) from MovimentacaoEstoque m where m.produto.id = :produtoId and m.loja.id = :lojaId")
	Page<MovimentacaoResponse> historico(Long produtoId, Long lojaId, Pageable pageable);

}

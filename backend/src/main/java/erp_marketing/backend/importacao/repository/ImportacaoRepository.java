package erp_marketing.backend.importacao.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import erp_marketing.backend.importacao.entity.Importacao;

public interface ImportacaoRepository extends JpaRepository<Importacao, Long> {
}

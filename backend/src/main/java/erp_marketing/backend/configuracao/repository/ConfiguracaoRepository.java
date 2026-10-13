package erp_marketing.backend.configuracao.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import erp_marketing.backend.configuracao.entity.Configuracao;

public interface ConfiguracaoRepository extends JpaRepository<Configuracao, Short> {
}

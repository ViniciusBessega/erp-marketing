package erp_marketing.backend.cliente.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import erp_marketing.backend.cliente.entity.ConsentimentoLgpd;

public interface ConsentimentoLgpdRepository extends JpaRepository<ConsentimentoLgpd, Long> {

	/** Consentimento ativo (sem revogação) do cliente, se houver. */
	Optional<ConsentimentoLgpd> findByClienteIdAndDataRevogacaoIsNull(Long clienteId);

	/** Histórico do cliente, do mais recente para o mais antigo. */
	List<ConsentimentoLgpd> findByClienteIdOrderByDataAceiteDescIdDesc(Long clienteId);

	/** Entre os clientes informados, quais têm consentimento ativo (para a coluna da listagem, numa consulta só). */
	@Query("select c.cliente.id from ConsentimentoLgpd c where c.cliente.id in :clienteIds and c.dataRevogacao is null")
	Set<Long> clientesComConsentimentoAtivo(Collection<Long> clienteIds);

}

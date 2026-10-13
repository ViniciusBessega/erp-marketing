package erp_marketing.backend.cliente.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import erp_marketing.backend.cliente.entity.Cliente;

public interface ClienteRepository extends JpaRepository<Cliente, Long>, JpaSpecificationExecutor<Cliente> {

	boolean existsByCpfAndIdNot(String cpf, Long id);

	boolean existsByCpf(String cpf);

	boolean existsByCnpjAndIdNot(String cnpj, Long id);

	boolean existsByCnpj(String cnpj);

	/** Cliente pelo CPF ou pelo CNPJ (sem pontuação), usado na importação de vendas. */
	Optional<Cliente> findFirstByCpfOrCnpj(String cpf, String cnpj);

}

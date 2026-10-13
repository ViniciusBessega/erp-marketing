package erp_marketing.backend.empresa.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import erp_marketing.backend.empresa.entity.Empresa;

public interface EmpresaRepository extends JpaRepository<Empresa, Short> {
}

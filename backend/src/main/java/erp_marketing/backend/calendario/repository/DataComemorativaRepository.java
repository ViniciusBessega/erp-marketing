package erp_marketing.backend.calendario.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import erp_marketing.backend.calendario.entity.DataComemorativa;

public interface DataComemorativaRepository
		extends JpaRepository<DataComemorativa, Long>, JpaSpecificationExecutor<DataComemorativa> {

	List<DataComemorativa> findByAtivoTrue();

}

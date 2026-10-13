package erp_marketing.backend.empresa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Termo que a legenda nunca pode conter (RF10, RN21).
 * Único por empresa sem diferenciar maiúsculas (índice uk_termo_proibido_termo em lower(termo)).
 */
@Entity
@Table(name = "termo_proibido")
@Getter
@Setter
public class TermoProibido {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@Column(nullable = false, length = 100)
	private String termo;

}

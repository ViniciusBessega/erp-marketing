package erp_marketing.backend.empresa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Cor da marca em hexadecimal com o seu papel (RF09). Uma por papel, validado no serviço. */
@Entity
@Table(name = "cor_marca")
@Getter
@Setter
public class CorMarca {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	/** Formato #RRGGBB (CHECK ck_cor_marca_hex). */
	@Column(nullable = false, length = 7)
	private String hex;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private PapelCor papel;

}

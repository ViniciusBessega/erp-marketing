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

/** Perfil ou link da empresa numa rede social (RF07). */
@Entity
@Table(name = "empresa_rede_social")
@Getter
@Setter
public class EmpresaRedeSocial {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "empresa_id", nullable = false)
	private Empresa empresa;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private RedeSocialEmpresa rede;

	@Column(nullable = false, length = 255)
	private String endereco;

}

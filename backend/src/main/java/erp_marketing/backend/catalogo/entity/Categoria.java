package erp_marketing.backend.catalogo.entity;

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
 * Categoria de produtos em até 3 níveis (RF16, RN08). Mapeia a tabela categoria.
 * O nível é calculado pela aplicação (nível do pai + 1); o banco confere 1 a 3 e raiz ⇔ nível 1.
 */
@Entity
@Table(name = "categoria")
@Getter
@Setter
public class Categoria {

	public static final int NIVEL_MAXIMO = 3;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Nulo = categoria raiz (nível 1). */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "categoria_pai_id")
	private Categoria categoriaPai;

	@Column(nullable = false, length = 100)
	private String nome;

	@Column(nullable = false)
	private Short nivel;

	@Column(nullable = false)
	private boolean ativo = true;

}

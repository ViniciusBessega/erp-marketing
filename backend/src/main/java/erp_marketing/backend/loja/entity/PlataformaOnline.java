package erp_marketing.backend.loja.entity;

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

/** Plataforma de venda online da loja, ex.: Mercado Livre, site próprio (RF15). */
@Entity
@Table(name = "plataforma_online")
@Getter
@Setter
public class PlataformaOnline {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "loja_id", nullable = false)
	private Loja loja;

	@Column(nullable = false, length = 80)
	private String nome;

	@Column(nullable = false, length = 255)
	private String link;

	@Column(nullable = false)
	private boolean ativo = true;

}

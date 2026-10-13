package erp_marketing.backend.venda.entity;

import java.math.BigDecimal;

import erp_marketing.backend.catalogo.entity.Produto;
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
 * Item da venda (RF31). Guarda o preço praticado, que não muda se o preço do produto mudar depois.
 * O desconto é um valor em R$ sobre a linha inteira.
 */
@Entity
@Table(name = "item_venda")
@Getter
@Setter
public class ItemVenda {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "venda_id", nullable = false)
	private Venda venda;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "produto_id", nullable = false)
	private Produto produto;

	@Column(nullable = false)
	private int quantidade;

	@Column(name = "preco_unitario", nullable = false, precision = 12, scale = 2)
	private BigDecimal precoUnitario;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal desconto = BigDecimal.ZERO;

}

package erp_marketing.backend.estoque.entity;

import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.loja.entity.Loja;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Saldo de um produto numa loja (RF21), único e compartilhado entre todos os canais da loja (RN17).
 * O banco garante quantidade >= 0 (RN18); o EstoqueService recusa antes, com mensagem clara.
 */
@Entity
@Table(name = "estoque")
@Getter
@Setter
public class Estoque {

	@EmbeddedId
	private EstoqueId id;

	// @MapsId: o produto e a loja usam as colunas da própria chave composta
	@MapsId("produtoId")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "produto_id")
	private Produto produto;

	@MapsId("lojaId")
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "loja_id")
	private Loja loja;

	@Column(nullable = false)
	private int quantidade;

	@Column(name = "estoque_minimo", nullable = false)
	private int estoqueMinimo;

	/** RF22: alerta quando o saldo fica abaixo do mínimo definido (mínimo 0 = sem alerta). */
	public boolean abaixoDoMinimo() {
		return estoqueMinimo > 0 && quantidade < estoqueMinimo;
	}

}

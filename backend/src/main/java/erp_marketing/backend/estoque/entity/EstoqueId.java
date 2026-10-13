package erp_marketing.backend.estoque.entity;

import java.io.Serializable;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Chave composta da tabela estoque: (produto_id, loja_id).
 * Uma chave precisa de equals/hashCode pelos valores; aqui o Lombok é seguro porque não há relacionamentos.
 */
@Embeddable
@Getter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
public class EstoqueId implements Serializable {

	@Column(name = "produto_id")
	private Long produtoId;

	@Column(name = "loja_id")
	private Long lojaId;

}

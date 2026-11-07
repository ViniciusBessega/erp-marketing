package erp_marketing.backend.catalogo.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Produto (RF18). Preço único em todos os canais (RN26).
 * As imagens ficam em ProdutoImagem, para não pesar as listagens (RNF09).
 */
@Entity
@Table(name = "produto")
@Getter
@Setter
public class Produto {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Sempre uma categoria folha (RN08), conferido no ProdutoService. */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "categoria_id", nullable = false)
	private Categoria categoria;

	@Column(nullable = false, length = 150)
	private String nome;

	@Column(columnDefinition = "text")
	private String descricao;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal preco;

	// Os três campos de promoção vão juntos (CHECK ck_produto_promocao)
	@Column(name = "preco_promocional", precision = 12, scale = 2)
	private BigDecimal precoPromocional;

	@Column(name = "promocao_inicio")
	private LocalDate promocaoInicio;

	@Column(name = "promocao_fim")
	private LocalDate promocaoFim;

	@Column(nullable = false)
	private boolean ativo = true;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	@PrePersist
	void antesDeInserir() {
		criadoEm = LocalDateTime.now();
	}

	/** RN12: o preço promocional só vale dentro do período da promoção. */
	public boolean emPromocaoEm(LocalDate data) {
		return precoPromocional != null
				&& !data.isBefore(promocaoInicio)
				&& !data.isAfter(promocaoFim);
	}

	/** RN12, RN26: o preço que vale na data: o promocional dentro do período da promoção, o normal fora dele. */
	public BigDecimal precoEm(LocalDate data) {
		return emPromocaoEm(data) ? precoPromocional : preco;
	}

	/**
	 * RN12, promoção agendada: o início da promoção que ainda não começou na data, ou nulo se não houver.
	 * A campanha pode anunciá-la antes, sempre com a data de início.
	 */
	public LocalDate inicioPromocaoAgendadaEm(LocalDate data) {
		return precoPromocional != null && data.isBefore(promocaoInicio) ? promocaoInicio : null;
	}

}

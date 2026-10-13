package erp_marketing.backend.estoque.entity;

import java.time.LocalDateTime;

import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.loja.entity.Loja;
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

/**
 * Histórico auditável de toda alteração de saldo (RF23, RF25).
 * A FK composta (produto_id, loja_id) → estoque exige que a linha de estoque exista antes.
 */
@Entity
@Table(name = "movimentacao_estoque")
@Getter
@Setter
public class MovimentacaoEstoque {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "produto_id", nullable = false)
	private Produto produto;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "loja_id", nullable = false)
	private Loja loja;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 25)
	private TipoMovimentacao tipo;

	/** Positiva entra, negativa sai; nunca zero (CHECK ck_movimentacao_quantidade). */
	@Column(nullable = false)
	private int quantidade;

	@Column(name = "data_hora", nullable = false)
	private LocalDateTime dataHora;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "usuario_id", nullable = false)
	private Usuario usuario;

	/** Venda de origem (SAIDA_VENDA e DEVOLUCAO_CANCELAMENTO). Vira @ManyToOne quando a entidade Venda existir (etapa 3). */
	@Column(name = "venda_id")
	private Long vendaId;

	@Column(length = 255)
	private String observacao;

}

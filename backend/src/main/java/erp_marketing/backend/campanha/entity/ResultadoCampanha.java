package erp_marketing.backend.campanha.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Resultado medido de uma campanha publicada (RF60, RN27): vendas do produto principal na loja-alvo nos N dias
 * antes e nos N dias depois da publicação. Só existe depois do fim da janela. O N usado fica gravado em
 * janelaDias: mudar a configuração depois não muda o que já foi medido.
 */
@Entity
@Table(name = "resultado_campanha")
@Getter
@Setter
public class ResultadoCampanha {

	/** A chave é a própria campanha (uma linha por campanha). */
	@Id
	private Long campanhaId;

	// @MapsId: o id desta entidade vem da campanha associada
	@OneToOne(fetch = FetchType.LAZY, optional = false)
	@MapsId
	@JoinColumn(name = "campanha_id")
	private Campanha campanha;

	@Column(name = "janela_dias", nullable = false)
	private Integer janelaDias;

	@Column(name = "qtd_antes", nullable = false)
	private Integer qtdAntes;

	@Column(name = "qtd_depois", nullable = false)
	private Integer qtdDepois;

	@Column(name = "receita_antes", nullable = false)
	private BigDecimal receitaAntes;

	@Column(name = "receita_depois", nullable = false)
	private BigDecimal receitaDepois;

	@Column(name = "calculado_em", nullable = false)
	private LocalDateTime calculadoEm;

}

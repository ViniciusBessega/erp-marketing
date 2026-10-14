package erp_marketing.backend.slm.entity;

import java.math.BigDecimal;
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
 * Uma execução da comparação: um modelo numa repetição, com a seed usada, as métricas do Ollama, a resposta e a
 * avaliação humana (notas de 1 a 5, opcionais, dadas depois na tela).
 */
@Entity
@Table(name = "comparacao_slm_resultado")
@Getter
@Setter
public class ComparacaoSlmResultado {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "comparacao_id", nullable = false)
	private ComparacaoSlm comparacao;

	@Column(nullable = false, length = 80)
	private String modelo;

	@Column(nullable = false)
	private Integer repeticao;

	@Column(nullable = false)
	private Integer seed;

	@Column(name = "executado_em", nullable = false, updatable = false)
	private LocalDateTime executadoEm;

	/** A resposta é um JSON no formato pedido e passou nas mesmas validações do briefing normal. */
	@Column(name = "json_valido", nullable = false)
	private boolean jsonValido;

	@Column(name = "duracao_ms", nullable = false)
	private Integer duracaoMs;

	@Column(name = "carga_ms")
	private Integer cargaMs;

	@Column(name = "tokens_entrada")
	private Integer tokensEntrada;

	@Column(name = "tokens_saida")
	private Integer tokensSaida;

	@Column(name = "tokens_por_segundo", precision = 8, scale = 2)
	private BigDecimal tokensPorSegundo;

	@Column(columnDefinition = "text")
	private String resposta;

	@Column(columnDefinition = "text")
	private String erro;

	@Column(name = "nota_aderencia_dados")
	private Short notaAderenciaDados;

	@Column(name = "nota_coerencia_canal")
	private Short notaCoerenciaCanal;

	@Column(name = "nota_qualidade_texto")
	private Short notaQualidadeTexto;

	@Column(columnDefinition = "text")
	private String observacao;

	@PrePersist
	void antesDeInserir() {
		executadoEm = LocalDateTime.now();
	}

}

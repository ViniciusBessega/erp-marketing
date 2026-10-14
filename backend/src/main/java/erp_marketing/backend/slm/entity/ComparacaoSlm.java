package erp_marketing.backend.slm.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import erp_marketing.backend.acesso.entity.Usuario;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Comparação de modelos (metodologia do artigo): o mesmo pedido de briefing, com o mesmo conteúdo e a mesma
 * temperatura, rodado em cada modelo, N vezes.
 */
@Entity
@Table(name = "comparacao_slm")
@Getter
@Setter
public class ComparacaoSlm {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "criada_por", nullable = false)
	private Usuario criadaPor;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private LocalDateTime criadaEm;

	@Column(name = "concluida_em")
	private LocalDateTime concluidaEm;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 15)
	private StatusComparacao status;

	/** Nomes dos modelos separados por vírgula, na ordem de execução. */
	@Column(nullable = false, length = 500)
	private String modelos;

	@Column(nullable = false)
	private Integer repeticoes;

	@Column(nullable = false, precision = 3, scale = 2)
	private BigDecimal temperatura;

	@Column(name = "num_ctx", nullable = false)
	private Integer numCtx;

	/** Os parâmetros escolhidos na tela (loja, canal, rede, formato, produto/categoria). */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String pedido;

	/** Instruções, mensagem com os dados e JSON Schema: iguais para todos os modelos. */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String conteudo;

	@Column(name = "mensagem_erro", columnDefinition = "text")
	private String mensagemErro;

	// Os resultados são gravados um a um pelo repositório deles, à medida que cada execução termina
	@OneToMany(mappedBy = "comparacao")
	@OrderBy("id")
	private List<ComparacaoSlmResultado> resultados = new ArrayList<>();

	@PrePersist
	void antesDeInserir() {
		criadaEm = LocalDateTime.now();
	}

	public List<String> listaModelos() {
		return Arrays.asList(modelos.split(","));
	}

	public int totalExecucoes() {
		return listaModelos().size() * repeticoes;
	}

}

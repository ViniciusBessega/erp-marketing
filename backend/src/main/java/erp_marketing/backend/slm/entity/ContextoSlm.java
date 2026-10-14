package erp_marketing.backend.slm.entity;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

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
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Um envio à SLM (RF46, RF47): o que foi enviado (conteudo), o que voltou (resposta) e quanto tempo levou.
 * É a rastreabilidade do experimento do artigo: cada envio, inclusive a nova tentativa, vira uma linha.
 * Só leva dados agregados, nunca dado pessoal de cliente (RN13).
 */
@Entity
@Table(name = "contexto_slm")
@Getter
@Setter
public class ContextoSlm {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private TipoContexto tipo;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private FinalidadeContexto finalidade;

	/** 1 na primeira tentativa, 2 na nova tentativa depois de uma resposta fora do formato. */
	@Column(nullable = false)
	private Short tentativa;

	/** Quem pediu; nulo quando foi a rotina automática ou a carga inicial ao ligar o sistema. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "usuario_id")
	private Usuario usuario;

	@Column(name = "modelo_slm", nullable = false, length = 80)
	private String modeloSlm;

	@Column(nullable = false, precision = 3, scale = 2)
	private BigDecimal temperatura;

	@Column(name = "num_ctx", nullable = false)
	private Integer numCtx;

	/** Período das vendas analisadas. */
	@Column(name = "periodo_inicio", nullable = false)
	private LocalDate periodoInicio;

	@Column(name = "periodo_fim", nullable = false)
	private LocalDate periodoFim;

	/** Corpo exato do POST /api/chat enviado ao Ollama (JSONB). */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(nullable = false, columnDefinition = "jsonb")
	private String conteudo;

	/** Texto devolvido pelo modelo. TEXT, e não JSONB, porque pode ser um JSON inválido. */
	@Column(columnDefinition = "text")
	private String resposta;

	/** Falha de comunicação ou motivo da recusa da resposta. Nulo = resposta aceita. */
	@Column(columnDefinition = "text")
	private String erro;

	@Column(name = "duracao_ms")
	private Integer duracaoMs;

	/** prompt_eval_count do Ollama: perto do num_ctx, o Ollama corta o início do contexto sem avisar. */
	@Column(name = "tokens_entrada")
	private Integer tokensEntrada;

	@Column(name = "gerado_em", nullable = false, updatable = false)
	private LocalDateTime geradoEm;

	@PrePersist
	void antesDeInserir() {
		geradoEm = LocalDateTime.now();
	}

	/** Resposta recebida e aceita pela validação. */
	public boolean aceito() {
		return resposta != null && erro == null;
	}

}

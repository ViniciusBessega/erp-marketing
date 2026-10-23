package erp_marketing.backend.campanha.entity;

import java.time.LocalDateTime;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.calendario.entity.DataComemorativa;
import erp_marketing.backend.catalogo.entity.Categoria;
import erp_marketing.backend.catalogo.entity.Produto;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.slm.entity.ContextoSlm;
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
 * Campanha de marketing (RF48–RF50, RF55, RF57). Nasce como RASCUNHO, com o briefing da SLM; vira GERADA com a
 * imagem e a legenda da IA externa (CampanhaGeracao), APROVADA pelo Administrador e PUBLICADA quando ele registra
 * a publicação manual na rede social (RF59); o resultado medido fica em ResultadoCampanha (RF60).
 */
@Entity
@Table(name = "campanha")
@Getter
@Setter
public class Campanha {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	/** Loja-alvo. */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "loja_id", nullable = false)
	private Loja loja;

	/** Produto principal: exatamente um por campanha (RN24). */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "produto_id", nullable = false)
	private Produto produto;

	/** Preenchida quando a campanha foi pedida por categoria. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "categoria_id")
	private Categoria categoria;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "data_comemorativa_id")
	private DataComemorativa dataComemorativa;

	/** O envio à SLM que gerou o briefing atual. */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "contexto_slm_id")
	private ContextoSlm contextoSlm;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "criada_por", nullable = false)
	private Usuario criadaPor;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "aprovada_por")
	private Usuario aprovadaPor;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private OrigemCampanha origem;

	@Enumerated(EnumType.STRING)
	@Column(name = "canal_alvo", nullable = false, length = 10)
	private CanalAlvo canalAlvo;

	@Enumerated(EnumType.STRING)
	@Column(name = "rede_social", nullable = false, length = 10)
	private RedeSocialCampanha redeSocial;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private FormatoCampanha formato;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 12)
	private StatusCampanha status = StatusCampanha.RASCUNHO;

	/** Briefing da SLM (RF49) em JSON: o record BriefingSlm serializado. */
	@JdbcTypeCode(SqlTypes.JSON)
	@Column(columnDefinition = "jsonb")
	private String briefing;

	/** Menos vendas que o mínimo configurado para uma análise confiável (RN15). */
	@Column(name = "baixa_confianca", nullable = false)
	private boolean baixaConfianca;

	/** Legenda editada pelo usuário; na aprovação, guarda o texto aprovado. Nula = vale a da geração selecionada. */
	@Column(name = "legenda_final", columnDefinition = "text")
	private String legendaFinal;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private LocalDateTime criadaEm;

	@Column(name = "aprovada_em")
	private LocalDateTime aprovadaEm;

	@Column(name = "publicada_em")
	private LocalDateTime publicadaEm;

	@PrePersist
	void antesDeInserir() {
		criadaEm = LocalDateTime.now();
	}

}

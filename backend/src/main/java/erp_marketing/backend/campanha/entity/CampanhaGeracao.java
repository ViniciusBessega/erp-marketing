package erp_marketing.backend.campanha.entity;

import java.time.LocalDateTime;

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
import erp_marketing.backend.configuracao.entity.PosicaoLogo;
import erp_marketing.backend.empresa.entity.VarianteLogo;
import lombok.Getter;
import lombok.Setter;

/**
 * Resultado de uma chamada bem-sucedida à IA externa (RF53, RF54): o prompt enviado, a legenda original da IA e a
 * imagem já com o logo. Cada "gerar de novo" cria uma linha nova; só uma por campanha fica selecionada
 * (uk_geracao_selecionada). As gerações nunca são apagadas: são o histórico do experimento.
 * <p>
 * A imagem fica nesta tabela própria e as listagens usam GeracaoResumo, sem os bytes (RNF09).
 */
@Entity
@Table(name = "campanha_geracao")
@Getter
@Setter
public class CampanhaGeracao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "campanha_id", nullable = false)
	private Campanha campanha;

	/** A chamada que produziu esta geração; a FK composta garante que é da mesma campanha. */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "chamada_api_id", nullable = false)
	private ChamadaApiExterna chamadaApi;

	@Column(name = "prompt_enviado", nullable = false, columnDefinition = "text")
	private String promptEnviado;

	/** Legenda original da IA; a versão editada pelo usuário fica em campanha.legenda_final. */
	@Column(name = "legenda_gerada", nullable = false, columnDefinition = "text")
	private String legendaGerada;

	/** BYTEA: byte[] sem @Lob. Nula se o produto não tem imagem principal (RN11). */
	private byte[] imagem;

	@Column(name = "imagem_mime", length = 30)
	private String imagemMime;

	/**
	 * A imagem da IA antes do logo (já com a etiqueta de oferta, se houver), para reaplicar o logo em outra posição,
	 * tamanho ou versão sem chamar a IA de novo. Nula sem imagem e nas gerações anteriores ao V7.
	 */
	@Column(name = "imagem_sem_logo")
	private byte[] imagemSemLogo;

	/** Como o logo está aplicado em "imagem"; nulos sem logo. */
	@Enumerated(EnumType.STRING)
	@Column(name = "logo_posicao", length = 10)
	private PosicaoLogo logoPosicao;

	/** Tamanho do logo em % do lado menor da imagem (10 a 40). */
	@Column(name = "logo_tamanho")
	private Short logoTamanho;

	@Enumerated(EnumType.STRING)
	@Column(name = "logo_variante", length = 12)
	private VarianteLogo logoVariante;

	/** Canto da etiqueta de oferta (o logo não pode ir para lá); nulo sem promoção. */
	@Enumerated(EnumType.STRING)
	@Column(name = "etiqueta_posicao", length = 10)
	private PosicaoLogo etiquetaPosicao;

	@Column(nullable = false)
	private boolean selecionada;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private LocalDateTime criadaEm;

	@PrePersist
	void antesDeInserir() {
		criadaEm = LocalDateTime.now();
	}

}

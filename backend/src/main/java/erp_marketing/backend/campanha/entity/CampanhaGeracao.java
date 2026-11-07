package erp_marketing.backend.campanha.entity;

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
 * Resultado de uma chamada bem-sucedida à IA externa (RF53, RF54): o prompt enviado, a legenda original da IA e a
 * imagem já com o logo (composto pela própria IA a partir do logo original).
 * <p>
 * As colunas de ajuste do logo criadas na V7 (imagem_sem_logo, logo_posicao, logo_tamanho, logo_variante,
 * etiqueta_posicao) não são mais usadas: eram do tempo em que o sistema colava o logo por cima da imagem. Cada "gerar de novo" cria uma linha nova; só uma por campanha fica selecionada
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

	@Column(nullable = false)
	private boolean selecionada;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private LocalDateTime criadaEm;

	@PrePersist
	void antesDeInserir() {
		criadaEm = LocalDateTime.now();
	}

}

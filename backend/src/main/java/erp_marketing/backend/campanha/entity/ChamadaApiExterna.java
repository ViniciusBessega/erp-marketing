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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Uma chamada à IA externa (RF58), com sucesso ou erro: cada nova tentativa é uma linha. Só a chamada
 * bem-sucedida gera uma {@link CampanhaGeracao}.
 */
@Entity
@Table(name = "chamada_api_externa")
@Getter
@Setter
public class ChamadaApiExterna {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "campanha_id", nullable = false)
	private Campanha campanha;

	/** Ex.: "falso" ou "gemini:gemini-3.1-flash-image-preview". */
	@Column(nullable = false, length = 50)
	private String provedor;

	@Column(name = "data_hora", nullable = false)
	private LocalDateTime dataHora;

	@Column(name = "duracao_ms", nullable = false)
	private Integer duracaoMs;

	@Column(nullable = false)
	private boolean sucesso;

	/** Obrigatória quando não houve sucesso (ck_chamada_erro). */
	@Column(name = "mensagem_erro", columnDefinition = "text")
	private String mensagemErro;

}

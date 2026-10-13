package erp_marketing.backend.configuracao.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Parâmetros do sistema (RF06). Registro único com id fixo 1, inserido pela migration V2.
 */
@Entity
@Table(name = "configuracao")
@Getter
@Setter
public class Configuracao {

	public static final short ID_UNICO = 1;

	@Id
	private Short id;

	/** Nome do modelo no Ollama (ex.: qwen3:4b). */
	@Column(name = "modelo_slm", nullable = false, length = 80)
	private String modeloSlm;

	@Column(name = "dias_produto_parado", nullable = false)
	private Integer diasProdutoParado;

	@Column(name = "minimo_vendas_analise", nullable = false)
	private Integer minimoVendasAnalise;

	@Column(name = "janela_resultado_dias", nullable = false)
	private Integer janelaResultadoDias;

	@Enumerated(EnumType.STRING)
	@Column(name = "posicao_logo", nullable = false, length = 10)
	private PosicaoLogo posicaoLogo;

	@Column(name = "atualizado_em", nullable = false)
	private LocalDateTime atualizadoEm;

}

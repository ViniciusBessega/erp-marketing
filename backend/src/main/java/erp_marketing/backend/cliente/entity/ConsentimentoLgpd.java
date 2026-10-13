package erp_marketing.backend.cliente.entity;

import java.time.LocalDateTime;

import erp_marketing.backend.acesso.entity.Usuario;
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
 * Histórico de consentimento LGPD (RF28, RF29). Cada aceite é uma linha; a revogação preenche data_revogacao.
 * Um novo aceite depois de revogado cria outra linha. O banco garante no máximo um ativo por cliente
 * (índice parcial uk_consentimento_ativo).
 */
@Entity
@Table(name = "consentimento_lgpd")
@Getter
@Setter
public class ConsentimentoLgpd {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "cliente_id", nullable = false)
	private Cliente cliente;

	@Column(name = "data_aceite", nullable = false)
	private LocalDateTime dataAceite;

	/** Nula = consentimento ativo. */
	@Column(name = "data_revogacao")
	private LocalDateTime dataRevogacao;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "registrado_por", nullable = false)
	private Usuario registradoPor;

	public boolean isAtivo() {
		return dataRevogacao == null;
	}

}

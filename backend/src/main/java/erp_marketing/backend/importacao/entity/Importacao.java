package erp_marketing.backend.importacao.entity;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import erp_marketing.backend.acesso.entity.Usuario;
import jakarta.persistence.CascadeType;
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

/** Importação de arquivo CSV (RF35, RF36): validada, depois confirmada ou descartada. */
@Entity
@Table(name = "importacao")
@Getter
@Setter
public class Importacao {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "usuario_id", nullable = false)
	private Usuario usuario;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private TipoImportacao tipo;

	@Column(name = "arquivo_nome", nullable = false, length = 255)
	private String arquivoNome;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private StatusImportacao status;

	@Column(name = "total_linhas", nullable = false)
	private int totalLinhas;

	@Column(name = "linhas_com_erro", nullable = false)
	private int linhasComErro;

	@Column(name = "criada_em", nullable = false, updatable = false)
	private LocalDateTime criadaEm;

	/** true = os registros gravados guardam a origem (importacao_id) e a importação pode ser desfeita (V5). */
	@Column(name = "origem_registrada", nullable = false)
	private boolean origemRegistrada;

	/** Quando a importação confirmada foi desfeita (status DESCARTADA). Nulo = nunca foi desfeita. */
	@Column(name = "desfeita_em")
	private LocalDateTime desfeitaEm;

	@OneToMany(mappedBy = "importacao", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("linha")
	private List<ImportacaoErro> erros = new ArrayList<>();

	@PrePersist
	void antesDeInserir() {
		criadaEm = LocalDateTime.now();
	}

}

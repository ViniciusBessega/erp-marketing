package erp_marketing.backend.catalogo.entity;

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
 * Imagem do produto (RF19). Tabela própria para que as listagens de produtos não carreguem bytes (RNF09):
 * os bytes só são lidos no endpoint da imagem; as listas de imagens usam uma consulta sem o conteúdo.
 */
@Entity
@Table(name = "produto_imagem")
@Getter
@Setter
public class ProdutoImagem {

	public static final int MAXIMO_POR_PRODUTO = 10;

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "produto_id", nullable = false)
	private Produto produto;

	/** BYTEA: byte[] sem @Lob (no PostgreSQL @Lob viraria oid). */
	@Column(nullable = false)
	private byte[] conteudo;

	@Column(name = "mime_type", nullable = false, length = 30)
	private String mimeType;

	/** No máximo uma principal por produto (índice único parcial uk_produto_imagem_principal). */
	@Column(nullable = false)
	private boolean principal;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	@PrePersist
	void antesDeInserir() {
		criadoEm = LocalDateTime.now();
	}

}

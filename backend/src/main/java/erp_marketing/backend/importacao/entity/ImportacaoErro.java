package erp_marketing.backend.importacao.entity;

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

/** Erro encontrado numa linha do arquivo importado (RF36). */
@Entity
@Table(name = "importacao_erro")
@Getter
@Setter
public class ImportacaoErro {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "importacao_id", nullable = false)
	private Importacao importacao;

	@Column(nullable = false)
	private int linha;

	@Column(length = 60)
	private String campo;

	@Column(nullable = false, columnDefinition = "text")
	private String mensagem;

}

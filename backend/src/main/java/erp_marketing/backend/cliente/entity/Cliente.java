package erp_marketing.backend.cliente.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Cliente (RF27): pessoa física ou empresa. Na empresa, "nome" guarda a razão social e o CNPJ é obrigatório.
 * Os demais dados são opcionais. Depois de anonimizado (RF30, só pessoa física) o registro continua existindo,
 * para manter as vendas no histórico.
 */
@Entity
@Table(name = "cliente")
@Getter
@Setter
public class Cliente {

	/** Nome gravado no lugar do nome real quando o cliente é anonimizado (RF30). */
	public static final String NOME_ANONIMIZADO = "Cliente anonimizado";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_pessoa", nullable = false, length = 10)
	private TipoPessoa tipoPessoa = TipoPessoa.FISICA;

	/** Nome da pessoa ou razão social da empresa. */
	@Column(nullable = false, length = 150)
	private String nome;

	/** Só pessoa física. Só dígitos (CHECK ck_cliente_cpf); único quando preenchido (uk_cliente_cpf). */
	@Column(length = 11)
	private String cpf;

	/** Só empresa, obrigatório. Sem pontuação, maiúsculas (CHECK ck_cliente_cnpj); único (uk_cliente_cnpj). */
	@Column(length = 14)
	private String cnpj;

	@Column(name = "inscricao_estadual", length = 20)
	private String inscricaoEstadual;

	@Column(name = "nome_fantasia", length = 150)
	private String nomeFantasia;

	@Column(length = 150)
	private String email;

	@Column(length = 20)
	private String telefone;

	@Column(name = "data_nascimento")
	private LocalDate dataNascimento;

	@Enumerated(EnumType.STRING)
	@Column(length = 20)
	private Genero genero;

	@Column(length = 100)
	private String cidade;

	@Column(length = 2)
	private String uf;

	@Column(length = 60)
	private String pais;

	@Column(nullable = false)
	private boolean anonimizado;

	@Column(name = "anonimizado_em")
	private LocalDateTime anonimizadoEm;

	@Column(nullable = false)
	private boolean ativo = true;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	public boolean isEmpresa() {
		return tipoPessoa == TipoPessoa.JURIDICA;
	}

	@PrePersist
	void antesDeInserir() {
		criadoEm = LocalDateTime.now();
	}

}

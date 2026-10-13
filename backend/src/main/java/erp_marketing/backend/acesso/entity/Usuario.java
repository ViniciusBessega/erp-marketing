package erp_marketing.backend.acesso.entity;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

import org.hibernate.annotations.BatchSize;

import erp_marketing.backend.loja.entity.Loja;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Usuário do sistema (RF01, RF02, RF04). Mapeia a tabela usuario. */
@Entity
@Table(name = "usuario")
@Getter
@Setter
public class Usuario {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 120)
	private String nome;

	@Column(nullable = false, length = 60)
	private String login;

	/** Hash BCrypt da senha; a senha em texto nunca é gravada. */
	@Column(name = "senha_hash", nullable = false, length = 100)
	private String senhaHash;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	private Perfil perfil;

	@Column(nullable = false)
	private boolean ativo = true;

	@Column(name = "criado_em", nullable = false, updatable = false)
	private LocalDateTime criadoEm;

	/**
	 * Lojas em que o Operador trabalha (RF04, RN25). A tabela usuario_loja só tem as duas chaves,
	 * então é mapeada direto como @ManyToMany, sem entidade própria. O Administrador acessa todas as lojas.
	 */
	@ManyToMany
	@JoinTable(name = "usuario_loja",
			joinColumns = @JoinColumn(name = "usuario_id"),
			inverseJoinColumns = @JoinColumn(name = "loja_id"))
	@BatchSize(size = 50)
	private Set<Loja> lojas = new HashSet<>();

	@PrePersist
	void antesDeInserir() {
		criadoEm = LocalDateTime.now();
	}

}

package erp_marketing.backend.loja.entity;

import java.util.ArrayList;
import java.util.List;

import org.hibernate.annotations.BatchSize;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Loja física, online ou mista (RF12–RF15). Mapeia a tabela loja. */
@Entity
@Table(name = "loja")
@Getter
@Setter
public class Loja {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 120)
	private String nome;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private TipoLoja tipo;

	/** Só dígitos (CHECK ck_loja_cep). */
	@Column(length = 8)
	private String cep;

	@Column(length = 150)
	private String logradouro;

	@Column(length = 20)
	private String numero;

	@Column(length = 80)
	private String complemento;

	@Column(length = 80)
	private String bairro;

	@Column(length = 100)
	private String cidade;

	@Column(length = 2)
	private String uf;

	@Column(name = "horario_funcionamento", length = 255)
	private String horarioFuncionamento;

	@Column(nullable = false)
	private boolean ativo = true;

	// Sem orphanRemoval: plataforma com vendas não pode ser apagada (ON DELETE RESTRICT); ela é desativada.
	// @BatchSize: ao listar várias lojas, carrega as plataformas de todas numa consulta só.
	@OneToMany(mappedBy = "loja", cascade = CascadeType.ALL)
	@OrderBy("id")
	@BatchSize(size = 50)
	private List<PlataformaOnline> plataformas = new ArrayList<>();

}

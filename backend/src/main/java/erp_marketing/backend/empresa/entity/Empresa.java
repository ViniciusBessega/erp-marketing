package erp_marketing.backend.empresa.entity;

import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Dados da empresa e da marca (RF07, RF08, RF10). Registro único com id fixo 1,
 * criado no primeiro salvamento da tela de dados da empresa.
 */
@Entity
@Table(name = "empresa")
@Getter
@Setter
public class Empresa {

	public static final short ID_UNICO = 1;

	@Id
	private Short id;

	@Column(nullable = false, length = 150)
	private String nome;

	@Column(length = 100)
	private String segmento;

	@Column(columnDefinition = "text")
	private String descricao;

	@Column(name = "publico_alvo", columnDefinition = "text")
	private String publicoAlvo;

	@Column(length = 150)
	private String slogan;

	@Enumerated(EnumType.STRING)
	@Column(name = "tom_voz", length = 20)
	private TomVoz tomVoz;

	@Column(name = "tom_voz_descricao", columnDefinition = "text")
	private String tomVozDescricao;

	/*
	 * Logo em BYTEA: byte[] SEM @Lob (no PostgreSQL @Lob viraria oid e quebraria o validate).
	 * Ele é carregado junto com a empresa: marcar um atributo simples como LAZY só funciona com
	 * bytecode enhancement do Hibernate, que este projeto não usa. Como a empresa é um registro único
	 * e o logo é pequeno, carregá-lo junto é aceitável. As respostas JSON nunca incluem os bytes:
	 * o logo tem endpoint próprio (GET /api/empresa/logo).
	 */
	private byte[] logo;

	@Column(name = "logo_mime", length = 30)
	private String logoMime;

	/** Logo em outra cor (ex.: branco para fundos escuros), opcional. Mesmo mapeamento do logo principal. */
	@Column(name = "logo_alternativo")
	private byte[] logoAlternativo;

	@Column(name = "logo_alternativo_mime", length = 30)
	private String logoAlternativoMime;

	// Listas que pertencem à empresa: salvas junto com ela, e itens removidos da lista são apagados
	@OneToMany(mappedBy = "empresa", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("id")
	private List<EmpresaRedeSocial> redesSociais = new ArrayList<>();

	@OneToMany(mappedBy = "empresa", cascade = CascadeType.ALL, orphanRemoval = true)
	@OrderBy("papel")
	private List<CorMarca> cores = new ArrayList<>();

	// Termos são incluídos e removidos um a um pelo TermoProibidoRepository; aqui é só leitura
	@OneToMany(mappedBy = "empresa")
	@OrderBy("termo")
	private List<TermoProibido> termosProibidos = new ArrayList<>();

	public boolean possuiLogoAlternativo() {
		return logoAlternativo != null;
	}

	/** Os bytes da versão pedida do logo (nulo se ela não estiver cadastrada). */
	public byte[] logo(VarianteLogo variante) {
		return variante == VarianteLogo.ALTERNATIVO ? logoAlternativo : logo;
	}

	public boolean possuiLogo() {
		return logo != null;
	}

}

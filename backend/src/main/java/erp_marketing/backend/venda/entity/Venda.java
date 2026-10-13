package erp_marketing.backend.venda.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import erp_marketing.backend.acesso.entity.Usuario;
import erp_marketing.backend.cliente.entity.Cliente;
import erp_marketing.backend.loja.entity.Loja;
import erp_marketing.backend.loja.entity.PlataformaOnline;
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
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Venda (RF31–RF33). Cliente nulo = venda anônima (RN03). O total é calculado no back (RF32).
 * O banco garante: ONLINE ⇔ plataforma preenchida, plataforma da mesma loja (FK composta),
 * CANCELADA ⇔ cancelada_em e cancelada_por preenchidos.
 */
@Entity
@Table(name = "venda")
@Getter
@Setter
public class Venda {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "loja_id", nullable = false)
	private Loja loja;

	/** Quem registrou a venda. */
	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "usuario_id", nullable = false)
	private Usuario usuario;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cliente_id")
	private Cliente cliente;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private CanalVenda canal;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "plataforma_online_id")
	private PlataformaOnline plataformaOnline;

	@Enumerated(EnumType.STRING)
	@Column(name = "forma_pagamento", nullable = false, length = 10)
	private FormaPagamento formaPagamento;

	@Column(name = "data_hora", nullable = false)
	private LocalDateTime dataHora;

	@Column(nullable = false, precision = 12, scale = 2)
	private BigDecimal total;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 10)
	private StatusVenda status = StatusVenda.CONCLUIDA;

	@Column(name = "cancelada_em")
	private LocalDateTime canceladaEm;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "cancelada_por")
	private Usuario canceladaPor;

	/** Código da venda no sistema de origem, quando veio da importação CSV (V4). Nulo nas vendas da tela. */
	@Column(name = "codigo_importacao", length = 60)
	private String codigoImportacao;

	// Os itens são gravados junto com a venda (cascade). Sem orphanRemoval: venda não é editada, só cancelada.
	@OneToMany(mappedBy = "venda", cascade = CascadeType.PERSIST)
	@OrderBy("id")
	private List<ItemVenda> itens = new ArrayList<>();

	public void adicionarItem(ItemVenda item) {
		item.setVenda(this);
		itens.add(item);
	}

}

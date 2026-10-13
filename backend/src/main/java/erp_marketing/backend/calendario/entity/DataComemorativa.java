package erp_marketing.backend.calendario.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/**
 * Data comemorativa do calendário comercial (RF41, RF42). Guarda só a REGRA: a data de cada ano é calculada
 * pelo ERP (CalculadoraDatas) e nunca gravada (RN22). Cada regra preenche só os campos que usa
 * (CHECK ck_data_comemorativa_regra).
 */
@Entity
@Table(name = "data_comemorativa")
@Getter
@Setter
public class DataComemorativa {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 100)
	private String nome;

	@Enumerated(EnumType.STRING)
	@Column(name = "tipo_regra", nullable = false, length = 25)
	private TipoRegra tipoRegra;

	/** Regra FIXA. */
	private Short dia;

	/** Regras FIXA e N_ESIMO_DIA_SEMANA. */
	private Short mes;

	/** Regra N_ESIMO_DIA_SEMANA: 1 a 5 (5 = última, se o mês não tiver a 5ª). */
	@Column(name = "ordem_semana")
	private Short ordemSemana;

	/** Regra N_ESIMO_DIA_SEMANA: ISO, 1 = segunda ... 7 = domingo (igual a DayOfWeek.getValue()). */
	@Column(name = "dia_semana")
	private Short diaSemana;

	/** Quantos dias antes da data a campanha deve começar. */
	@Column(name = "antecedencia_dias", nullable = false)
	private Integer antecedenciaDias;

	/** Pré-carregada pelo sistema (V2): nome e regra não podem ser alterados. */
	@Column(name = "padrao_sistema", nullable = false)
	private boolean padraoSistema;

	@Column(nullable = false)
	private boolean ativo = true;

}

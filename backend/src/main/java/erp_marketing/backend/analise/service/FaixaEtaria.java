package erp_marketing.backend.analise.service;

/**
 * Faixas etárias das análises de "quem" (RN06). A idade é sempre a do cliente na data da venda (calculada na
 * consulta SQL com age(data_venda, data_nascimento)) e nunca é gravada.
 * MENOR_DE_18 e NAO_INFORMADA não estão no RN06: existem para não esconder vendas desses clientes.
 */
public enum FaixaEtaria {

	MENOR_DE_18("Menor de 18"),
	DE_18_A_24("18–24"),
	DE_25_A_34("25–34"),
	DE_35_A_44("35–44"),
	DE_45_A_54("45–54"),
	DE_55_OU_MAIS("55+"),
	NAO_INFORMADA("Não informada");

	private final String rotulo;

	FaixaEtaria(String rotulo) {
		this.rotulo = rotulo;
	}

	public String rotulo() {
		return rotulo;
	}

	/** Faixa de uma idade em anos completos; idade nula (cliente sem data de nascimento) = NAO_INFORMADA. */
	public static FaixaEtaria daIdade(Integer idade) {
		if (idade == null) {
			return NAO_INFORMADA;
		}
		if (idade < 18) {
			return MENOR_DE_18;
		}
		if (idade <= 24) {
			return DE_18_A_24;
		}
		if (idade <= 34) {
			return DE_25_A_34;
		}
		if (idade <= 44) {
			return DE_35_A_44;
		}
		if (idade <= 54) {
			return DE_45_A_54;
		}
		return DE_55_OU_MAIS;
	}

}
